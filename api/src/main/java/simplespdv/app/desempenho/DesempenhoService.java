package simplespdv.app.desempenho;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import simplespdv.app.acesso.EmpresaService;
import simplespdv.app.acesso.UsuarioEntity;
import simplespdv.app.acesso.UsuarioRepository;
import simplespdv.app.comercializacao.ProdutoEntity;
import simplespdv.app.comercializacao.ProdutoRepository;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.util.Periodos;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/**
 * Como a loja anda: as vendas mês a mês, os produtos (ranking com a curva ABC, metas e a matriz produto x mês), os
 * atendentes, os horários de pico e o estoque (quantos dias dura, pelo ritmo de venda)
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class DesempenhoService {
    // o ritmo de venda é o dos últimos 30 dias (loja nova: desde a primeira venda)
    private static final int DIAS_RITMO = 30;
    // sem o mínimo no cadastro, vale o ritmo: na loja para menos de 3 dias e com saldo no depósito, repor. Somando os dois,
    // para menos de 7 dias (ou abaixo do mínimo): comprar
    private static final int DIAS_REPOR = 3;
    private static final int DIAS_COMPRAR = 7;
    // sobra de conta com casas decimais não vira falta
    private static final double MARGEM = 0.0005;
    // a venda sem atendente: o cliente comprou sozinho
    private static final String AUTOATENDIMENTO = "Autoatendimento";

    private final DesempenhoRepository repository;
    private final ProdutoRepository produtoRepository;
    private final EmpresaService empresaService;
    private final UsuarioRepository usuarioRepository;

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
    // situacao: REPOR | COMPRAR | EXCESSO (acima do máximo) | PARADO (tem estoque e não vende) | OK | SEM_VENDA
    // quantidade = quanto repor ou comprar, na unidade do produto (zero: nada a fazer)
    public record Estoque(Integer produto, String nome, String unidade, double loja, double deposito, double minimo, double maximo,
                          double porDia, Integer duraLoja, Integer dura, String situacao, double quantidade) {
    }

    // meta = a do mês; projecao = o vendido levado até o fim do mês, no ritmo por dia (mês fechado = o vendido)
    // situacao: BATIDA | NO_RITMO (a projeção chega) | ATENCAO (chega a 70%) | ABAIXO | SEM_META
    public record Meta(Integer produto, String nome, String unidade, double metaDia, double meta, double vendido, double valor, double projecao,
                       double percentual, String situacao) {
    }

    // usuario nulo = autoatendimento. meta em R$ no mês: a tela calcula o % e a situação (dá para simular outra meta)
    public record AtendenteMes(Integer usuario, String nome, double meta, long vendas, double faturamento, double ticket, double projecao) {
    }

    // JAN = índice 0
    public record AtendenteAno(Integer usuario, String nome, long[] vendas, double[] valores, long total, double valor) {
    }

    public enum Intervalo {DIA, SEMANA, MES}

    // vendas e valores: por hora, 0 a 23
    public record Horarios(LocalDate de, LocalDate ate, long[] vendas, double[] valores, List<DiaSemana> semana) {
    }

    // dia: 1 segunda a 7 domingo; dias = quantos deles já passaram no intervalo (para a média)
    public record DiaSemana(int dia, int dias, long[] vendas, double[] valores) {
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

    // os produtos com meta (ou que venderam) no mês: a meta por dia x os dias do mês
    public List<Meta> metas(int periodo) {
        Integer empresa = empresaService.atual().getId();
        YearMonth mes = mes(periodo);
        double ritmo = ritmo(mes);
        Map<Integer, Object[]> vendido = new HashMap<>();
        repository.porProduto(empresa, periodo, periodo).forEach(l -> vendido.put((Integer) l[0], l));
        List<Meta> lista = new ArrayList<>();
        for (ProdutoEntity p : produtos(empresa).values()) {
            Object[] v = vendido.get(p.getId());
            double quantidade = v == null ? 0 : numero(v[1]), meta = casas(p.getEstoque().getMeta() * mes.lengthOfMonth(), 3);
            // vendido só em inteiros (UN): a projeção também
            double projecao = casas(quantidade * ritmo, quantidade % 1 == 0 ? 0 : 3);
            String situacao = meta <= 0 ? "SEM_META" : quantidade >= meta ? "BATIDA" : projecao >= meta ? "NO_RITMO"
                    : projecao >= meta * 0.7 ? "ATENCAO" : "ABAIXO";
            lista.add(new Meta(p.getId(), p.getNome(), p.getUnidade(), p.getEstoque().getMeta(), meta, casas(quantidade, 3), v == null ? 0 : casas(numero(v[2]), 2),
                    projecao, meta <= 0 ? 0 : casas(100 * quantidade / meta, 1), situacao));
        }
        return lista;
    }

    // quem vendeu no mês e quem tem meta e ainda não vendeu; o autoatendimento entra sem meta
    public List<AtendenteMes> atendentesMes(int periodo) {
        double ritmo = ritmo(mes(periodo));
        Map<Integer, Object[]> vendas = new HashMap<>();
        repository.porAtendente(empresaService.atual().getId(), periodo, periodo).forEach(l -> vendas.put((Integer) l[0], l));
        List<AtendenteMes> lista = new ArrayList<>();
        if (vendas.containsKey(null))
            lista.add(atendente(null, AUTOATENDIMENTO, 0, vendas.get(null), ritmo));
        for (UsuarioEntity u : usuarioRepository.findAll())
            if (vendas.containsKey(u.getId()) || (u.getMeta() > 0 && !u.isInativo()))
                lista.add(atendente(u.getId(), u.getNome(), u.getMeta(), vendas.get(u.getId()), ritmo));
        lista.sort(Comparator.comparingDouble(AtendenteMes::faturamento).reversed());
        return lista;
    }

    private static AtendenteMes atendente(Integer usuario, String nome, double meta, Object[] v, double ritmo) {
        long vendas = v == null ? 0 : ((Number) v[2]).longValue();
        double valor = v == null ? 0 : numero(v[3]);
        return new AtendenteMes(usuario, nome, meta, vendas, casas(valor, 2), vendas == 0 ? 0 : casas(valor / vendas, 2), casas(valor * ritmo, 2));
    }

    public List<AtendenteAno> atendentesAno(Integer ano) {
        int a = ano(ano);
        Map<Integer, String> nomes = nomes();
        Map<Integer, AtendenteAno> mapa = new HashMap<>();
        for (Object[] l : repository.porAtendente(empresaService.atual().getId(), periodo(a, 1), periodo(a, 12))) {
            AtendenteAno x = mapa.computeIfAbsent((Integer) l[0], id -> new AtendenteAno(id, nome(nomes, id), new long[12], new double[12], 0, 0));
            int mes = (Integer) l[1] % 100 - 1;
            x.vendas()[mes] = ((Number) l[2]).longValue();
            x.valores()[mes] = casas(numero(l[3]), 2);
        }
        return mapa.values().stream()
                .map(x -> new AtendenteAno(x.usuario(), x.nome(), x.vendas(), x.valores(), Arrays.stream(x.vendas()).sum(), casas(Arrays.stream(x.valores()).sum(), 2)))
                .sorted(Comparator.comparingDouble(AtendenteAno::valor).reversed()).toList();
    }

    // em que hora a loja vende mais: a soma por hora no intervalo e, por dia da semana, o mapa dia x hora
    public Horarios horarios(Intervalo tipo, LocalDate dia) {
        LocalDate de = switch (tipo) {
            case DIA -> dia;
            case SEMANA -> dia.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MES -> dia.withDayOfMonth(1);
        };
        LocalDate ate = switch (tipo) {
            case DIA -> dia;
            case SEMANA -> de.plusDays(6);
            case MES -> dia.with(TemporalAdjusters.lastDayOfMonth());
        };
        // o dia que ainda não chegou não entra na média
        LocalDate hoje = LocalDate.now(), fim = ate.isAfter(hoje) ? hoje : ate;
        int[] dias = new int[7];
        for (LocalDate d = de; !d.isAfter(fim); d = d.plusDays(1))
            dias[d.getDayOfWeek().getValue() - 1]++;
        long[] vendas = new long[24];
        double[] valores = new double[24];
        long[][] vendasDia = new long[7][24];
        double[][] valoresDia = new double[7][24];
        for (Object[] l : repository.porHora(empresaService.atual().getId(), de, ate)) {
            int semana = ((LocalDate) l[0]).getDayOfWeek().getValue() - 1, hora = ((Number) l[1]).intValue();
            vendas[hora] += ((Number) l[2]).longValue();
            valores[hora] = casas(valores[hora] + numero(l[3]), 2);
            vendasDia[semana][hora] += ((Number) l[2]).longValue();
            valoresDia[semana][hora] = casas(valoresDia[semana][hora] + numero(l[3]), 2);
        }
        List<DiaSemana> lista = new ArrayList<>();
        for (int i = 0; i < 7; i++)
            lista.add(new DiaSemana(i + 1, dias[i], vendasDia[i], valoresDia[i]));
        return new Horarios(de, ate, vendas, valores, lista);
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
            double loja = p.getEstoque().getAtual(), minimo = p.getEstoque().getMinimo(), maximo = p.getEstoque().getMaximo(), guardado = deposito.getOrDefault(p.getId(), 0.0);
            double porDia = vendido.getOrDefault(p.getId(), 0.0) / dias;
            Integer duraLoja = porDia <= 0 ? null : (int) Math.floor(Math.max(0, loja) / porDia);
            Integer dura = porDia <= 0 ? null : (int) Math.floor(Math.max(0, loja + guardado) / porDia);
            double total = loja + guardado;
            // quanto falta na loja (até o mínimo ou, sem ele, para 3 dias) e no total (até o mínimo e para 7 dias)
            double faltaLoja = (minimo > 0 ? minimo : porDia * DIAS_REPOR) - loja;
            double faltaTotal = Math.max(minimo, porDia * DIAS_COMPRAR) - total;
            // a compra não passa do máximo
            if (maximo > 0)
                faltaTotal = Math.min(faltaTotal, maximo - total);
            double quantidade = 0;
            String situacao;
            if (faltaLoja > MARGEM && guardado > MARGEM) {
                situacao = "REPOR";
                quantidade = Math.min(guardado, Math.ceil(faltaLoja - MARGEM));
            } else if (faltaTotal > MARGEM) {
                situacao = "COMPRAR";
                quantidade = Math.ceil(faltaTotal - MARGEM);
            } else
                situacao = maximo > 0 && total > maximo + MARGEM ? "EXCESSO" : dura != null ? "OK" : total > 0 ? "PARADO" : "SEM_VENDA";
            lista.add(new Estoque(p.getId(), p.getNome(), p.getUnidade(), casas(loja, 3), casas(guardado, 3), minimo, maximo, casas(porDia, 2),
                    duraLoja, dura, situacao, casas(quantidade, 3)));
        }
        List<String> ordem = List.of("REPOR", "COMPRAR", "EXCESSO", "PARADO", "OK", "SEM_VENDA");
        lista.sort(Comparator.comparingInt((Estoque e) -> ordem.indexOf(e.situacao()))
                .thenComparing(Estoque::dura, Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(Estoque::nome));
        return lista;
    }

    // inclusive os inativos: quem saiu continua com as vendas dele
    private Map<Integer, String> nomes() {
        Map<Integer, String> mapa = new HashMap<>();
        for (UsuarioEntity u : usuarioRepository.findAll())
            mapa.put(u.getId(), u.getNome());
        return mapa;
    }

    private static String nome(Map<Integer, String> nomes, Object usuario) {
        return usuario == null ? AUTOATENDIMENTO : nomes.get((Integer) usuario);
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

    private static YearMonth mes(int periodo) {
        if (periodo % 100 < 1 || periodo % 100 > 12)
            throw new RegistroIncompativelException("Mês inválido");
        return YearMonth.of(2000 + periodo / 100, periodo % 100);
    }

    // no mês atual, os dias do mês pelos que já passaram; mês fechado: 1
    private static double ritmo(YearMonth mes) {
        LocalDate hoje = LocalDate.now();
        return mes.equals(YearMonth.from(hoje)) ? (double) mes.lengthOfMonth() / hoje.getDayOfMonth() : 1;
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
