package simplespdv.app.operacoes.movimentacao;

import simplespdv.infra.security.RequisicaoInfo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

// Movimentações: as operações do período (o caixa do dia)
@Slf4j
@Service
public class MovimentacaoService {
    @Autowired
    private MovimentacaoRepository repository;
    @Autowired
    private RequisicaoInfo requisicaoInfo;

    // de/até: dia da operação; vazio = hoje. A ordem é fixa na consulta: só a paginação vem do front
    public Page<MovimentacaoResponse> listar(LocalDate de, LocalDate ate, Pageable pageable) {
        LocalDate hoje = LocalDate.now();
        return repository.listar(requisicaoInfo.getEmpresa(), de == null ? hoje : de, ate == null ? hoje : ate,
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
    }

}
