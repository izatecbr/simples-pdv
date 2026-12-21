package simplespdv.app.acesso;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import simplespdv.infra.business.RegistroIncompativelException;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class EmpresaService {
    private final EmpresaRepository repository;

    public Optional<EmpresaEntity> buscar() {
        return repository.findFirstByOrderById();
    }

    // a empresa da instalação; sem ela, as notas não entram (o destinatário precisa ser ela)
    public EmpresaEntity atual() {
        return buscar().orElseThrow(() -> new RegistroIncompativelException("Cadastre a empresa primeiro (Sistema › Empresa)"));
    }

    @Transactional
    public EmpresaEntity salvar(EmpresaRequest dados) {
        String cnpj = digitos(dados.getCnpj());
        if (cnpj.length() != 14)
            throw new RegistroIncompativelException("CNPJ inválido: informe os 14 dígitos");
        if (dados.getRazao() == null || dados.getRazao().isBlank())
            throw new RegistroIncompativelException("Informe a razão social");
        String uf = dados.getUf() == null ? "" : dados.getUf().trim().toUpperCase();
        if (!uf.matches("[A-Z]{2}"))
            throw new RegistroIncompativelException("Informe a UF (ex.: PI)");
        EmpresaEntity empresa = buscar().orElseGet(EmpresaEntity::new);
        empresa.setCnpj(cnpj);
        empresa.setRazao(dados.getRazao().trim());
        empresa.setFantasia(vazio(dados.getFantasia()) ? null : dados.getFantasia().trim());
        empresa.setIe(vazio(dados.getIe()) ? null : digitos(dados.getIe()));
        empresa.setUf(uf);
        empresa.setAmbiente("H".equals(dados.getAmbiente()) ? "H" : "P");
        if (!vazio(dados.getCertSenha()))
            empresa.setCertSenha(dados.getCertSenha());
        return repository.save(empresa);
    }

    private static String digitos(String texto) {
        return texto == null ? "" : texto.replaceAll("\\D", "");
    }

    private static boolean vazio(String texto) {
        return texto == null || texto.isBlank();
    }
}
