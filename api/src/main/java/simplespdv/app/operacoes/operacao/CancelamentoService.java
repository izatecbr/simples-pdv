package simplespdv.app.operacoes.operacao;

import simplespdv.app.operacoes.pagamento.PagamentoEntity;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.security.RequisicaoInfo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * Cancelamento da operação: status L e os pagamentos a prazo em aberto cancelados. Com pagamento já recebido não
 * cancela: o estorno vem antes.
 */
@Slf4j
@Service
public class CancelamentoService {
    @Autowired
    private OperacaoRepository repository;
    @Autowired
    private RequisicaoInfo requisicaoInfo;

    @Transactional
    public Integer cancelar(Integer id) {
        OperacaoEntity operacao = repository.findById(id)
                .filter(o -> Objects.equals(o.getEmpresa(), requisicaoInfo.getEmpresa()))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Operação", id));
        if (operacao.getStatus() == OperacaoStatus.L)
            throw new RegistroIncompativelException("Esta operação já está cancelada");
        if (operacao.getPagamentos().stream().anyMatch(p -> !p.isCancelado() && p.isRealizado()))
            throw new RegistroIncompativelException("Há pagamento já recebido nesta operação: faça o estorno antes de cancelar");

        int cancelados = cancelarEmAberto(operacao);
        operacao.setStatus(OperacaoStatus.L);
        operacao.atualizarRestante();
        repository.save(operacao);
        log.info("Operação {} ({}) cancelada por {}: {} pagamento(s) a prazo cancelado(s)", id, operacao.getLocalizador(),
                requisicaoInfo.getUsuario(), cancelados);
        return id;
    }

    /**
     * Cancela os pagamentos ainda não compensados da operação (a prazo). Os já recebidos ficam como estão. Não grava:
     * quem chama salva a operação.
     */
    public int cancelarEmAberto(OperacaoEntity operacao) {
        List<PagamentoEntity> abertos = operacao.getPagamentos().stream().filter(PagamentoEntity::isEmAberto).toList();
        for (PagamentoEntity pagamento : abertos) {
            pagamento.setCancelado(true);
        }
        return abertos.size();
    }

}
