package simplespdv.infra.util;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

public class Identificacao {
    private static final SecureRandom ALEATORIO = new SecureRandom();

    public static String pid(String cpfCnpj, Integer id) {
        return String.format("%s%08d%s",
                cpfCnpj.replaceAll("\\D", "").substring(0, 8),
                id,
                DateTimeFormatter.ofPattern("MMddHHmmss").format(LocalDateTime.now())
        );
    }

    // último instante usado pelo localizador: valores crescentes e sem repetição na mesma JVM
    private static final AtomicLong ULTIMO_LOCALIZADOR = new AtomicLong();

    /**
     * Localizador da operação: o instante em milissegundos em base36 maiúscula (ex.: MHF3K9QZ), fácil de falar ao
     * telefone e de digitar. 8 caracteres até ~2059. Dois pedidos no mesmo milissegundo (ex.: o job de parcelas)
     * levam o milissegundo seguinte, então não repete.
     */
    public static String localizador() {
        long agora = System.currentTimeMillis();
        long instante = ULTIMO_LOCALIZADOR.updateAndGet(ultimo -> Math.max(agora, ultimo + 1));
        return Long.toString(instante, 36).toUpperCase(Locale.ROOT);
    }

    // token imprevisível para URL pública: 16 bytes aleatórios em base64 de URL (22 caracteres)
    public static String token() {
        byte[] bytes = new byte[16];
        ALEATORIO.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
