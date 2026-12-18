package simplespdv.infra.util;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Locale;

public final class Periodos {

    private static final Locale LOCALE_PT_BR = new Locale("pt", "BR");

    private Periodos() {
        throw new UnsupportedOperationException("Classe utilitária");
    }

    public static int anoMes() {
        return anoMes(LocalDate.now());
    }
    /**
     * Retorna o período no formato AAMM.
     * Exemplo: 2026-01-15 -> 2601
     */
    public static int anoMes(LocalDate data) {
        return Integer.parseInt(String.format("%02d%02d",
                data.getYear() % 100,
                data.getMonthValue()));
    }
    public static String mesAno() {
        return mesAno(LocalDate.now());
    }
    /**
     * Retorna o período no formato MMM.AA.
     * Exemplo: 2026-07-15 -> JUL.26
     */
    public static String mesAno(LocalDate data) {
        String mes = data.getMonth()
                .getDisplayName(TextStyle.SHORT, LOCALE_PT_BR)
                .replace(".", "")
                .toUpperCase();

        return String.format("%s.%02d", mes, data.getYear() % 100);
    }
}
