package simplespdv.app.cadastros.cadastro;

import simplespdv.app.comum.Nominal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import simplespdv.app.cadastros.cliente.ClienteEntity;
import simplespdv.app.cadastros.cliente.ClienteRepository;
import simplespdv.app.cadastros.fornecedor.FornecedorEntity;
import simplespdv.app.cadastros.fornecedor.FornecedorRepository;
import simplespdv.infra.business.RegistroNaoLocalizadoException;

import java.util.Objects;

/**
 * Resolve o { id, nome } vindo da tela em cliente ou fornecedor da empresa: confere se existe e é da mesma empresa
 * (a FK garante a existência; a empresa só o service garante) e grava o nome atual do cadastro.
 * Sem id informado devolve null (nominal é opcional onde a regra permitir).
 */
@Service
public class NominalService {
    @Autowired
    private ClienteRepository clienteRepository;
    @Autowired
    private FornecedorRepository fornecedorRepository;

    public Nominal cliente(Nominal informado, Integer empresa) {
        if (informado == null || informado.getId() == null)
            return null;
        ClienteEntity cliente = clienteRepository.findByIdAndEmpresa(informado.getId(), empresa)
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Cliente", informado.getId()));
        return Nominal.cliente(cliente.getId(), cliente.getNome());
    }

    public Nominal fornecedor(Nominal informado, Integer empresa) {
        if (informado == null || informado.getId() == null)
            return null;
        FornecedorEntity fornecedor = fornecedorRepository.findById(informado.getId())
                .filter(f -> Objects.equals(f.getEmpresa(), empresa))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Fornecedor", informado.getId()));
        return Nominal.fornecedor(fornecedor.getId(), fornecedor.getNome());
    }

    // receita (R) = cliente | despesa (D) = fornecedor
    public Nominal porMovimento(boolean receita, Nominal informado, Integer empresa) {
        return receita ? cliente(informado, empresa) : fornecedor(informado, empresa);
    }
}
