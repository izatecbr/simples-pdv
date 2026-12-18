package simplespdv.app.cadastros.fornecedor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import simplespdv.app.comum.Celular;
import simplespdv.app.comum.Domicilio;
import simplespdv.app.cadastros.fornecedor.resource.FornecedorRequest;
import simplespdv.app.cadastros.fornecedor.resource.FornecedorResponse;
import simplespdv.infra.business.BusinessException;
import simplespdv.infra.business.ConsultaException;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.security.RequisicaoInfo;
import simplespdv.infra.util.Textos;
import simplespdv.infra.util.Validacoes;

import java.util.Objects;

// Fornecedores da empresa: incluir, alterar e consultar
@Slf4j
@Service
public class FornecedorService {
    @Autowired
    private FornecedorRepository repository;
    @Autowired
    private RequisicaoInfo requisicaoInfo;

    @Transactional
    public Integer incluir(FornecedorRequest requisicao) {
        return gravar(new FornecedorEntity(), requisicao);
    }

    @Transactional
    public Integer alterar(Integer id, FornecedorRequest requisicao) {
        return gravar(buscarEntity(id), requisicao);
    }

    private Integer gravar(FornecedorEntity entidade, FornecedorRequest requisicao) {
        // só o nome é obrigatório; o CPF/CNPJ, se informado, é validado (e único na empresa)
        String cpfCnpj = Textos.cpfCnpj(requisicao.getCpfCnpj());
        requisicao.setCpfCnpj(cpfCnpj == null || cpfCnpj.isBlank() ? null : cpfCnpj);
        Validacoes.requerido(requisicao.getNome(), "Nome");
        if (requisicao.getCpfCnpj() != null)
            Validacoes.cpfCnpj(requisicao.getCpfCnpj(), "CPF/CNPJ");
        Integer id = entidade.getId() == null ? 0 : entidade.getId();
        if (requisicao.getCpfCnpj() != null
                && repository.existsByEmpresaAndCpfCnpjAndIdNot(requisicaoInfo.getEmpresa(), requisicao.getCpfCnpj(), id))
            throw new RegistroIncompativelException("Já existe um fornecedor com este CPF/CNPJ nesta empresa");

        entidade.setEmpresa(requisicaoInfo.getEmpresa());
        entidade.setNome(requisicao.getNome().trim());
        entidade.setCpfCnpj(requisicao.getCpfCnpj());
        entidade.setEmail(Textos.minusculo(requisicao.getEmail()));
        entidade.setCelular(requisicao.getCelular() == null ? new Celular() : requisicao.getCelular());
        entidade.setDomicilio(requisicao.getDomicilio() == null ? new Domicilio() : requisicao.getDomicilio());
        try {
            repository.saveAndFlush(entidade);
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException("Fornecedor duplicado, revise o campo CPF/CNPJ",
                    "Já existe um fornecedor com este CPF/CNPJ nesta empresa.");
        }
        log.info("Fornecedor gravado: Id:{}, Nome:{}", entidade.getId(), entidade.getNome());
        return entidade.getId();
    }

    // emitente da nota sem fornecedor: cadastrado com nome e CNPJ (o resto se completa depois)
    @Transactional
    public FornecedorEntity incluirDaNota(String nome, String cnpj) {
        FornecedorEntity entidade = new FornecedorEntity();
        entidade.setEmpresa(requisicaoInfo.getEmpresa());
        entidade.setNome(nome);
        entidade.setCpfCnpj(Textos.cpfCnpj(cnpj));
        repository.save(entidade);
        log.info("Fornecedor cadastrado pela nota: Id:{}, Nome:{}", entidade.getId(), entidade.getNome());
        return entidade;
    }

    public FornecedorEntity buscarEntity(Integer id) {
        FornecedorEntity entidade = repository.findById(id).orElseThrow(RegistroNaoLocalizadoException::new);
        if (!Objects.equals(entidade.getEmpresa(), requisicaoInfo.getEmpresa()))
            throw new RegistroNaoLocalizadoException();
        return entidade;
    }

    public Page<FornecedorResponse> listar(String localiza, Pageable pageable) {
        try {
            return repository.findByEmpresaAndLocalizaContaining(requisicaoInfo.getEmpresa(), Textos.localiza(localiza), pageable);
        } catch (Exception e) {
            log.error("##ERRO:FornecedorService.listar: Ao tentar listar fornecedores", e);
            throw new ConsultaException("Fornecedores");
        }
    }
}
