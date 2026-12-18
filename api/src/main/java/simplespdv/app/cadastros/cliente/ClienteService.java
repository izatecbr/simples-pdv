package simplespdv.app.cadastros.cliente;

import simplespdv.app.cadastros.cliente.resource.ClienteRequest;
import simplespdv.app.cadastros.cliente.resource.ClienteResponse;
import simplespdv.app.comum.Celular;
import simplespdv.app.comum.Domicilio;
import simplespdv.infra.business.BusinessException;
import simplespdv.infra.business.ConsultaException;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.security.RequisicaoInfo;
import simplespdv.infra.util.Textos;
import simplespdv.infra.util.Validacoes;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class ClienteService {
    @Autowired
    private ClienteRepository repository;
    @Autowired
    private RequisicaoInfo requisicaoInfo;

    @Transactional
    public Integer incluir(ClienteRequest requisicao) {
        ClienteEntity entidade = new ClienteEntity();
        return gravar(entidade, requisicao);
    }

    @Transactional
    public Integer alterar(Integer id, ClienteRequest requisicao) {
        return gravar(buscarEntity(id), requisicao);
    }

    private Integer gravar(ClienteEntity entidade, ClienteRequest requisicao) {
        Validacoes.requerido(requisicao.getNome(), "Nome");
        //Validacoes.requerido(requisicao.getCelular(), "Celular");
        //Validacoes.requerido(requisicao.getCelular().getNumero(), "Celular");
        String cpfCnpj = Textos.cpfCnpj(requisicao.getCpfCnpj(),true);
        Integer id = entidade.getId() == null ? 0 : entidade.getId();

        if(requisicao.getCelular()!=null && requisicao.getCelular().getNumero()!=null) {
            if (repository.existsByEmpresaAndCelularNumeroAndIdNot(requisicaoInfo.getEmpresa(), requisicao.getCelular().getNumero(), id))
                throw new RegistroIncompativelException("Já existe um cliente com este celular nesta empresa");
        }

        if (cpfCnpj != null){
            Validacoes.cpfCnpj(cpfCnpj, "CPF/CNPJ");
            if(repository.existsByEmpresaAndCpfCnpjAndIdNot(requisicaoInfo.getEmpresa(), cpfCnpj, id))
            throw new RegistroIncompativelException("Já existe um cliente com este CPF/CNPJ nesta empresa");
        }

        String email = Textos.minusculo(requisicao.getEmail(),true);
        if (email != null && repository.existsByEmpresaAndEmailAndIdNot(requisicaoInfo.getEmpresa(), email.trim(), id))
            throw new RegistroIncompativelException("Já existe um cliente com este email nesta empresa");

        if(requisicao.getCelular()!=null){
            Celular celular = entidade.getCelular();
            celular.setNumero(requisicao.getCelular().getNumero());
            celular.setWhatsapp(requisicao.getCelular().isWhatsapp());
        }

        entidade.setEmpresa(requisicaoInfo.getEmpresa());
        entidade.setNome(requisicao.getNome().trim());
        entidade.setCpfCnpj(cpfCnpj);
        entidade.setEmail(email);
        entidade.setAniversario(requisicao.getAniversario());
        entidade.setDomicilio(requisicao.getDomicilio() == null ? new Domicilio() : requisicao.getDomicilio());
        try {
            repository.saveAndFlush(entidade);
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException("Cliente duplicado, revise os campos Celular e CPF/CNPJ",
                    "Já existe um cliente com este celular ou CPF/CNPJ nesta empresa.");
        }
        log.info("Cliente gravado: Id:{}, Nome:{}", entidade.getId(), entidade.getNome());
        return entidade.getId();
    }

    // só a anotação rápida (adicionais), sem passar pelo cadastro inteiro: vazio = apaga
    @Transactional
    public Integer alterarAdicionais(Integer id, String adicionais) {
        ClienteEntity entidade = buscarEntity(id);
        String texto = adicionais == null ? "" : adicionais.trim().replaceAll("\\s+", " ");
        if (texto.length() > 80)
            throw new RegistroIncompativelException("Adicionais: até 80 letras");
        entidade.setAdicionais(texto.isEmpty() ? null : texto);
        repository.save(entidade);
        log.info("Cliente {}: adicionais alterados", id);
        return id;
    }

    public ClienteEntity buscarEntity(Integer id) {
        return repository.findByIdAndEmpresa(id, requisicaoInfo.getEmpresa())
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Cliente", id));
    }

    public Page<ClienteResponse> listar(String localiza, Pageable pageable) {
        try {
            return repository.findByEmpresaAndLocalizaContaining(requisicaoInfo.getEmpresa(), Textos.localiza(localiza), pageable);
        } catch (Exception e) {
            log.error("##ERRO:ClienteService.listar: Ao tentar listar clientes", e);
            throw new ConsultaException("Clientes");
        }
    }
}
