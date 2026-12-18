package simplespdv.app.acessos;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import simplespdv.app.comum.Endereco;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.security.RequisicaoInfo;
import simplespdv.infra.util.Textos;
import simplespdv.infra.util.Validacoes;

import java.util.Locale;

// os dados da loja da sessão: consultar (todos) e alterar (admin)
@Slf4j
@Service
@RequiredArgsConstructor
public class EmpresaService {
    private final EmpresaRepository repository;
    private final RequisicaoInfo requisicaoInfo;

    public EmpresaEntity atual() {
        Integer id = requisicaoInfo.getEmpresa();
        return repository.findById(id == null ? 0 : id).orElseThrow(() -> new RegistroNaoLocalizadoException("Empresa", id));
    }

    @Transactional
    public EmpresaEntity alterar(EmpresaRequest dados) {
        EmpresaEntity empresa = atual();
        String nome = texto(dados.getNome(), 80);
        if (nome == null)
            throw new RegistroIncompativelException("Informe a razão social (ou o nome completo)");
        String fantasia = texto(dados.getFantasia(), 80);
        String cpfCnpj = Textos.digitos(dados.getCpfCnpj());
        if (cpfCnpj != null && cpfCnpj.isEmpty())
            cpfCnpj = null;
        if (cpfCnpj != null && !Validacoes.cpfCnpj(cpfCnpj))
            throw new RegistroIncompativelException("CPF/CNPJ inválido");
        String email = texto(dados.getEmail(), 80);
        if (email != null && !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))
            throw new RegistroIncompativelException("E-mail inválido");
        empresa.setNome(nome);
        empresa.setFantasia(fantasia == null ? nome : fantasia);
        empresa.setCpfCnpj(cpfCnpj);
        empresa.setTelefone(texto(Textos.digitos(dados.getTelefone()), 20));
        empresa.setEmail(email == null ? null : email.toLowerCase(Locale.ROOT));
        empresa.setEndereco(endereco(dados.getEndereco()));
        repository.save(empresa);
        log.info("Dados da empresa {} alterados por {}", empresa.getId(), requisicaoInfo.getLogin());
        return empresa;
    }

    private static Endereco endereco(Endereco informado) {
        Endereco e = new Endereco();
        if (informado == null)
            return e;
        String cep = Textos.digitos(informado.getCep());
        e.setCep(cep == null || cep.isEmpty() ? null : texto(cep, 10));
        e.setLogradouro(texto(informado.getLogradouro(), 80));
        e.setNumero(texto(informado.getNumero(), 10));
        e.setComplemento(texto(informado.getComplemento(), 40));
        e.setBairro(texto(informado.getBairro(), 40));
        e.setCidade(texto(informado.getCidade(), 80));
        String uf = texto(informado.getUf(), 2);
        e.setUf(uf == null ? null : uf.toUpperCase(Locale.ROOT));
        e.setIbge(informado.getIbge());
        return e;
    }

    // aparado e cortado no tamanho da coluna; vazio = nulo
    private static String texto(String valor, int tamanho) {
        if (valor == null || valor.isBlank())
            return null;
        String t = valor.trim();
        return t.length() > tamanho ? t.substring(0, tamanho) : t;
    }
}
