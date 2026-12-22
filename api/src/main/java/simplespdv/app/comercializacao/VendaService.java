package simplespdv.app.comercializacao;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import simplespdv.app.acesso.EmpresaEntity;
import simplespdv.app.acesso.EmpresaService;
import simplespdv.app.fiscal.IzapayNfe;
import simplespdv.infra.business.BusinessException;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.util.Periodos;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * A venda do autoatendimento: o pagamento é aprovado na tela (por enquanto simulado: ainda não há TEF), a venda é gravada e o
 * saldo baixa. A NFC-e vem depois, pelo serviço de notas (IzapayNfe): se falhar, a venda continua valendo e a nota pode ser
 * emitida de novo
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VendaService {
    private static final Set<String> MEIOS = Set.of("PIX", "DEBITO", "CREDITO", "TICKET");
    // vendidos por peso ou volume: precisam da balança, ainda não entram aqui
    private static final Set<String> FRACIONADAS = Set.of("KG", "G", "GR", "L", "LT", "ML", "M");
    // o ambiente pedido ao serviço de notas. Com o pagamento simulado, só homologação: se a empresa estiver em produção lá, a
    // nota é recusada em vez de sair valendo. Trocar quando o TEF entrar
    private static final String AMBIENTE = "H";
    private static final int LIMITE = 1000;

    private final VendaRepository repository;
    private final ProdutoService produtoService;
    private final EmpresaService empresaService;
    private final IzapayNfe izapayNfe;
    private final TransactionTemplate transacao;

    public record ItemRequest(Integer produto, Double quantidade) {
    }

    // total = o que o cliente viu e pagou: se o preço mudou no meio, a venda é recusada
    public record VendaRequest(String codigo, String meio, Double total, List<ItemRequest> itens) {
    }

    public record ItemResponse(Integer produto, String nome, double quantidade, double preco, double total) {
    }

    public record VendaResponse(Integer id, LocalDateTime registro, String meio, double total, VendaNota nota, List<ItemResponse> itens) {
    }

    // completo = false: há mais do que o limite; aparecem só as mais recentes
    public record Vendas(List<VendaResponse> vendas, boolean completo) {
    }

    @Transactional(readOnly = true)
    public Vendas listar(LocalDate de, LocalDate ate) {
        if (de != null && ate != null && de.isAfter(ate))
            throw new RegistroIncompativelException("A data inicial é depois da final");
        List<VendaEntity> lista = repository.periodo(empresaService.atual().getId(),
                (de == null ? LocalDate.of(2000, 1, 1) : de).atStartOfDay(),
                (ate == null ? LocalDate.of(2999, 12, 31) : ate).plusDays(1).atStartOfDay(), Limit.of(LIMITE + 1));
        return new Vendas(lista.stream().limit(LIMITE).map(VendaService::resposta).toList(), lista.size() <= LIMITE);
    }

    @Transactional
    public VendaResponse vender(VendaRequest dados) {
        if (dados == null || dados.codigo() == null || dados.codigo().isBlank() || dados.codigo().length() > 36)
            throw new RegistroIncompativelException("Venda sem identificação");
        // a mesma venda enviada de novo (a resposta se perdeu): devolve a que já existe
        Optional<VendaEntity> existente = repository.findByCodigo(dados.codigo());
        if (existente.isPresent())
            return resposta(existente.get());
        if (dados.meio() == null || !MEIOS.contains(dados.meio()))
            throw new RegistroIncompativelException("Escolha a forma de pagamento");
        if (dados.itens() == null || dados.itens().isEmpty())
            throw new RegistroIncompativelException("A venda não tem itens");

        VendaEntity v = new VendaEntity();
        v.setCodigo(dados.codigo());
        v.setRegistro(LocalDateTime.now());
        v.setPeriodo(Periodos.anoMes());
        v.setMeio(dados.meio());
        v.setEmpresa(empresaService.atual().getId());
        double total = 0;
        for (ItemRequest i : dados.itens()) {
            ProdutoEntity p = produtoService.buscar(i.produto());
            if (!produtoService.resposta(p).pendencias().isEmpty())
                throw new RegistroIncompativelException(p.getNome() + ": falta " + String.join(", ", produtoService.resposta(p).pendencias()));
            if (FRACIONADAS.contains(p.getUnidade()))
                throw new RegistroIncompativelException(p.getNome() + ": vendido por peso ou volume, ainda não entra no autoatendimento");
            if (i.quantidade() == null || i.quantidade() <= 0 || i.quantidade() != Math.rint(i.quantidade()) || i.quantidade() > 999)
                throw new RegistroIncompativelException(p.getNome() + ": quantidade inválida");
            VendaItemEntity item = new VendaItemEntity();
            item.setVenda(v);
            item.setProduto(p.getId());
            item.setNome(p.getNome());
            item.setQuantidade(i.quantidade());
            item.setPreco(p.getPreco());
            item.setTotal(centavos(i.quantidade() * p.getPreco()));
            v.getItens().add(item);
            total += item.getTotal();
        }
        v.setTotal(centavos(total));
        if (dados.total() == null || Math.abs(dados.total() - v.getTotal()) > 0.004)
            throw new RegistroIncompativelException("O preço de algum item mudou: comece a venda de novo");
        repository.saveAndFlush(v);
        v.getItens().forEach(i -> repository.baixarProduto(i.getProduto(), i.getQuantidade()));
        log.info("Venda {} concluída: {} item(ns), {} em {}", v.getId(), v.getItens().size(), v.getTotal(), v.getMeio());
        return resposta(v);
    }

    // a conversa com o serviço de notas fica fora da transação (pode demorar). O que der errado fica no motivo, na venda
    public VendaResponse emitir(Integer id) {
        EmpresaEntity empresa = empresaService.atual();
        record Pedido(boolean autorizada, Map<String, Object> corpo) {
        }
        Pedido pedido = transacao.execute(s -> {
            VendaEntity v = buscar(id, empresa);
            return v.getNota() != null && v.getNota().autorizada() ? new Pedido(true, null) : new Pedido(false, corpo(empresa, v));
        });
        if (!pedido.autorizada()) {
            VendaNota nota = new VendaNota();
            try {
                IzapayNfe.NotaEmitida e = izapayNfe.emitir(empresa.getCnpj(), pedido.corpo());
                nota.setId(e.id());
                nota.setStatus(e.status());
                nota.setAmbiente(e.ambiente());
                nota.setSerie(e.serie());
                nota.setNumero(e.numero());
                nota.setChave(e.chave());
                nota.setProtocolo(e.protocolo());
                nota.setAutorizacao(e.autorizacao());
                nota.setMotivo(corta(e.motivo()));
                log.info("Venda {}: NFC-e nº {}/{} {} ({})", id, e.numero(), e.serie(), e.status(), e.motivo());
            } catch (BusinessException e) {
                nota.setStatus("PE");
                nota.setMotivo(corta(e.getMessage()));
                log.warn("Venda {}: NFC-e não emitida: {}", id, e.getMessage());
            }
            transacao.executeWithoutResult(s -> {
                VendaEntity v = buscar(id, empresa);
                // outra tentativa pode ter autorizado enquanto esta esperava
                if (v.getNota() == null || !v.getNota().autorizada())
                    v.setNota(nota);
            });
        }
        return transacao.execute(s -> resposta(buscar(id, empresa)));
    }

    // o fiscal é o atual do produto: corrigiu o cadastro, a nota rejeitada sai na próxima tentativa
    private Map<String, Object> corpo(EmpresaEntity empresa, VendaEntity v) {
        List<Map<String, Object>> itens = v.getItens().stream().map(i -> {
            ProdutoEntity p = produtoService.buscar(i.getProduto());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("codigo", p.getId().toString());
            item.put("descricao", i.getNome());
            item.put("unidade", p.getUnidade());
            item.put("quantidade", i.getQuantidade());
            item.put("preco", i.getPreco());
            item.put("fiscal", produtoService.fiscal(p));
            return item;
        }).toList();
        return Map.of("emitente", empresa.getCnpj(), "modelo", "NFCE", "operacao", v.getCodigo(), "ambiente", AMBIENTE,
                "nota", Map.of("itens", itens, "pagamentos", List.of(Map.of("meio", v.getMeio(), "valor", v.getTotal()))));
    }

    private VendaEntity buscar(Integer id, EmpresaEntity empresa) {
        return repository.findById(id == null ? 0 : id).filter(v -> Objects.equals(v.getEmpresa(), empresa.getId()))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Venda", id));
    }

    private static VendaResponse resposta(VendaEntity v) {
        return new VendaResponse(v.getId(), v.getRegistro(), v.getMeio(), v.getTotal(), v.getNota(), v.getItens().stream()
                .map(i -> new ItemResponse(i.getProduto(), i.getNome(), i.getQuantidade(), i.getPreco(), i.getTotal())).toList());
    }

    private static double centavos(double v) {
        return Math.round(v * 100) / 100.0;
    }

    private static String corta(String texto) {
        return texto == null || texto.length() <= 500 ? texto : texto.substring(0, 500);
    }
}
