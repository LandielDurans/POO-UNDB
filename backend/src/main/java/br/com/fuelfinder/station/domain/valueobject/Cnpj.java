package br.com.fuelfinder.station.domain.valueobject;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * CNPJ de uma unidade, numerico ou alfanumerico.
 *
 * Desde julho de 2026 a Receita emite CNPJs com os 12
 * primeiros caracteres alfanumericos; os 2 digitos
 * verificadores continuam numericos. O calculo usa o
 * valor ASCII - 48 de cada caractere, o que mantem os
 * CNPJs numericos antigos validos.
 *
 * Armazenado sem pontuacao, em maiusculas.
 */
public record Cnpj(String value) {

    private static final Pattern FORMAT =
            Pattern.compile("[0-9A-Z]{12}[0-9]{2}");

    private static final int[] FIRST_WEIGHTS =
            {5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};

    private static final int[] SECOND_WEIGHTS =
            {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};

    public Cnpj {
        Objects.requireNonNull(value, "CNPJ nao pode ser nulo.");

        value = value.replaceAll("[.\\-/\\s]", "").toUpperCase(Locale.ROOT);

        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "CNPJ deve ter 14 caracteres: 12 alfanumericos e 2 digitos."
            );
        }

        if (value.chars().distinct().count() == 1) {
            throw new IllegalArgumentException("CNPJ invalido.");
        }

        String base = value.substring(0, 12);
        char first = checkDigit(base, FIRST_WEIGHTS);
        char second = checkDigit(base + first, SECOND_WEIGHTS);

        if (value.charAt(12) != first || value.charAt(13) != second) {
            throw new IllegalArgumentException(
                    "CNPJ invalido: digitos verificadores nao conferem."
            );
        }
    }

    public static Cnpj of(String value) {
        return new Cnpj(value);
    }

    /** Ex.: 12.ABC.345/01DE-35 */
    public String formatted() {
        return value.substring(0, 2) + "." + value.substring(2, 5) + "."
                + value.substring(5, 8) + "/" + value.substring(8, 12) + "-"
                + value.substring(12);
    }

    private static char checkDigit(String chars, int[] weights) {
        int sum = 0;

        for (int i = 0; i < weights.length; i++) {
            sum += (chars.charAt(i) - '0') * weights[i];
        }

        int remainder = sum % 11;

        return remainder < 2 ? '0' : (char) ('0' + (11 - remainder));
    }
}
