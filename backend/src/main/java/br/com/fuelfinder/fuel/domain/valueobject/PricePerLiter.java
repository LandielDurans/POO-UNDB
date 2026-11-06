package br.com.fuelfinder.fuel.domain.valueobject;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Preco em reais por litro, com ate 3 casas (as bombas
 * mostram valores como 5,899).
 */
public record PricePerLiter(BigDecimal value) {

    public static final int SCALE = 3;

    private static final BigDecimal MAX = new BigDecimal("99.999");

    public PricePerLiter {
        Objects.requireNonNull(value, "Preco nao pode ser nulo.");

        if (value.signum() <= 0) {
            throw new IllegalArgumentException("Preco deve ser maior que zero.");
        }

        if (value.compareTo(MAX) > 0) {
            throw new IllegalArgumentException("Preco deve ser no maximo R$ 99,999.");
        }

        if (value.stripTrailingZeros().scale() > SCALE) {
            throw new IllegalArgumentException("Preco deve ter no maximo 3 casas decimais.");
        }

        value = value.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    public static PricePerLiter of(BigDecimal value) {
        return new PricePerLiter(value);
    }

    public static PricePerLiter of(String value) {
        return new PricePerLiter(new BigDecimal(value));
    }

    @Override
    public String toString() {
        return value.toPlainString();
    }
}
