package simplespdv.app.fiscal;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import simplespdv.infra.business.RegistroIncompativelException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.function.Function;

/**
 * O cliente do serviço de notas da IzaTec (izapay-nfe): tudo que é da SEFAZ (certificado, busca pela chave, leitura do
 * XML, emissão da NFC-e) é com ele; aqui chega a nota pronta. Configuração: NFE_URL e NFE_TOKEN (dados\nfe.txt).
 * Troca CNPJ + token por um acesso de 8h, guardado até perto de expirar; recusado (o serviço reiniciou): pede outro.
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
        // a busca espera a SEFAZ (consulta, ciência e nova consulta): pode passar de um minuto
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        fabrica.setReadTimeout(Duration.ofSeconds(170));
        this.http = url == null || url.isBlank() ? null
                : RestClient.builder().requestFactory(fabrica).baseUrl(url.trim().replaceAll("/+$", "")).build();
        this.token = token == null ? "" : token.trim();
        this.json = json;
    }

    public NotaEntrada porChave(String cnpj, String chave) {
        return entrada(chamar(cnpj, a -> enviar("/entradas", a, Map.of("chave", chave), NotaEntrada.class)));
    }

    public NotaEntrada porXml(String cnpj, String xml) {
        return entrada(chamar(cnpj, a -> enviar("/entradas/xml", a, Map.of("xml", xml), NotaEntrada.class)));
    }

    // a nota emitida. status: AU autorizada | RJ rejeitada (o motivo diz por quê) | DN denegada | PE sem resposta
    public record NotaEmitida(Integer id, String ambiente, String serie, Long numero, String status, String chave, String protocolo,
                              LocalDateTime autorizacao, String motivo) {
    }

    // a mesma operação enviada de novo devolve a nota que já existe: nunca saem duas da mesma venda
    public NotaEmitida emitir(String cnpj, Map<String, Object> pedido) {
        NotaEmitida nota = chamar(cnpj, a -> enviar("/notas", a, pedido, NotaEmitida.class));
        if (nota == null || nota.status() == null)
            throw outroEndereco();
        return nota;
    }

    // o XML da nota (autorizada: o que vale, com o protocolo e o endereço do QR Code)
    public byte[] xml(String cnpj, Integer nota) {
        return chamar(cnpj, a -> http.get().uri("/notas/{id}/xml", nota).header(HttpHeaders.AUTHORIZATION, "Bearer " + a)
                .retrieve().body(byte[].class));
    }

    private static NotaEntrada entrada(NotaEntrada nota) {
        if (nota == null || nota.chave() == null || nota.itens() == null)
            throw outroEndereco();
        return nota;
    }

    private static RegistroIncompativelException outroEndereco() {
        return new RegistroIncompativelException("O endereço em NFE_URL não é o do serviço de notas: confira dados\\nfe.txt");
    }

    private <T> T enviar(String caminho, String acesso, Map<String, ?> corpo, Class<T> tipo) {
        return http.post().uri(caminho).header(HttpHeaders.AUTHORIZATION, "Bearer " + acesso)
                .contentType(MediaType.APPLICATION_JSON).body(corpo).retrieve().body(tipo);
    }

    private <T> T chamar(String cnpj, Function<String, T> chamada) {
        if (http == null || token.isEmpty())
            throw new RegistroIncompativelException("O serviço de notas não está configurado: informe NFE_URL e NFE_TOKEN em dados\\nfe.txt e reinicie");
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
        } catch (RestClientException e) {
            // sem conexão, demorou demais ou a resposta não é a do serviço (uma página, por exemplo)
            log.warn("Serviço de notas sem resposta: {}", e.getMessage());
            throw new RegistroIncompativelException("O serviço de notas não respondeu: confira se ele está no ar e tente de novo");
        }
    }

    private synchronized String acesso(String cnpj, boolean renovar) {
        if (!renovar && acesso != null && cnpj.equals(cnpjDoAcesso) && OffsetDateTime.now().isBefore(expiracao.minusMinutes(5)))
            return acesso;
        JsonNode r = http.post().uri("/acessos").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("cnpj", cnpj, "token", token)).retrieve().body(JsonNode.class);
        if (r == null || !r.hasNonNull("acesso"))
            throw outroEndereco();
        expiracao = OffsetDateTime.parse(r.get("expiracao").asString());
        cnpjDoAcesso = cnpj;
        acesso = r.get("acesso").asString();
        return acesso;
    }

    // a mensagem do serviço ({"mensagem": "..."}), para quem está importando
    private String mensagem(RestClientResponseException e) {
        try {
            JsonNode corpo = json.readTree(e.getResponseBodyAsString());
            if (corpo.hasNonNull("mensagem")) {
                String m = corpo.get("mensagem").asString();
                return "Emitente não autorizado".equals(m)
                        ? "O serviço de notas não reconheceu a empresa: confira o CNPJ (Sistema › Empresa) e o NFE_TOKEN (dados\\nfe.txt)" : m;
            }
        } catch (Exception ignorado) {
            // sem corpo JSON
        }
        return "O serviço de notas respondeu " + e.getStatusCode().value();
    }
}
