package simplespdv.infra.util;

import simplespdv.infra.business.CampoObrigatorioException;
import simplespdv.infra.business.RegistroIncompativelException;

import java.lang.reflect.Array;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

public class Validacoes {
    public static boolean requerido(Object valor){
        if (valor == null)
            return false;
        if (valor instanceof CharSequence texto)
            return !texto.toString().isBlank();
        if (valor instanceof Collection<?> colecao)
            return !colecao.isEmpty();
        if (valor instanceof Map<?, ?> mapa)
            return !mapa.isEmpty();
        if (valor instanceof Optional<?> opcional)
            return opcional.isPresent();
        if (valor.getClass().isArray())
            return Array.getLength(valor) > 0;
        return true;
    }

    public static void requerido(Object valor, String campo){
        if (!requerido(valor))
            throw new CampoObrigatorioException(campo);
    }

    // CPF com 11 dígitos ou CNPJ com 14 posições (numérico ou alfanumérico, IN RFB 2.229/2024);
    // aceita máscara (pontos, barra, hífen)
    public static boolean cpfCnpj(String valor){
        if (valor == null)
            return false;
        String codigo = valor.replaceAll("[^A-Za-z0-9]", "").toUpperCase();
        if (codigo.matches("\\d{11}"))
            return digitosVerificadores(codigo, 9, 11);
        if (codigo.matches("[A-Z0-9]{12}\\d{2}"))
            return digitosVerificadores(codigo, 12, 9);
        return false;
    }

    public static void cpfCnpj(String valor, String campo){
        if (!cpfCnpj(valor))
            throw new RegistroIncompativelException(String.format("O campo %s não é um CPF/CNPJ válido", campo));
    }

    // módulo 11: pesos crescem da direita p/ esquerda de 2 até pesoMaximo e reiniciam em 2;
    // cada caractere vale (ASCII - 48), o que mantém os dígitos 0-9 e dá 17-42 para A-Z
    private static boolean digitosVerificadores(String codigo, int base, int pesoMaximo){
        if (codigo.chars().distinct().count() == 1)
            return false;
        for (int tamanho = base; tamanho < codigo.length(); tamanho++) {
            int soma = 0;
            int peso = 2;
            for (int i = tamanho - 1; i >= 0; i--) {
                soma += (codigo.charAt(i) - '0') * peso;
                peso = peso == pesoMaximo ? 2 : peso + 1;
            }
            int resto = soma % 11;
            int digito = resto < 2 ? 0 : 11 - resto;
            if (codigo.charAt(tamanho) - '0' != digito)
                return false;
        }
        return true;
    }
}
