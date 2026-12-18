package simplespdv.app.operacoes.performance;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import simplespdv.app.acessos.UsuarioEntity;
import simplespdv.app.acessos.UsuarioRepository;
import simplespdv.app.cadastros.produto.ProdutoEntity;
import simplespdv.app.cadastros.produto.ProdutoRepository;
import simplespdv.app.cadastros.produto.ProdutoTipo;
import simplespdv.app.cadastros.produto.conversao.ProdutoConversaoEntity;
import simplespdv.app.cadastros.produto.conversao.ProdutoConversaoRepository;
import simplespdv.infra.security.RequisicaoInfo;
import simplespdv.infra.util.Periodos;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

/**
 * Performance da loja em três óticas, cada painel numa consulta (a tela chama só o que abrir):
 *   Vendas: o volume por mês do ano e o melhor mês.
 *   Produtos: o ranking do período (com a curva ABC), as metas do mês, o estoque por família (venda + compra pela
 *   conversão) e a matriz Produto x Período.
 *   Atendentes: o mês de cada um (faturamento, projeção e a meta do cadastro) e a matriz Atendente x mês do ano.
 * Só vendas concluídas e itens não removidos, somados pelo período AAMM do item (índice ix_item_periodo).
 */
@Service
@RequiredArgsConstructor
public class PerformanceService {
    private final PerformanceRepository repository;
    private final ProdutoRepository produtoRepository;
    private final ProdutoConversaoRepository conversaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final RequisicaoInfo requisicaoInfo;

    // ─── Vendas: os 12 meses do ano (mês sem venda vem zerado) e o melhor mês pelo faturamento ───
    public List<MesResponse> vendasMensais(Integer ano) {
        Integer empresa = requisicaoInfo.getEmpresa();
        int a = ano == null ? LocalDate.now().getYear() : ano;
        int de = periodo(a, 1), ate = periodo(a, 12);
        Map<Integer, Object[]> vendas = new HashMap<>();
        for (Object[] l : repository.vendasPorPeriodo(empresa, de, ate))
            vendas.put((Integer) l[0], l);
        Map<Integer, Double> itens = new HashMap<>();
        for (Object[] l : repository.itensPorPeriodo(empresa, de, ate))
            itens.put((Integer) l[0], numero(l[1]));
        double melhor = vendas.values().stream().mapToDouble(l -> numero(l[2])).max().orElse(0);

        List<MesResponse> lista = new ArrayList<>();
        Double anterior = null;
        for (int mes = 1; mes <= 12; mes++) {
            int p = periodo(a, mes);
            Object[] v = vendas.get(p);
            long quantidade = v == null ? 0 : ((Number) v[1]).longValue();
            double faturamento = v == null ? 0 : arredondar(numero(v[2]), 2);
            Double variacao = anterior == null || anterior <= 0 ? null : arredondar(100 * (faturamento - anterior) / anterior, 1);
            lista.add(new MesResponse(p, Periodos.mesAno(LocalDate.of(a, mes, 1)), quantidade, arredondar(itens.getOrDefault(p, 0.0), 3),
                    faturamento, quantidade == 0 ? 0 : arredondar(faturamento / quantidade, 2), variacao, melhor > 0 && faturamento >= melhor));
            anterior = faturamento;
        }
        return lista;
    }

    // ─── Atendentes: o mês (periodo AAMM; nulo = o atual) de quem vendeu ou tem meta, do que mais faturou ───
    public List<AtendenteMesResponse> atendentesMes(Integer periodo) {
        Integer empresa = requisicaoInfo.getEmpresa();
        YearMonth mes = periodo == null ? YearMonth.now() : YearMonth.of(2000 + periodo / 100, periodo % 100);
        int numero = periodo(mes.getYear(), mes.getMonthValue());
        Map<Integer, Object[]> vendas = new HashMap<>();
        for (Object[] l : repository.vendasPorAtendente(empresa, numero, numero))
            vendas.put((Integer) l[0], l);
        // mês corrente: projeta pelo ritmo dos dias já passados; mês fechado: o faturado é o final
        LocalDate hoje = LocalDate.now();
        double fator = mes.equals(YearMonth.from(hoje)) ? (double) mes.lengthOfMonth() / hoje.getDayOfMonth() : 1;

        List<AtendenteMesResponse> lista = new ArrayList<>();
        for (UsuarioEntity u : usuarioRepository.findByEmpresaOrderByNome(empresa)) {
            Object[] v = vendas.get(u.getId());
            if (v == null && (u.getMeta() <= 0 || u.isInativo()))
                continue;
            long quantidade = v == null ? 0 : ((Number) v[2]).longValue();
            double faturamento = v == null ? 0 : arredondar(numero(v[3]), 2);
            lista.add(new AtendenteMesResponse(u.getId(), u.getNome(), u.getMeta(), quantidade, faturamento,
                    quantidade == 0 ? 0 : arredondar(faturamento / quantidade, 2), arredondar(faturamento * fator, 2)));
        }
        lista.sort((x, y) -> Double.compare(y.faturamento(), x.faturamento()));
        return lista;
    }

    // ─── Atendentes: a matriz Atendente (linha) x mês do ano (coluna), em vendas e faturamento; do que mais faturou ───
    public List<AtendenteAnoResponse> atendentesAno(Integer ano) {
        Integer empresa = requisicaoInfo.getEmpresa();
        int a = ano == null ? LocalDate.now().getYear() : ano;
        Map<Integer, String> nomes = new HashMap<>();
        for (UsuarioEntity u : usuarioRepository.findByEmpresaOrderByNome(empresa))
            nomes.put(u.getId(), u.getNome());
        Map<Integer, long[]> quantidades = new LinkedHashMap<>();
        Map<Integer, double[]> valores = new HashMap<>();
        for (Object[] l : repository.vendasPorAtendente(empresa, periodo(a, 1), periodo(a, 12))) {
            Integer atendente = (Integer) l[0];
            int m = (Integer) l[1] % 100 - 1;
            quantidades.computeIfAbsent(atendente, k -> new long[12])[m] = ((Number) l[2]).longValue();
            valores.computeIfAbsent(atendente, k -> new double[12])[m] = arredondar(numero(l[3]), 2);
        }
        List<AtendenteAnoResponse> lista = new ArrayList<>();
        quantidades.forEach((atendente, q) -> lista.add(new AtendenteAnoResponse(atendente, nomes.get(atendente), q, valores.get(atendente),
                Arrays.stream(q).sum(), arredondar(Arrays.stream(valores.get(atendente)).sum(), 2))));
        lista.sort((x, y) -> Double.compare(y.valor(), x.valor()));
        return lista;
    }

    // ─── Produtos: o ranking do intervalo de períodos (AAMM), do que mais faturou, com a curva ABC ───
    public List<RankingResponse> ranking(int de, int ate) {
        Integer empresa = requisicaoInfo.getEmpresa();
        Map<Integer, String> unidades = unidades(empresa);
        List<Object[]> linhas = new ArrayList<>(repository.porProduto(empresa, Math.min(de, ate), Math.max(de, ate)));
        linhas.sort((x, y) -> Double.compare(numero(y[3]), numero(x[3])));
        double total = linhas.stream().mapToDouble(l -> numero(l[3])).sum();
        List<RankingResponse> lista = new ArrayList<>();
        double acumulado = 0;
        int posicao = 0;
        for (Object[] l : linhas) {
            double valor = numero(l[3]);
            double participacao = total > 0 ? 100 * valor / total : 0;
            // a curva é de quem está antes: o produto que cruza os 80% ainda é A
            String curva = acumulado < 80 ? "A" : acumulado < 95 ? "B" : "C";
            acumulado += participacao;
            Integer produto = (Integer) l[0];
            lista.add(new RankingResponse(++posicao, produto, (String) l[1], unidades.get(produto), arredondar(numero(l[2]), 3),
                    arredondar(valor, 2), arredondar(participacao, 1), arredondar(acumulado, 1), curva));
        }
        return lista;
    }

    // ─── Produtos: a matriz Produto (linha) x mês do ano (coluna), em quantidade e valor; do que mais faturou ───
    public List<MatrizResponse> matriz(Integer ano) {
        Integer empresa = requisicaoInfo.getEmpresa();
        int a = ano == null ? LocalDate.now().getYear() : ano;
        Map<Integer, String> unidades = unidades(empresa);
        Map<Integer, String> nomes = new HashMap<>();
        for (Object[] l : repository.porProduto(empresa, periodo(a, 1), periodo(a, 12)))
            nomes.put((Integer) l[0], (String) l[1]);
        Map<Integer, double[][]> celulas = new LinkedHashMap<>();
        for (Object[] l : repository.porProdutoEPeriodo(empresa, periodo(a, 1), periodo(a, 12))) {
            double[][] c = celulas.computeIfAbsent((Integer) l[0], k -> new double[2][12]);
            int mes = (Integer) l[1] % 100 - 1;
            c[0][mes] = arredondar(numero(l[2]), 3);
            c[1][mes] = arredondar(numero(l[3]), 2);
        }
        List<MatrizResponse> lista = new ArrayList<>();
        celulas.forEach((produto, c) -> lista.add(new MatrizResponse(produto, nomes.get(produto), unidades.get(produto), c[0], c[1],
                arredondar(Arrays.stream(c[0]).sum(), 3), arredondar(Arrays.stream(c[1]).sum(), 2))));
        lista.sort((x, y) -> Double.compare(y.valor(), x.valor()));
        return lista;
    }

    // ─── Produtos: as metas de venda do mês (periodo AAMM; nulo = o atual), com a projeção até o fim do mês. A meta do
    // produto de venda é por dia: a do mês é ela x os dias do mês ───
    public List<MetaResponse> metas(Integer periodo) {
        Integer empresa = requisicaoInfo.getEmpresa();
        YearMonth mes = periodo == null ? YearMonth.now() : YearMonth.of(2000 + periodo / 100, periodo % 100);
        int numero = periodo(mes.getYear(), mes.getMonthValue());
        Map<Integer, double[]> vendido = new HashMap<>();
        for (Object[] l : repository.porProduto(empresa, numero, numero))
            vendido.put((Integer) l[0], new double[]{numero(l[2]), numero(l[3])});
        // mês corrente: projeta pelo ritmo dos dias já passados; mês fechado: o vendido é o final
        LocalDate hoje = LocalDate.now();
        boolean corrente = mes.equals(YearMonth.from(hoje));
        double fator = corrente ? (double) mes.lengthOfMonth() / hoje.getDayOfMonth() : 1;

        List<MetaResponse> lista = new ArrayList<>();
        for (ProdutoEntity p : produtoRepository.findByEmpresaAndTipoAndInativoFalseOrderByNome(empresa, ProdutoTipo.P)) {
            if (!p.isVenda())
                continue;
            double[] v = vendido.getOrDefault(p.getId(), new double[]{0, 0});
            double metaDia = p.getEstoque().getMeta();
            double meta = arredondar(metaDia * mes.lengthOfMonth(), 3);
            // nas casas da unidade (UN inteiro: "19,4 latas" vira 19; KG com 3 casas)
            double projecao = arredondar(v[0] * fator, p.getUnidade() == null ? 3 : p.getUnidade().getCasasDecimais());
            String situacao = meta <= 0 ? "SEM_META" : v[0] >= meta ? "BATIDA" : projecao >= meta ? "NO_RITMO"
                    : projecao >= meta * 0.7 ? "ATENCAO" : "ABAIXO";
            double percentual = meta <= 0 ? 0 : arredondar(100 * v[0] / meta, 1);
            lista.add(new MetaResponse(p.getId(), p.getNome(), unidade(p), metaDia, meta, arredondar(v[0], 3), arredondar(v[1], 2),
                    projecao, percentual, situacao));
        }
        return lista;
    }

    /**
     * ─── Produtos: o estoque por família, sem consultar vendas (leve): o produto de venda (mínimo por dia) com os de
     * compra ligados a ele pela conversão (mínimo no mês). O total em unidades de venda dura total / mínimo diário dias.
     * Ações: venda abaixo do mínimo do dia com fardo no depósito = "Abrir N"; sem fardo = "Repor N"; compra abaixo
     * do mínimo do mês = "Comprar N". As famílias com problema vêm primeiro.
     */
    public List<EstoqueResponse> estoque() {
        Integer empresa = requisicaoInfo.getEmpresa();
        Map<Integer, ProdutoEntity> produtos = new LinkedHashMap<>();
        for (ProdutoEntity p : produtoRepository.findByEmpresaAndTipoAndInativoFalseOrderByNome(empresa, ProdutoTipo.P))
            if (p.getEstoque().isAtivo())
                produtos.put(p.getId(), p);
        // destino (venda) -> as conversões que chegam nele (origem = compra)
        Map<Integer, List<ProdutoConversaoEntity>> origens = new HashMap<>();
        Set<Integer> ligados = new HashSet<>();
        for (ProdutoConversaoEntity c : conversaoRepository.findByEmpresaAndInativoFalseOrderByOrigemNomeAscDestinoNomeAsc(empresa)) {
            if (!produtos.containsKey(c.getOrigem().getId()) || !produtos.containsKey(c.getDestino().getId()))
                continue;
            origens.computeIfAbsent(c.getDestino().getId(), k -> new ArrayList<>()).add(c);
            ligados.add(c.getOrigem().getId());
        }

        List<EstoqueResponse> familias = new ArrayList<>();
        for (ProdutoEntity p : produtos.values()) {
            List<ProdutoConversaoEntity> dele = origens.getOrDefault(p.getId(), List.of());
            // o só de compra que já aparece numa família (pela conversão) não vira família própria
            if (!p.isVenda() && dele.isEmpty() && ligados.contains(p.getId()))
                continue;
            List<EstoqueResponse.Item> itens = new ArrayList<>();
            double minimo = p.getEstoque().getMinimo();
            double faltaVenda = p.isVenda() ? Math.max(0, minimo - p.getEstoque().getAtual()) : 0;
            double total = Math.max(0, p.getEstoque().getAtual());
            String acaoVenda = null;
            for (ProdutoConversaoEntity c : dele) {
                ProdutoEntity o = produtos.get(c.getOrigem().getId());
                double saldo = o.getEstoque().getAtual();
                total += Math.max(0, saldo) * c.getFator();
                // abre o suficiente para cobrir o mínimo do dia, até o que tem no depósito
                if (faltaVenda > 0 && acaoVenda == null && saldo > 0)
                    acaoVenda = "Abrir " + numero(Math.min(saldo, Math.ceil(faltaVenda / c.getFator()))) + " " + sigla(o);
                itens.add(item(o, c.getFator()));
            }
            if (faltaVenda > 0 && acaoVenda == null)
                acaoVenda = "Repor " + numero(Math.ceil(faltaVenda)) + " " + sigla(p);
            EstoqueResponse.Item principal = item(p, null);
            if (p.isVenda())
                principal = new EstoqueResponse.Item(principal.produto(), principal.nome(), principal.unidade(), true, principal.saldo(),
                        principal.minimo(), principal.maximo(), null, principal.falta(), principal.situacao(), acaoVenda);
            itens.add(0, principal);
            Double dura = p.isVenda() && minimo > 0 ? Math.floor(total / minimo) : null;
            String situacao = itens.stream().map(EstoqueResponse.Item::situacao)
                    .min(Comparator.comparingInt(PerformanceService::gravidade)).orElse("OK");
            familias.add(new EstoqueResponse(p.getNome(), unidade(p), arredondar(total, 3), dura, situacao, itens));
        }
        familias.sort(Comparator.comparingInt((EstoqueResponse f) -> gravidade(f.situacao())).thenComparing(EstoqueResponse::nome));
        return familias;
    }

    // um produto na família: venda = mínimo por dia (FALTAR); só de compra = mínimo no mês (COMPRAR, com a ação)
    private static EstoqueResponse.Item item(ProdutoEntity p, Double fator) {
        double saldo = p.getEstoque().getAtual();
        double minimo = p.getEstoque().getMinimo();
        double maximo = p.getEstoque().getMaximo();
        double falta = Math.max(0, minimo - saldo);
        boolean venda = fator == null && p.isVenda();
        String situacao = minimo <= 0 && maximo <= 0 ? "SEM_LIMITE"
                : falta > 0 ? (venda ? "FALTAR" : "COMPRAR")
                : maximo > 0 && saldo > maximo ? "ESTRAGAR" : "OK";
        String acao = !venda && falta > 0 ? "Comprar " + numero(Math.ceil(falta)) + " " + sigla(p) : null;
        return new EstoqueResponse.Item(p.getId(), p.getNome(), unidade(p), venda, saldo, minimo, maximo, fator, arredondar(falta, 3), situacao, acao);
    }

    private static int gravidade(String situacao) {
        return switch (situacao) {
            case "FALTAR" -> 0;
            case "COMPRAR" -> 1;
            case "ESTRAGAR" -> 2;
            case "OK" -> 3;
            default -> 4;
        };
    }

    private Map<Integer, String> unidades(Integer empresa) {
        Map<Integer, String> mapa = new HashMap<>();
        for (ProdutoEntity p : produtoRepository.findByEmpresaAndTipoAndInativoFalseOrderByNome(empresa, ProdutoTipo.P))
            mapa.put(p.getId(), unidade(p));
        return mapa;
    }

    private static int periodo(int ano, int mes) {
        return Periodos.anoMes(LocalDate.of(ano, mes, 1));
    }

    private static String unidade(ProdutoEntity p) {
        return p.getUnidade() == null ? null : p.getUnidade().name();
    }

    private static String sigla(ProdutoEntity p) {
        return p.getUnidade() == null ? "" : p.getUnidade().getSigla();
    }

    private static String numero(double valor) {
        return valor == Math.rint(valor) ? String.valueOf((long) valor) : String.valueOf(valor).replace('.', ',');
    }

    private static double numero(Object valor) {
        return valor == null ? 0 : ((Number) valor).doubleValue();
    }

    private static double arredondar(double valor, int casas) {
        double fator = Math.pow(10, casas);
        return Math.round(valor * fator) / fator;
    }
}
