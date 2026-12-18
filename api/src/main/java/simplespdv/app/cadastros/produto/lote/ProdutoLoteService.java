package simplespdv.app.cadastros.produto.lote;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import simplespdv.app.cadastros.produto.ProdutoEntity;
import simplespdv.app.cadastros.produto.ProdutoRepository;
import simplespdv.app.cadastros.produto.ProdutoTipo;
import simplespdv.app.comum.UnidadeMedida;
import simplespdv.app.comum.job.JobControleEntity;
import simplespdv.app.comum.job.JobControleId;
import simplespdv.app.comum.job.JobControleRepository;
import simplespdv.app.operacoes.operacao.OperacaoRepository;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.security.RequisicaoInfo;
import simplespdv.infra.util.Textos;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lotes e validades, opcionais (lançado não se altera nem se exclui: o saldo é do estoque): a loja informa só os produtos (e só a quantidade) que quer controlar, normalmente no
 * produto de COMPRA (o fardo fechado no depósito, que é o que vence esquecido). Regra única: a soma dos saldos dos lotes
 * de um produto nunca passa do estoque dele (a diferença é o estoque "sem lote").
 *
 * O saldo é um termômetro, sem histórico: "Atualizar saldos" (acionado pela tela) compara os lotes com o estoque atual
 * e, se a soma passa, baixa o excesso da validade mais próxima. Abriu um fardo (transferência), o estoque do fardo cai
 * e o lote baixa junto; produto vendido direto (sem conversão) baixa pela venda do mesmo jeito. O "sem lote" sai
 * primeiro: o lote só baixa quando o estoque não o comporta mais (o aviso de vencimento dura o máximo possível).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProdutoLoteService {
    // a data da última atualização fica na tab_job_controle (ultimo_id não é usado aqui)
    static final String JOB = "LOTE_SALDO";

    private final ProdutoLoteRepository repository;
    private final JobControleRepository controleRepository;
    private final ProdutoRepository produtoRepository;
    private final OperacaoRepository operacaoRepository;
    private final RequisicaoInfo requisicaoInfo;

    // todos = false: só os que ainda têm saldo
    public List<LoteResponse> listar(boolean todos) {
        Integer empresa = requisicaoInfo.getEmpresa();
        List<ProdutoLoteEntity> lotes = todos
                ? repository.findByEmpresaOrderByValidadeAscIdAsc(empresa)
                : repository.findByEmpresaAndSaldoGreaterThanOrderByValidadeAscIdAsc(empresa, 0);
        Map<Integer, ProdutoEntity> produtos = produtoRepository.findAllById(lotes.stream().map(ProdutoLoteEntity::getProduto).distinct().toList())
                .stream().collect(Collectors.toMap(ProdutoEntity::getId, Function.identity()));
        return lotes.stream().map(l -> LoteResponse.de(l, produtos.get(l.getProduto()))).toList();
    }

    @Transactional
    public LoteResponse incluir(LoteRequest requisicao) {
        Integer empresa = requisicaoInfo.getEmpresa();
        if (requisicao.getProduto() == null)
            throw new RegistroIncompativelException("Escolha o produto");
        ProdutoEntity produto = produto(requisicao.getProduto(), empresa);
        double quantidade = quantidade(requisicao.getQuantidade(), produto, false);
        ProdutoLoteEntity lote = new ProdutoLoteEntity();
        lote.setProduto(produto.getId());
        dados(lote, requisicao, empresa);
        cabeNoEstoque(produto, empresa, null, quantidade);
        lote.setEntrada(quantidade);
        lote.setSaldo(quantidade);
        lote.setDia(LocalDate.now());
        lote.setUsuario(requisicaoInfo.getUsuario());
        lote.setEmpresa(empresa);
        repository.save(lote);
        log.info("Lote {} de {}: {} com validade {}", lote.getId(), produto.getNome(), quantidade, lote.getValidade());
        return LoteResponse.de(lote, produto);
    }

    // quando os saldos foram atualizados pela última vez (nulo = nunca)
    public LoteAtualizacao ultimaAtualizacao() {
        LocalDateTime execucao = controleRepository.findById(new JobControleId(requisicaoInfo.getEmpresa(), JOB))
                .map(JobControleEntity::getExecucao).orElse(null);
        return new LoteAtualizacao(0, 0, 0, execucao);
    }

    // ─── o termômetro: os lotes acompanham o estoque (baixa o excesso, da validade mais próxima) ───
    @Transactional
    public LoteAtualizacao atualizarSaldos() {
        Integer empresa = requisicaoInfo.getEmpresa();
        // os lotes com saldo, por produto, da validade mais próxima (a consulta já vem nessa ordem)
        Map<Integer, List<ProdutoLoteEntity>> porProduto = new LinkedHashMap<>();
        for (ProdutoLoteEntity lote : repository.findByEmpresaAndSaldoGreaterThanOrderByValidadeAscIdAsc(empresa, 0))
            porProduto.computeIfAbsent(lote.getProduto(), p -> new ArrayList<>()).add(lote);
        Map<Integer, ProdutoEntity> produtos = produtoRepository.findAllById(porProduto.keySet()).stream()
                .collect(Collectors.toMap(ProdutoEntity::getId, Function.identity()));

        double baixado = 0;
        int zerados = 0;
        List<ProdutoLoteEntity> alterados = new ArrayList<>();
        for (Map.Entry<Integer, List<ProdutoLoteEntity>> e : porProduto.entrySet()) {
            ProdutoEntity produto = produtos.get(e.getKey());
            if (produto == null || !produto.getEstoque().isAtivo())
                continue;
            double estoque = Math.max(0, produto.getEstoque().getAtual());
            double excesso = arredondar(e.getValue().stream().mapToDouble(ProdutoLoteEntity::getSaldo).sum() - estoque);
            for (ProdutoLoteEntity lote : e.getValue()) {
                if (excesso <= 0)
                    break;
                double tira = Math.min(lote.getSaldo(), excesso);
                lote.setSaldo(arredondar(lote.getSaldo() - tira));
                excesso = arredondar(excesso - tira);
                baixado += tira;
                alterados.add(lote);
                if (lote.getSaldo() <= 0)
                    zerados++;
            }
        }
        repository.saveAll(alterados);

        JobControleEntity controle = controleRepository.findById(new JobControleId(empresa, JOB))
                .orElseGet(() -> JobControleEntity.novo(empresa, JOB));
        controle.setExecucao(LocalDateTime.now().withNano(0));
        controleRepository.save(controle);
        log.info("Lotes da empresa {}: {} produto(s) com lote, {} baixado(s), {} lote(s) zerado(s)",
                empresa, porProduto.size(), arredondar(baixado), zerados);
        return new LoteAtualizacao(porProduto.size(), arredondar(baixado), zerados, controle.getExecucao());
    }

    // validade (obrigatória), fabricação, código, entrada de origem e observação
    private void dados(ProdutoLoteEntity lote, LoteRequest requisicao, Integer empresa) {
        if (requisicao.getValidade() == null)
            throw new RegistroIncompativelException("Informe a validade");
        if (requisicao.getFabricacao() != null && requisicao.getFabricacao().isAfter(requisicao.getValidade()))
            throw new RegistroIncompativelException("A fabricação não pode ser depois da validade");
        if (requisicao.getOperacao() != null && operacaoRepository.findById(requisicao.getOperacao())
                .filter(o -> Objects.equals(o.getEmpresa(), empresa)).isEmpty())
            throw new RegistroNaoLocalizadoException("Entrada", requisicao.getOperacao());
        lote.setValidade(requisicao.getValidade());
        lote.setFabricacao(requisicao.getFabricacao());
        lote.setCodigo(texto(requisicao.getCodigo(), 30));
        lote.setOperacao(requisicao.getOperacao());
        lote.setObservacao(texto(requisicao.getObservacao(), 250));
    }

    // a soma dos saldos (com este lote) não passa do estoque do produto
    private void cabeNoEstoque(ProdutoEntity produto, Integer empresa, Integer ignorar, double quantidade) {
        double outros = repository.findByEmpresaAndProdutoAndSaldoGreaterThan(empresa, produto.getId(), 0).stream()
                .filter(l -> !Objects.equals(l.getId(), ignorar))
                .mapToDouble(ProdutoLoteEntity::getSaldo).sum();
        double estoque = produto.getEstoque().getAtual();
        if (arredondar(outros + quantidade) > arredondar(estoque))
            throw new RegistroIncompativelException("O estoque de " + produto.getNome() + " é " + numero(estoque)
                    + (outros > 0 ? " e " + numero(outros) + " já estão em outros lotes" : "")
                    + ": cabem no máximo " + numero(Math.max(0, estoque - outros)) + " neste lote");
    }

    private double quantidade(Double valor, ProdutoEntity produto, boolean aceitaZero) {
        double quantidade = valor == null ? 0 : arredondar(valor);
        if (quantidade < 0 || (!aceitaZero && quantidade == 0))
            throw new RegistroIncompativelException("Informe a quantidade do lote");
        UnidadeMedida unidade = produto.getUnidade();
        if (unidade != null && unidade.getCasasDecimais() == 0 && quantidade != Math.rint(quantidade))
            throw new RegistroIncompativelException(produto.getNome() + " é contado em " + unidade.getLegenda().toLowerCase() + " inteiro");
        return quantidade;
    }

    // produto da empresa que controla estoque (o lote é parte do estoque)
    private ProdutoEntity produto(Integer id, Integer empresa) {
        ProdutoEntity produto = produtoRepository.findById(id)
                .filter(p -> Objects.equals(p.getEmpresa(), empresa))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Produto", id));
        if (produto.getTipo() != ProdutoTipo.P || !produto.getEstoque().isAtivo())
            throw new RegistroIncompativelException("Ligue o controle de estoque de " + produto.getNome() + " para informar lotes");
        return produto;
    }

    private static String texto(String valor, int tamanho) {
        return valor == null || valor.isBlank() ? null : Textos.ajusta(valor.trim(), tamanho);
    }

    private static String numero(double valor) {
        return (valor == Math.rint(valor) ? String.valueOf((long) valor) : String.valueOf(arredondar(valor))).replace('.', ',');
    }

    private static double arredondar(double valor) {
        return Math.round(valor * 1000) / 1000.0;
    }
}
