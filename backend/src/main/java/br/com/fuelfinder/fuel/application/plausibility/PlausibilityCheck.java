package br.com.fuelfinder.fuel.application.plausibility;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * Resultado da checagem de um preco. Sem referencia, o
 * preco e publicado sem conferencia.
 *
 * @param deviation desvio relativo com sinal (0.35 = 35%
 *                  acima da referencia), nulo sem referencia
 */
public record PlausibilityCheck(ReferencePrice reference, BigDecimal deviation, boolean outOfRange) {

    public PlausibilityCheck {
        if ((reference == null) != (deviation == null)) {
            throw new IllegalArgumentException("Referencia e desvio andam juntos.");
        }

        if (reference == null && outOfRange) {
            throw new IllegalArgumentException("Sem referencia nao ha preco fora da faixa.");
        }
    }

    public static PlausibilityCheck withoutReference() {
        return new PlausibilityCheck(null, null, false);
    }

    public Optional<ReferencePrice> getReference() {
        return Optional.ofNullable(reference);
    }

    /**
     * Desvio em pontos percentuais, positivo acima da
     * referencia.
     */
    public Optional<BigDecimal> deviationPercent() {
        return Optional.ofNullable(deviation)
                .map(value -> value.multiply(BigDecimal.valueOf(100))
                        .setScale(2, RoundingMode.HALF_UP));
    }
}
