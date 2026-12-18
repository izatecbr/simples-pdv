package simplespdv.app.operacoes.operacao;

import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.security.RequisicaoInfo;
import simplespdv.infra.util.Textos;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

// a operação da empresa por inteiro (itens e pagamentos) e a observação dela
@Service
public class OperacaoConsultaService {
    @Autowired
    private OperacaoRepository repository;
    @Autowired
    private RequisicaoInfo requisicaoInfo;

    public OperacaoEntity buscar(Integer id) {
        return repository.findById(id)
                .filter(o -> Objects.equals(o.getEmpresa(), requisicaoInfo.getEmpresa()))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Operação", id));
    }

    @Transactional
    public Integer alterarObservacao(Integer id, String observacao) {
        OperacaoEntity operacao = buscar(id);
        operacao.setObservacao(observacao == null || observacao.isBlank() ? null : Textos.ajusta(observacao.trim(), 2000));
        repository.save(operacao);
        return id;
    }
}
