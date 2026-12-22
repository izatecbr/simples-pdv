package simplespdv.app.aquisicao;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import simplespdv.app.acesso.EmpresaEntity;
import simplespdv.app.acesso.EmpresaService;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.util.Periodos;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * As notas de compra (aquisições), em duas etapas:
 *   importar: o XML da nota (o destinatário precisa ser a empresa; a mesma chave nunca entra duas vezes). O fornecedor
 *     e as mercadorias são encontrados (pelo CNPJ e pelo código do item no fornecedor) ou criados; o saldo não mexe.
 *   concluir: o conferente bateu a nota com o que chegou; soma a quantidade no saldo de cada mercadoria e o custo passa
 *     a ser o da nota.
 * O XML fica no disco: <dados>/xmls/entrada/<AAAAMM>/<chave>.xml
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AquisicaoService {
    private final AquisicaoRepository repository;
    private final FornecedorRepository fornecedorRepository;
    private final MercadoriaRepository mercadoriaRepository;
    private final MercadoriaService mercadoriaService;
    private final EmpresaService empresaService;
    private final Vinculos vinculos;
    private final JsonMapper json;
    @Value("${simples.dados:./dados}")
    private String pastaDados;

    public record AquisicaoResumo(Integer id, String chave, Long numero, String serie, LocalDate emissao, String fornecedor,
                                  String fornecedorCnpj, double total, int itens, long semVinculo, String situacao) {
    }

    public record ItemResponse(Integer id, double quantidade, double preco, double total, MercadoriaService.MercadoriaResponse mercadoria) {
    }

    public record AquisicaoDetalhe(AquisicaoResumo nota, List<ItemResponse> itens) {
    }

    public List<AquisicaoResumo> listar() {
        return repository.findByEmpresaOrderByEmissaoDescIdDesc(empresaService.atual().getId()).stream().map(this::resumo).toList();
    }

    @Transactional(readOnly = true)
    public AquisicaoDetalhe detalhe(Integer id) {
        AquisicaoEntity a = buscar(id);
        Map<Integer, String> nomes = vinculos.cache();
        return new AquisicaoDetalhe(resumo(a), a.getItens().stream()
                .map(i -> new ItemResponse(i.getId(), i.getQuantidade(), i.getPreco(), i.getTotal(), mercadoriaService.resposta(i.getMercadoria(), nomes)))
                .toList());
    }

    @Transactional
    public AquisicaoResumo importarXml(String xml) {
        if (xml == null || xml.isBlank())
            throw new RegistroIncompativelException("Envie o XML da nota");
        EmpresaEntity empresa = empresaService.atual();
        NotaEntradaXml.Nota nota = NotaEntradaXml.ler(xml);
        if (!empresa.getCnpj().equals(nota.destinatarioCnpj()))
            throw new RegistroIncompativelException("Esta nota não é para a empresa: o destinatário é o CNPJ "
                    + (nota.destinatarioCnpj().isEmpty() ? "(não informado)" : nota.destinatarioCnpj()));
        repository.findByEmpresaAndChave(empresa.getId(), nota.chave()).ifPresent(a -> {
            throw new RegistroIncompativelException("Esta nota já foi importada (nº " + a.getNumero() + ", "
                    + a.getFornecedor().getNome() + ")");
        });

        FornecedorEntity fornecedor = fornecedorRepository.findByEmpresaAndCnpj(empresa.getId(), nota.emitenteCnpj()).orElseGet(() -> {
            FornecedorEntity f = new FornecedorEntity();
            f.setCnpj(nota.emitenteCnpj());
            f.setEmpresa(empresa.getId());
            return f;
        });
        fornecedor.setNome(corta(nota.emitenteNome(), 100));
        fornecedorRepository.save(fornecedor);

        int periodo = Periodos.anoMes(nota.emissao());
        AquisicaoEntity a = new AquisicaoEntity();
        a.setChave(nota.chave());
        a.setNumero(nota.numero());
        a.setSerie(nota.serie());
        a.setEmissao(nota.emissao());
        a.setPeriodo(periodo);
        a.setTotal(nota.total());
        a.setFornecedor(fornecedor);
        a.setEmpresa(empresa.getId());
        for (NotaEntradaXml.Item i : nota.itens()) {
            // a mesma mercadoria pelo código do item no fornecedor; a descrição, os códigos de barras e o fiscal ficam os
            // da nota mais recente
            MercadoriaEntity m = mercadoriaRepository.findByFornecedorIdAndCodigo(fornecedor.getId(), i.codigo()).orElseGet(() -> {
                MercadoriaEntity nova = new MercadoriaEntity();
                nova.setFornecedor(fornecedor);
                nova.setCodigo(corta(i.codigo(), 60));
                nova.setEmpresa(empresa.getId());
                // a primeira nota já mostra o preço de compra; depois, ele só muda na conclusão
                nova.setCusto(i.preco());
                return nova;
            });
            m.setNome(corta(i.nome(), 120));
            m.setUnidade(corta(i.unidade().isEmpty() ? "UN" : i.unidade().toUpperCase(), 6));
            if (i.ean() != null)
                m.setEan(i.ean());
            if (i.eanUnidade() != null)
                m.setEanUnidade(i.eanUnidade());
            m.setFiscal(json.writeValueAsString(i.fiscal()));
            mercadoriaRepository.save(m);
            AquisicaoItemEntity item = new AquisicaoItemEntity();
            item.setAquisicao(a);
            item.setMercadoria(m);
            item.setQuantidade(i.quantidade());
            item.setPreco(i.preco());
            item.setTotal(i.total());
            item.setPeriodo(periodo);
            a.getItens().add(item);
        }
        repository.save(a);
        guardar(nota.chave(), periodo, xml);
        log.info("Nota de compra {} importada: nº {} de {}, {} itens", nota.chave(), nota.numero(), fornecedor.getNome(), nota.itens().size());
        return resumo(a);
    }

    @Transactional
    public AquisicaoResumo concluir(Integer id) {
        AquisicaoEntity a = buscar(id);
        if (AquisicaoEntity.CONCLUIDA.equals(a.getSituacao()))
            throw new RegistroIncompativelException("Esta nota já foi concluída: o estoque já recebeu os itens");
        for (AquisicaoItemEntity i : a.getItens()) {
            MercadoriaEntity m = i.getMercadoria();
            m.setSaldo(Math.round((m.getSaldo() + i.getQuantidade()) * 1000) / 1000.0);
            m.setCusto(i.getPreco());
            mercadoriaRepository.save(m);
        }
        a.setSituacao(AquisicaoEntity.CONCLUIDA);
        repository.save(a);
        log.info("Nota de compra {} concluída: {} itens no estoque", a.getChave(), a.getItens().size());
        return resumo(a);
    }

    private AquisicaoResumo resumo(AquisicaoEntity a) {
        long semVinculo = a.getItens().stream().filter(i -> !i.getMercadoria().vinculada()).count();
        return new AquisicaoResumo(a.getId(), a.getChave(), a.getNumero(), a.getSerie(), a.getEmissao(), a.getFornecedor().getNome(),
                a.getFornecedor().getCnpj(), a.getTotal(), a.getItens().size(), semVinculo, a.getSituacao());
    }

    private AquisicaoEntity buscar(Integer id) {
        Integer empresa = empresaService.atual().getId();
        return repository.findById(id == null ? 0 : id)
                .filter(a -> Objects.equals(a.getEmpresa(), empresa))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Nota de compra", id));
    }

    private void guardar(String chave, int periodo, String xml) {
        try {
            Path pasta = Path.of(pastaDados, "xmls", "entrada", String.valueOf(2000_00 + periodo));
            Files.createDirectories(pasta);
            Files.writeString(pasta.resolve(chave + ".xml"), xml, StandardCharsets.UTF_8);
        } catch (Exception e) {
            // a nota já está no banco: o arquivo é a cópia de guarda (avisa no log, não desfaz a importação)
            log.warn("Não foi possível guardar o XML da nota {}: {}", chave, e.getMessage());
        }
    }

    private static String corta(String texto, int tamanho) {
        String t = texto == null ? "" : texto.trim();
        return t.length() > tamanho ? t.substring(0, tamanho) : t;
    }
}
