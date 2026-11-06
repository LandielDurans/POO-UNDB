package br.com.fuelfinder.fuel.application.plausibility;

import br.com.fuelfinder.fuel.application.model.FuelStation;
import br.com.fuelfinder.fuel.domain.enums.FuelType;
import br.com.fuelfinder.fuel.domain.valueobject.PricePerLiter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Faixa plausivel de um preco (2.23): desvio de ate
 * maxDeviation (35%) para cima ou para baixo em relacao
 * a primeira referencia disponivel, na ordem dada.
 */
public final class PlausibilityPolicy {

    private final List<PriceReference> references;
    private final BigDecimal maxDeviation;

    public PlausibilityPolicy(List<PriceReference> references, BigDecimal maxDeviation) {
        this.references = List.copyOf(Objects.requireNonNull(references));
        this.maxDeviation = Objects.requireNonNull(maxDeviation);

        if (maxDeviation.signum() <= 0) {
            throw new IllegalArgumentException("Desvio maximo deve ser positivo.");
        }
    }

    public PlausibilityCheck check(FuelStation station, FuelType fuel, PricePerLiter price) {
        Objects.requireNonNull(price, "Preco nao pode ser nulo.");

        for (PriceReference candidate : references) {
            Optional<ReferencePrice> reference = candidate.find(station, fuel);

            if (reference.isPresent()) {
                return compare(price.value(), reference.get());
            }
        }

        return PlausibilityCheck.withoutReference();
    }

    public BigDecimal maxDeviation() {
        return maxDeviation;
    }

    // Comparacao exata, sem arredondar o desvio: 35% passa,
    // 35,01% nao.
    private PlausibilityCheck compare(BigDecimal price, ReferencePrice reference) {
        BigDecimal difference = price.subtract(reference.value());
        boolean outOfRange = difference.abs()
                .compareTo(reference.value().multiply(maxDeviation)) > 0;

        BigDecimal deviation = difference.divide(reference.value(), 6, RoundingMode.HALF_UP);

        return new PlausibilityCheck(reference, deviation, outOfRange);
    }
}
