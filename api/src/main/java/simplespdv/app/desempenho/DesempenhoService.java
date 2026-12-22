package simplespdv.app.desempenho;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import simplespdv.app.acesso.EmpresaService;
import simplespdv.app.comercializacao.ProdutoEntity;
import simplespdv.app.comercializacao.ProdutoRepository;
import simplespdv.infra.util.Periodos;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Como a loja anda: as vendas mês a mês, os produtos (ranking com a curva ABC e a matriz produto x mês) e o estoque (quantos
 * dias dura, pelo ritmo de venda)
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class DesempenhoService {
    // o ritmo de venda é o dos últimos 30 dias (loja nova: desde a primeira venda)
    private static final int DIAS_RITMO = 30;
    // na loja para menos de 3 dias e com saldo no depósito: repor; somando os dois, para menos de 7: comprar
    private static final int DIAS_REPOR = 3;
    private static final int DIAS_COMPRAR = 7;

    private final DesempenhoRepository repository;
    private final ProdutoRepository produtoRepository;
    private final EmpresaService empresaService;

    // variacao = do faturamento contra o mês anterior (nulo quando o anterior não vendeu)
    public record Mes(int periodo, String legenda, long vendas, double itens, double faturamento, double ticket, Double variacao, boolean melhor) {
    }

    // curva: A até 80% do faturamento, B até 95%, C o resto
    public record Ranking(int posicao, Integer produto, String nome, String unidade, double quantidade, double valor, double participacao,
                          double acumulado, String curva) {
    }

    // JAN = índice 0
    public record Matriz(Integer produto, String nome, String unidade, double[] quantidades, double[] valores, double quantidade, double valor) {
    }

    // porDia = a média vendida; dura = os dias que a loja e o depósito cobrem (nulo: sem venda no período)
    // situacao: REPOR | COMPRAR | PARADO (tem estoque e não vende) | OK | SEM_VENDA
    public record Estoque(Integer produto, String nome, String unidade, double loja, double deposito, double porDia, Integer duraLoja,
                          Integer dura, String situacao) {
    }

    public List<Mes> vendas(Integer ano) {
        Integer empresa = empresaService.atual().getId();
        int a = ano(ano);
        Map<Integer, Object[]> vendas = new HashMap<>();
        repository.vendas(empresa, periodo(a, 1), periodo(a, 12)).forEach(l -> vendas.put((Integer) l[0], l));
        Map<Integer, Double> itens = new HashMap<>();
        repository.itens(empresa, periodo(a, 1), periodo(a, 12)).forEach(l -> itens.put((Integer) l[0], numero(l[1])));
        double melhor = vendas.values().stream().mapToDouble(l -> casas(numero(l[2]), 2)).max().orElse(0);
        List<Mes> lista = new ArrayList<>();
        double anterior = 0;
        for (int mes = 1; mes <= 12; mes++) {
            int p = periodo(a, mes);
            Object[] v = vendas.get(p);
            long quantidade = v == null ? 0 : ((Number) v[1]).longValue();
            double faturamento = v == null ? 0 : casas(numero(v[2]), 2);
            lista.add(new Mes(p, Periodos.mesAno(LocalDate.of(a, mes, 1)), quantidade, casas(itens.getOrDefault(p, 0.0), 3), faturamento,
                    quantidade == 0 ? 0 : casas(faturamento / quantidade, 2),
                    // mês que ainda não vendeu não é queda de 100%
                    anterior <= 0 || quantidade == 0 ? null : casas(100 * (faturamento - anterior) / anterior, 1),
                    melhor > 0 && faturamento >= melhor));
            anterior = faturamento;
        }
        return lista;
    }

    public List<Ranking> ranking(int de, int ate) {
        Integer empresa = empresaService.atual().getId();
        Map<Integer, ProdutoEntity> produtos = produtos(empresa);
        List<Object[]> linhas = new ArrayList<>(repository.porProduto(empresa, Math.min(de, ate), Math.max(de, ate)));
        linhas.sort((x, y) -> Double.compare(numero(y[2]), numero(x[2])));
        double total = linhas.stream().mapToDouble(l -> numero(l[2])).sum();
        List<Ranking> lista = new ArrayList<>();
        double acumulado = 0;
        for (Object[] l : linhas) {
            ProdutoEntity p = produtos.get((Integer) l[0]);
            double participacao = total > 0 ? 100 * numero(l[2]) / total : 0;
            // a curva é de quem está antes: o produto que cruza os 80% ainda é A
            String curva = acumulado < 80 ? "A" : acumulado < 95 ? "B" : "C";
            acumulado += participacao;
            lista.add(new Ranking(lista.size() + 1, p.getId(), p.getNome(), p.getUnidade(), casas(numero(l[1]), 3), casas(numero(l[2]), 2),
                    casas(participacao, 1), casas(acumulado, 1), curva));
        }
        return lista;
    }

    public List<Matriz> matriz(Integer ano) {
        Integer empresa = empresaService.atual().getId();
        int a = ano(ano);
        Map<Integer, ProdutoEntity> produtos = produtos(empresa);
        Map<Integer, double[][]> celulas = new LinkedHashMap<>();
        for (Object[] l : repository.porProdutoEPeriodo(empresa, periodo(a, 1), periodo(a, 12))) {
            double[][] c = celulas.computeIfAbsent((Integer) l[0], k -> new double[2][12]);
            int mes = (Integer) l[1] % 100 - 1;
            c[0][mes] = casas(numero(l[2]), 3);
            c[1][mes] = casas(numero(l[3]), 2);
        }
        List<Matriz> lista = new ArrayList<>();
        celulas.forEach((id, c) -> {
            ProdutoEntity p = produtos.get(id);
            lista.add(new Matriz(id, p.getNome(), p.getUnidade(), c[0], c[1], casas(Arrays.stream(c[0]).sum(), 3), casas(Arrays.stream(c[1]).sum(), 2)));
        });
        lista.sort((x, y) -> Double.compare(y.valor(), x.valor()));
        return lista;
    }

    // os que pedem ação primeiro; dentro da situação, o que acaba antes
    public List<Estoque> estoque() {
        Integer empresa = empresaService.atual().getId();
        LocalDate hoje = LocalDate.now();
        LocalDate primeira = repository.primeiraVenda(empresa);
        long dias = primeira == null ? DIAS_RITMO : Math.max(1, Math.min(DIAS_RITMO, ChronoUnit.DAYS.between(primeira, hoje) + 1));
        Map<Integer, Double> vendido = soma(repository.vendidoDesde(empresa, hoje.minusDays(dias - 1)));
        Map<Integer, Double> deposito = soma(repository.deposito(empresa));
        List<Estoque> lista = new ArrayList<>();
        for (ProdutoEntity p : produtos(empresa).values()) {
            double loja = p.getSaldo(), guardado = deposito.getOrDefault(p.getId(), 0.0);
            double porDia = vendido.getOrDefault(p.getId(), 0.0) / dias;
            Integer duraLoja = porDia <= 0 ? null : (int) Math.floor(Math.max(0, loja) / porDia);
            Integer dura = porDia <= 0 ? null : (int) Math.floor(Math.max(0, loja + guardado) / porDia);
            String situacao = dura == null ? (loja + guardado > 0 ? "PARADO" : "SEM_VENDA")
                    : duraLoja < DIAS_REPOR && guardado > 0 ? "REPOR" : dura < DIAS_COMPRAR ? "COMPRAR" : "OK";
            lista.add(new Estoque(p.getId(), p.getNome(), p.getUnidade(), casas(loja, 3), casas(guardado, 3), casas(porDia, 2), duraLoja, dura, situacao));
        }
        List<String> ordem = List.of("REPOR", "COMPRAR", "PARADO", "OK", "SEM_VENDA");
        lista.sort(Comparator.comparingInt((Estoque e) -> ordem.indexOf(e.situacao()))
                .thenComparing(Estoque::dura, Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(Estoque::nome));
        return lista;
    }

    private Map<Integer, ProdutoEntity> produtos(Integer empresa) {
        Map<Integer, ProdutoEntity> mapa = new LinkedHashMap<>();
        produtoRepository.buscar(empresa, "").forEach(p -> mapa.put(p.getId(), p));
        return mapa;
    }

    private static Map<Integer, Double> soma(List<Object[]> linhas) {
        Map<Integer, Double> mapa = new HashMap<>();
        linhas.forEach(l -> mapa.put((Integer) l[0], numero(l[1])));
        return mapa;
    }

    private static int ano(Integer ano) {
        return ano == null ? LocalDate.now().getYear() : ano;
    }

    private static int periodo(int ano, int mes) {
        return ano % 100 * 100 + mes;
    }

    private static double numero(Object valor) {
        return valor == null ? 0 : ((Number) valor).doubleValue();
    }

    private static double casas(double valor, int casas) {
        double f = Math.pow(10, casas);
        return Math.round(valor * f) / f;
    }
}
