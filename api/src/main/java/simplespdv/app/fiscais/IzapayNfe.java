package simplespdv.app.fiscais;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import simplespdv.infra.business.RegistroIncompativelException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.function.Function;

/**
 * O cliente do izapay-nfe (a API da IzaTec que gera, assina, transmite e guarda a NFC-e). Configuração em
 * application.properties: simples.nfe.url (NFE_URL) e simples.nfe.token (NFE_TOKEN, o token que a IzaTec entrega à
 * loja; só no ambiente, nunca no código).
 * Troca CNPJ + token por um acesso de 8h (POST /acessos), guardado até perto de expirar; acesso recusado (o
 * izapay-nfe reiniciou, por exemplo): pede outro uma vez e repete.
 */
@Slf4j
@Component
public class IzapayNfe {
    private final RestClient http;
    private final String token;
    private final JsonMapper json;
    private String acesso;
    private OffsetDateTime expiracao;
    private String cnpjDoAcesso;

    public IzapayNfe(@Value("${simples.nfe.url:}") String url, @Value("${simples.nfe.token:}") String token, JsonMapper json) {
        this.http = url == null || url.isBlank() ? null : RestClient.builder().baseUrl(url.replaceAll("/+$", "")).build();
        this.token = token;
        this.json = json;
        if (http == null)
            log.info("izapay-nfe não configurado (simples.nfe.url): a emissão da NFC-e fica desligada");
        else
            log.info("izapay-nfe: {}", url);
    }

    public boolean configurado() {
        return http != null && token != null && !token.isBlank();
    }

    public NotaFiscal emitir(String cnpj, Map<String, Object> pedido) {
        return chamar(cnpj, acesso -> http.post().uri("/notas").header(HttpHeaders.AUTHORIZATION, "Bearer " + acesso)
                .contentType(MediaType.APPLICATION_JSON).body(pedido).retrieve().body(NotaFiscal.class));
    }

    public byte[] xml(String cnpj, Integer nota) {
        return chamar(cnpj, acesso -> http.get().uri("/notas/{id}/xml", nota).header(HttpHeaders.AUTHORIZATION, "Bearer " + acesso)
                .retrieve().body(byte[].class));
    }

    public NotaFiscal consultar(String cnpj, Integer nota) {
        return chamar(cnpj, acesso -> http.post().uri("/notas/{id}/consulta", nota).header(HttpHeaders.AUTHORIZATION, "Bearer " + acesso)
                .retrieve().body(NotaFiscal.class));
    }

    private <T> T chamar(String cnpj, Function<String, T> chamada) {
        if (!configurado())
            throw new RegistroIncompativelException("NFC-e não configurada: informe NFE_URL e NFE_TOKEN (fale com a IzaTec)");
        try {
            try {
                return chamada.apply(acesso(cnpj, false));
            } catch (RestClientResponseException e) {
                if (e.getStatusCode().value() != 401)
                    throw e;
                return chamada.apply(acesso(cnpj, true));
            }
        } catch (RestClientResponseException e) {
            throw new RegistroIncompativelException(mensagem(e));
        } catch (ResourceAccessException e) {
            log.warn("izapay-nfe sem resposta: {}", e.getMessage());
            throw new RegistroIncompativelException("O serviço de NFC-e não respondeu: tente de novo (a nota é consultada antes de reenviar)");
        }
    }

    private synchronized String acesso(String cnpj, boolean renovar) {
        if (!renovar && acesso != null && cnpj.equals(cnpjDoAcesso) && OffsetDateTime.now().isBefore(expiracao.minusMinutes(5)))
            return acesso;
        JsonNode r = http.post().uri("/acessos").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("cnpj", cnpj, "token", token)).retrieve().body(JsonNode.class);
        acesso = r.get("acesso").asString();
        expiracao = OffsetDateTime.parse(r.get("expiracao").asString());
        cnpjDoAcesso = cnpj;
        log.info("izapay-nfe: acesso liberado até {}", expiracao);
        return acesso;
    }

    // a mensagem do izapay-nfe ({"mensagem": "..."}), para o operador
    private String mensagem(RestClientResponseException e) {
        HttpStatusCode status = e.getStatusCode();
        try {
            JsonNode corpo = json.readTree(e.getResponseBodyAsString());
            if (corpo.hasNonNull("mensagem"))
                return "NFC-e: " + corpo.get("mensagem").asString();
        } catch (Exception ignorado) {
            // sem corpo JSON
        }
        return "NFC-e: o serviço respondeu " + status.value();
    }
}
