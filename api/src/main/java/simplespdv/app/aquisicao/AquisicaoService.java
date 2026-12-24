package simplespdv.app.aquisicao;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import simplespdv.app.acesso.EmpresaEntity;
import simplespdv.app.acesso.EmpresaService;
import simplespdv.app.fiscal.IzapayNfe;
import simplespdv.app.fiscal.NotaEntrada;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.util.Periodos;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * As notas de compra (aquisições), em duas etapas:
 *   importar: pela chave de acesso ou pelo arquivo XML. A SEFAZ e a leitura do XML são do serviço de notas (IzapayNfe),
 *     que devolve a nota pronta. A mesma chave nunca entra duas vezes. O fornecedor e as mercadorias são encontrados
 *     (pelo CNPJ e pelo código do item no fornecedor) ou criados; o saldo não mexe. As mercadorias já são vinculadas ao
 *     produto que existe ou a um novo, não habilitado, que espera a revisão em Produtos.
 *   concluir: o conferente bateu a nota com o que chegou; soma a quantidade no saldo de cada mercadoria e o custo passa
 *     a ser o da nota.
 * O lote e a validade dos itens são informados à parte (gravarLotes), antes ou depois de concluir.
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
    private final TransferenciaRepository transferenciaRepository;
    private final JsonMapper json;
    private final IzapayNfe izapayNfe;
    private final TransactionTemplate transacao;

    // novos = os produtos que esta importação criou
    public record AquisicaoResumo(Integer id, String chave, Long numero, String serie, LocalDate emissao, String fornecedor,
                                  String fornecedorCnpj, double total, int itens, long semVinculo, String situacao, int novos) {
    }

    public record ItemResponse(Integer id, double quantidade, double preco, double total, Lote lote,
                               MercadoriaService.MercadoriaResponse mercadoria) {
    }

    public record LoteRequest(Integer item, String numero, LocalDate validade) {
    }

    public record LotesRequest(List<LoteRequest> itens) {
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
                .map(i -> new ItemResponse(i.getId(), i.getQuantidade(), i.getPreco(), i.getTotal(), i.getLote(), mercadoriaService.resposta(i.getMercadoria(), nomes)))
                .toList());
    }

    // a busca na SEFAZ fica fora da transação (pode demorar)
    public AquisicaoResumo importarChave(String informada) {
        String chave = informada == null ? "" : informada.replaceAll("\\D", "");
        if (chave.length() != 44)
            throw new RegistroIncompativelException("A chave de acesso tem 44 dígitos (vieram " + chave.length() + ")");
        EmpresaEntity empresa = empresaService.atual();
        repetida(empresa, chave);
        NotaEntrada nota = izapayNfe.porChave(empresa.getCnpj(), chave);
        return transacao.execute(s -> importar(empresa, nota));
    }

    public AquisicaoResumo importarXml(String xml) {
        if (xml == null || xml.isBlank())
            throw new RegistroIncompativelException("Envie o XML da nota");
        EmpresaEntity empresa = empresaService.atual();
        NotaEntrada nota = izapayNfe.porXml(empresa.getCnpj(), xml);
        return transacao.execute(s -> importar(empresa, nota));
    }

    private void repetida(EmpresaEntity empresa, String chave) {
        repository.findByEmpresaAndChave(empresa.getId(), chave).ifPresent(a -> {
            throw new RegistroIncompativelException("Esta nota já foi importada (nº " + a.getNumero() + ", "
                    + a.getFornecedor().getNome() + ")");
        });
    }

    private AquisicaoResumo importar(EmpresaEntity empresa, NotaEntrada nota) {
        if (!empresa.getCnpj().equals(nota.destinatarioCnpj()))
            throw new RegistroIncompativelException("Esta nota não é para a empresa: o destinatário é o CNPJ " + nota.destinatarioCnpj());
        repetida(empresa, nota.chave());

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
        for (NotaEntrada.Item i : nota.itens()) {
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
        var vinculo = mercadoriaService.vincularTodas(a.getItens().stream().map(AquisicaoItemEntity::getMercadoria).distinct().toList());
        log.info("Nota de compra {} importada: nº {} de {}, {} itens, {} produto(s) novo(s), {} sem vínculo", nota.chave(), nota.numero(),
                fornecedor.getNome(), nota.itens().size(), vinculo.novos(), vinculo.pendentes().size());
        return resumo(a, vinculo.novos());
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
            i.setSaldo(Math.round(i.getQuantidade() * 1000) / 1000.0);
        }
        a.setSituacao(AquisicaoEntity.CONCLUIDA);
        repository.save(a);
        log.info("Nota de compra {} concluída: {} itens no estoque", a.getChave(), a.getItens().size());
        return resumo(a);
    }

    // o mesmo vínculo da importação, para as que ficaram sem (a repetida na nota conta uma vez)
    @Transactional
    public MercadoriaService.VinculoAutomatico vincularTodas(Integer id) {
        AquisicaoEntity a = buscar(id);
        var resultado = mercadoriaService.vincularTodas(a.getItens().stream().map(AquisicaoItemEntity::getMercadoria).distinct().toList());
        log.info("Nota de compra {}: {} mercadoria(s) vinculada(s), {} sem vínculo", a.getChave(), resultado.vinculadas(), resultado.pendentes().size());
        return resultado;
    }

    // só os itens enviados mudam; em branco limpa. O que já foi para a loja acompanha a correção
    @Transactional
    public AquisicaoDetalhe gravarLotes(Integer id, LotesRequest dados) {
        AquisicaoEntity a = buscar(id);
        if (dados == null || dados.itens() == null || dados.itens().isEmpty())
            throw new RegistroIncompativelException("Informe o lote de algum item");
        for (LoteRequest l : dados.itens()) {
            AquisicaoItemEntity i = a.getItens().stream().filter(x -> x.getId().equals(l.item())).findFirst()
                    .orElseThrow(() -> new RegistroIncompativelException("O item " + l.item() + " não é desta nota"));
            String numero = l.numero() == null || l.numero().isBlank() ? null : l.numero().trim().toUpperCase();
            if (numero != null && numero.length() > 30)
                throw new RegistroIncompativelException(i.getMercadoria().getNome() + ": o número do lote tem no máximo 30 caracteres");
            if (l.validade() != null && (l.validade().getYear() < 2000 || l.validade().getYear() > 2099))
                throw new RegistroIncompativelException(i.getMercadoria().getNome() + ": confira o ano da validade");
            i.setLote(new Lote(numero, l.validade()));
            transferenciaRepository.findByItem(i.getId()).forEach(t -> t.setLote(new Lote(numero, l.validade())));
        }
        repository.save(a);
        log.info("Nota de compra {}: lote de {} item(ns) gravado", a.getChave(), dados.itens().size());
        return detalhe(id);
    }

    private AquisicaoResumo resumo(AquisicaoEntity a) {
        return resumo(a, 0);
    }

    private AquisicaoResumo resumo(AquisicaoEntity a, int novos) {
        long semVinculo = a.getItens().stream().filter(i -> !i.getMercadoria().vinculada()).count();
        return new AquisicaoResumo(a.getId(), a.getChave(), a.getNumero(), a.getSerie(), a.getEmissao(), a.getFornecedor().getNome(),
                a.getFornecedor().getCnpj(), a.getTotal(), a.getItens().size(), semVinculo, a.getSituacao(), novos);
    }

    private AquisicaoEntity buscar(Integer id) {
        Integer empresa = empresaService.atual().getId();
        return repository.findById(id == null ? 0 : id)
                .filter(a -> Objects.equals(a.getEmpresa(), empresa))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Nota de compra", id));
    }

    private static String corta(String texto, int tamanho) {
        String t = texto == null ? "" : texto.trim();
        return t.length() > tamanho ? t.substring(0, tamanho) : t;
    }
}
