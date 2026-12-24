package simplespdv.app.comercializacao;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import simplespdv.app.acesso.EmpresaEntity;
import simplespdv.app.acesso.EmpresaService;
import simplespdv.app.acesso.UsuarioRepository;
import simplespdv.app.comum.Data;
import simplespdv.app.comum.Periodo;
import simplespdv.app.fiscal.IzapayNfe;
import simplespdv.app.tef.TefService;
import simplespdv.infra.business.BusinessException;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.util.Validacoes;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/**
 * A venda do autoatendimento: o pagamento é aprovado na maquininha (TefService; desligada, é simulado), a venda é gravada e o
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
    private static final int LIMITE = 1000;

    private final VendaRepository repository;
    private final ProdutoService produtoService;
    private final EmpresaService empresaService;
    private final UsuarioRepository usuarioRepository;
    private final IzapayNfe izapayNfe;
    private final TefService tefService;
    private final TransactionTemplate transacao;
    // o ambiente pedido ao serviço de notas (NFE_AMBIENTE em dados\nfe.txt): H homologação (padrão) | P produção. Se a empresa
    // estiver no outro lá, a nota é recusada: nada sai valendo sem querer (o pagamento ainda é simulado)
    @Value("${simples.nfe.ambiente:H}")
    private String ambiente;

    public record ItemRequest(Integer produto, Double quantidade) {
    }

    // tef = a operação aprovada na maquininha
    public record Pagamento(String meio, Double valor, Integer tef) {
    }

    // total = o que o cliente viu e pagou: se o preço mudou no meio, a venda é recusada. cpf e atendente (o id do usuário) = opcionais
    public record VendaRequest(String codigo, Double total, List<ItemRequest> itens, List<Pagamento> pagamentos, String cpf,
                               Integer atendente) {
    }

    public record ItemResponse(Integer produto, String nome, double quantidade, double preco, double total) {
    }

    public record VendaResponse(Integer id, LocalDate dia, LocalTime hora, Periodo periodo, String cpf, Integer atendente, double total,
                                boolean estornada, boolean integrada, VendaNota nota, List<ItemResponse> itens, List<Pagamento> pagamentos) {
    }

    // completo = false: há mais do que o limite; aparecem só as mais recentes
    public record Vendas(List<VendaResponse> vendas, boolean completo) {
    }

    @Transactional(readOnly = true)
    public Vendas listar(LocalDate de, LocalDate ate) {
        if (de != null && ate != null && de.isAfter(ate))
            throw new RegistroIncompativelException("A data inicial é depois da final");
        List<VendaEntity> lista = repository.periodo(empresaService.atual().getId(),
                de == null ? LocalDate.of(2000, 1, 1) : de, ate == null ? LocalDate.of(2999, 12, 31) : ate, Limit.of(LIMITE + 1));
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
        if (dados.pagamentos() == null || dados.pagamentos().isEmpty()
                || dados.pagamentos().stream().anyMatch(p -> p == null || p.meio() == null || !MEIOS.contains(p.meio())))
            throw new RegistroIncompativelException("Escolha a forma de pagamento");
        if (dados.itens() == null || dados.itens().isEmpty())
            throw new RegistroIncompativelException("A venda não tem itens");
        String cpf = dados.cpf() == null ? "" : dados.cpf().replaceAll("\\D", "");
        if (!cpf.isEmpty() && (cpf.length() != 11 || !Validacoes.cpfCnpj(cpf)))
            throw new RegistroIncompativelException("CPF inválido");
        if (dados.atendente() != null && usuarioRepository.findById(dados.atendente()).filter(u -> !u.isInativo()).isEmpty())
            throw new RegistroIncompativelException("Atendente não encontrado");

        VendaEntity v = new VendaEntity();
        v.setCodigo(dados.codigo());
        v.setCpf(cpf.isEmpty() ? null : cpf);
        v.setData(Data.of());
        v.setPeriodo(Periodo.of(v.getData().getDia()));
        v.setEmpresa(empresaService.atual().getId());
        v.setAtendente(dados.atendente());
        double total = 0;
        for (ItemRequest i : dados.itens()) {
            ProdutoEntity p = produtoService.buscar(i.produto());
            ProdutoResponse r = produtoService.resposta(p);
            if (!r.vendavel())
                throw new RegistroIncompativelException(p.getNome() + ": " + (r.pendencias().isEmpty() ? "não está habilitado para vender" : "falta " + String.join(", ", r.pendencias())));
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
            item.setDia(v.getData().getDia());
            item.setPeriodo(Periodo.of(v.getData().getDia()));
            v.getItens().add(item);
            total += item.getTotal();
        }
        v.setTotal(centavos(total));
        if (dados.total() == null || Math.abs(dados.total() - v.getTotal()) > 0.004)
            throw new RegistroIncompativelException("O preço de algum item mudou: comece a venda de novo");
        double pago = 0;
        for (Pagamento p : dados.pagamentos()) {
            if (p.valor() == null || centavos(p.valor()) <= 0)
                throw new RegistroIncompativelException("Pagamento sem valor");
            VendaPagamentoEntity pagamento = new VendaPagamentoEntity();
            pagamento.setVenda(v);
            pagamento.setMeio(p.meio());
            pagamento.setValor(centavos(p.valor()));
            pagamento.setData(v.getData());
            if (tefService.ligado()) {
                tefService.usar(p.tef(), p.meio(), pagamento.getValor());
                pagamento.setTef(p.tef());
            }
            v.getPagamentos().add(pagamento);
            pago += pagamento.getValor();
        }
        if (Math.abs(pago - v.getTotal()) > 0.004)
            throw new RegistroIncompativelException("Os pagamentos não somam o total da venda");
        repository.saveAndFlush(v);
        v.getItens().forEach(i -> repository.baixarProduto(i.getProduto(), i.getQuantidade()));
        log.info("Venda {} concluída: {} item(ns), {} em {}", v.getId(), v.getItens().size(), v.getTotal(),
                v.getPagamentos().stream().map(VendaPagamentoEntity::getMeio).toList());
        return resposta(v);
    }

    // a conversa com o serviço de notas fica fora da transação (pode demorar). O que der errado fica no motivo, na venda
    public VendaResponse emitir(Integer id) {
        EmpresaEntity empresa = empresaService.atual();
        record Pedido(boolean autorizada, String ambiente, Map<String, Object> corpo) {
        }
        Pedido pedido = transacao.execute(s -> {
            VendaEntity v = buscar(id, empresa);
            if (v.getNota() != null && v.getNota().autorizada())
                return new Pedido(true, null, null);
            // a venda de teste continua de teste: a que já foi pedida em homologação não vira nota de verdade depois
            String a = v.getNota() != null && v.getNota().getAmbiente() != null ? v.getNota().getAmbiente()
                    : "P".equalsIgnoreCase(ambiente.trim()) ? "P" : "H";
            return new Pedido(false, a, corpo(empresa, v, a));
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
                nota.setAmbiente(pedido.ambiente());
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

    // o XML autorizado: o cupom (dados e QR Code) é montado a partir dele, na tela
    public byte[] xml(Integer id) {
        EmpresaEntity empresa = empresaService.atual();
        VendaNota nota = transacao.execute(s -> buscar(id, empresa).getNota());
        if (nota == null || !nota.autorizada())
            throw new RegistroIncompativelException("Esta venda não tem nota autorizada");
        return izapayNfe.xml(empresa.getCnpj(), nota.getId());
    }

    // o fiscal é o atual do produto: corrigiu o cadastro, a nota rejeitada sai na próxima tentativa
    private Map<String, Object> corpo(EmpresaEntity empresa, VendaEntity v, String ambiente) {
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
        Map<String, Object> nota = new LinkedHashMap<>();
        if (v.getCpf() != null)
            nota.put("destinatario", Map.of("cpfCnpj", v.getCpf()));
        nota.put("itens", itens);
        nota.put("pagamentos", v.getPagamentos().stream().map(p -> Map.of("meio", p.getMeio(), "valor", p.getValor())).toList());
        return Map.of("emitente", empresa.getCnpj(), "modelo", "NFCE", "operacao", v.getCodigo(), "ambiente", ambiente, "nota", nota);
    }

    private VendaEntity buscar(Integer id, EmpresaEntity empresa) {
        return repository.findById(id == null ? 0 : id).filter(v -> Objects.equals(v.getEmpresa(), empresa.getId()))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Venda", id));
    }

    private static VendaResponse resposta(VendaEntity v) {
        return new VendaResponse(v.getId(), v.getData().getDia(), v.getData().getHora(), v.getPeriodo(), v.getCpf(), v.getAtendente(), v.getTotal(),
                v.isEstornada(), v.isIntegrada(), v.getNota(), v.getItens().stream()
                .map(i -> new ItemResponse(i.getProduto(), i.getNome(), i.getQuantidade(), i.getPreco(), i.getTotal())).toList(),
                v.getPagamentos().stream().map(p -> new Pagamento(p.getMeio(), p.getValor(), p.getTef())).toList());
    }

    private static double centavos(double v) {
        return Math.round(v * 100) / 100.0;
    }

    private static String corta(String texto) {
        return texto == null || texto.length() <= 500 ? texto : texto.substring(0, 500);
    }
}
