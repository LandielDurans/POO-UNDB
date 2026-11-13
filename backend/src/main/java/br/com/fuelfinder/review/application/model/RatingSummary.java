package br.com.fuelfinder.review.application.model;

import java.math.BigDecimal;

/**
 * Medias das avaliacoes ativas de um posto (2.36). Sem
 * avaliacoes, as medias sao nulas e count e 0.
 */
public record RatingSummary(
        long count,
        BigDecimal overall,
        BigDecimal service,
        BigDecimal cleanliness,
        BigDecimal fuelQuality,
        BigDecimal price
) {

    public static RatingSummary empty() {
        return new RatingSummary(0, null, null, null, null, null);
    }
}
