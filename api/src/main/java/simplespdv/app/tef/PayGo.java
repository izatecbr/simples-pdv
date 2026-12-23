package simplespdv.app.tef;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * A conversa com o PayGo Windows, por arquivos (https://paygodev.readme.io, "O protocolo de troca de arquivos"):
 *   Req\intpos.001   o nosso pedido (o PayGo apaga ao ler)
 *   Resp\intpos.sts  o PayGo recebeu
 *   Resp\intpos.001  o resultado (nós apagamos ao ler)
 * Cada linha é um campo: AAA-BBB = valor, sem acentos. Uma operação por vez (quem garante é o TefService).
 */
@Component
public class PayGo {
    private static final long ESPERA_RECEBIDO = 7000; // ms: o prazo da documentação
    private static final String FIM = "999-999";

    private final Path pedido, preparo, recebido, resposta;
    private final String registro;

    public PayGo(@Value("${simples.tef.pasta:}") String pasta, @Value("${simples.tef.registro:}") String registro) {
        Path raiz = Path.of(pasta.isBlank() ? "C:/PAYGO" : pasta.trim());
        this.pedido = raiz.resolve("Req").resolve("intpos.001");
        this.preparo = raiz.resolve("Req").resolve("intpos.tmp");
        this.recebido = raiz.resolve("Resp").resolve("intpos.sts");
        this.resposta = raiz.resolve("Resp").resolve("intpos.001");
        this.registro = registro.trim();
    }

    // sem o Registro de Certificação a maquininha fica desligada (o pagamento continua simulado)
    public boolean ligado() {
        return !registro.isEmpty();
    }

    public boolean instalado() {
        return Files.isDirectory(pedido.getParent()) && Files.isDirectory(resposta.getParent());
    }

    // grava o pedido e espera o PayGo dizer que recebeu. false = o PayGo não está ativo, e o pedido foi retirado
    public boolean enviar(String comando, long numero, Map<String, String> campos) throws IOException, InterruptedException {
        if (!instalado())
            return false;
        Files.deleteIfExists(recebido);
        StringBuilder t = new StringBuilder();
        linha(t, "000-000", comando);
        linha(t, "001-000", String.valueOf(numero));
        campos.forEach((c, v) -> linha(t, c, v));
        linha(t, "733-000", "210");
        linha(t, "738-000", registro);
        linha(t, FIM, "0");
        // pronto de uma vez: o PayGo não pode ler pela metade
        Files.writeString(preparo, t, StandardCharsets.US_ASCII);
        Files.move(preparo, pedido, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        for (long fim = System.currentTimeMillis() + ESPERA_RECEBIDO; System.currentTimeMillis() < fim; Thread.sleep(100))
            if (Files.exists(recebido)) {
                apagar(recebido);
                return true;
            }
        // ninguém leu: sai da pasta, para não ser cobrado depois. Se já foi lido, a operação está valendo
        return !Files.deleteIfExists(pedido);
    }

    // a resposta, quando já estiver completa. Fica na pasta até concluir()
    public Optional<Map<String, String>> resposta() throws IOException {
        if (!Files.exists(resposta))
            return Optional.empty();
        Map<String, String> campos = new LinkedHashMap<>();
        try {
            for (String l : Files.readAllLines(resposta, StandardCharsets.ISO_8859_1)) {
                int i = l.indexOf('=');
                if (i > 0)
                    campos.put(l.substring(0, i).trim(), l.substring(i + 1).trim());
            }
        } catch (FileSystemException e) {
            return Optional.empty(); // o PayGo ainda está gravando
        }
        return campos.containsKey(FIM) ? Optional.of(campos) : Optional.empty();
    }

    public void concluir() throws IOException, InterruptedException {
        apagar(resposta);
        Files.deleteIfExists(recebido);
    }

    // no Windows, o arquivo pode estar preso por um instante por quem acabou de gravar
    private static void apagar(Path arquivo) throws IOException, InterruptedException {
        for (int i = 1; ; i++)
            try {
                Files.deleteIfExists(arquivo);
                return;
            } catch (FileSystemException e) {
                if (i == 20)
                    throw e;
                Thread.sleep(100);
            }
    }

    private static void linha(StringBuilder t, String campo, String valor) {
        if (valor != null && !valor.isBlank())
            t.append(campo).append(" = ").append(Normalizer.normalize(valor, Normalizer.Form.NFD).replaceAll("[^\\x20-\\x7E]", "")).append("\r\n");
    }
}
