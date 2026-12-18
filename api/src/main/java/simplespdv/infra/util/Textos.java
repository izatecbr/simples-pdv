package simplespdv.infra.util;


import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;


public class Textos {
    public static String normaliza(String texto) {
        return texto ==null ? null : normaliza(texto, texto.length());
    }
    public static String normaliza(String texto, int comprimento) {
        return texto ==null ? null : ajusta(java.text.Normalizer.normalize(texto, java.text.Normalizer.Form.NFD).replaceAll("[^\\p{ASCII}]", ""),comprimento);
    }

    public static String nomeHumano(String nome) {
        return Optional.ofNullable(nome).map(n -> String.join(" ", Arrays.stream(n.toLowerCase().split(" ")).map(p -> StringUtils.capitalize(p)).collect(Collectors.toList()))).orElse(null);
    }

    public static String preenche(String texto, int comprimento) {
        String format = "%-".concat(String.format("%d.%<ds", comprimento));
        return texto == null ? null : texto.length() == 0 ? "" : String.format(format, texto);
    }

    public static String ajusta(Object texto, int comprimento) {
        return texto == null ? null : preenche(texto.toString(), comprimento).trim().length() == 0 ? "" : preenche(texto.toString(), comprimento).trim();
    }

    public static String localiza(Object... campos) {
        return localiza(null, campos);
    }

    public static String localiza(Integer comprimento, Object... campos) {
        String[] strings = Arrays.stream(campos).map(c -> Objects.toString(c, "")).toArray(String[]::new);
        String palavra = normaliza(String.join(" ", strings));
        return ajusta(palavra, Integer.valueOf(Objects.toString(comprimento, palavra.length() + ""))).toUpperCase();
    }

    public static String maiusculo(String palavra) {
        return maiusculo(palavra, false);
    }

    public static String maiusculo(String palavra, boolean padraoNulo) {
        return Objects.nonNull(palavra) ? palavra.toUpperCase() : padraoNulo ? null : "";
    }

    public static String minusculo(String palavra) {
        return minusculo(palavra, false);
    }

    public static String minusculo(String palavra, boolean padraoNulo) {
        return Objects.nonNull(palavra) ? palavra.toLowerCase() : padraoNulo ? null : "";
    }

    public static String casoVazio(String texto, String outroTexto) {
        return texto == null || texto.isBlank() ? outroTexto : texto;
    }

    public static String digitos(String texto) {
        return texto==null ? null: texto.replaceAll("\\D", "");
    }

    public static String inibe(String texto) {
        if (texto == null || texto.isBlank())
            return "**";
        else {
            texto = digitos(texto);
            //sintaxe return
            return String.join("**", texto.substring(0, 3), texto.substring(texto.length() - 3, texto.length()));
        }
    }
    public static String une(Object ... campos) {
        return uniao("",campos);
    }
    public static String uniao(String simbolo, Object ... campos){
        String[] strings = Arrays.stream(campos).map(c -> Objects.toString(c, "")).toArray(String[]::new);
        return String.join(simbolo, strings);
    }

    public static String cep(String cep) {
        return  (cep != null ? cep.replaceAll("\\D", "") : null);
    }

    public static String cpfCnpj(String cpfCnpj) {
        return cpfCnpj(cpfCnpj,false);
    }

    public static String cpfCnpj(String cpfCnpj, boolean padraoNulo) {
        return Objects.nonNull(cpfCnpj) ? cpfCnpj.replaceAll("\\D", "") : padraoNulo ? null : "";
    }

    public static String uf(String uf) {
        return  (uf != null ? uf.toUpperCase() : null);
    }

}

