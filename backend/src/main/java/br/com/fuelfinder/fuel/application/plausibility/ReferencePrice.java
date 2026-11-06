package br.com.fuelfinder.fuel.application.plausibility;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public record ReferencePrice(BigDecimal value, ReferenceSource source) {

    public ReferencePrice {
        Objects.requireNonNull(value, "Referencia nao pode ser nula.");
        Objects.requireNonNull(source, "Fonte nao pode ser nula.");

        if (value.signum() <= 0) {
            throw new IllegalArgumentException("Referencia deve ser maior que zero.");
        }

        value = value.setScale(3, RoundingMode.HALF_UP);
    }
}
