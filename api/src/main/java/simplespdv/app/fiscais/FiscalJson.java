package simplespdv.app.fiscais;

import simplespdv.infra.business.RegistroIncompativelException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

// Lê e grava os jsonb fiscais (empresa, produto, item) nas classes de cada um
@Component
@RequiredArgsConstructor
public class FiscalJson {
    private final JsonMapper json;

    public <T> T ler(String conteudo, Class<T> tipo, String dono) {
        if (conteudo == null || conteudo.isBlank())
            return null;
        try {
            return json.readValue(conteudo, tipo);
        } catch (JacksonException e) {
            // não repassa o conteúdo: o da empresa tem segredo
            throw new RegistroIncompativelException("Dados fiscais inválidos: " + dono);
        }
    }

    public String gravar(Object valor) {
        return valor == null ? null : json.writeValueAsString(valor);
    }
}
