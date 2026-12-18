package simplespdv.app.operacoes.pagamento;

import simplespdv.app.operacoes.operacao.OperacaoMovimento;
import simplespdv.infra.security.RequisicaoInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

// Financeiro: previsto = a prazo, de/até no vencimento | realizado = pagos, de/até no dia do pagamento
@Service
public class PagamentoService {
    private static final LocalDate DATA_MINIMA = LocalDate.of(2000, 1, 1);
    private static final LocalDate DATA_MAXIMA = LocalDate.of(2100, 12, 31);

    @Autowired
    private PagamentoRepository repository;
    @Autowired
    private RequisicaoInfo requisicaoInfo;

    public Page<PagamentoFinanceiroResponse> listar(OperacaoMovimento movimento, boolean previsto, String localiza,
                                                    LocalDate de, LocalDate ate, Pageable pageable) {
        // a ordem é fixa na consulta (vencimento ou pagamento)
        Pageable pagina = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        Integer empresa = requisicaoInfo.getEmpresa();
        // entradas e saídas juntas (movimento nulo = o caixa das Movimentações): do mais antigo, por dia e operação
        if (!previsto && movimento == null)
            return repository.listarCaixa(empresa, null, nome(localiza), inicio(de), fim(ate), pagina);
        return previsto
                ? repository.listarPrevistos(empresa, movimento, nome(localiza), inicio(de), fim(ate), pagina)
                : repository.listarRealizados(empresa, movimento, nome(localiza), inicio(de), fim(ate), pagina);
    }

    public List<TotalMeioResponse> totalizar(OperacaoMovimento movimento, boolean previsto, String localiza, LocalDate de, LocalDate ate) {
        Integer empresa = requisicaoInfo.getEmpresa();
        return previsto
                ? repository.totalizarPrevistos(empresa, movimento, nome(localiza), inicio(de), fim(ate))
                : repository.totalizarRealizados(empresa, movimento, nome(localiza), inicio(de), fim(ate));
    }

    private static String nome(String localiza) {
        return localiza == null ? "" : localiza.trim().toUpperCase();
    }

    private static LocalDate inicio(LocalDate de) {
        return de == null ? DATA_MINIMA : de;
    }

    private static LocalDate fim(LocalDate ate) {
        return ate == null ? DATA_MAXIMA : ate;
    }
}
