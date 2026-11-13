package br.com.fuelfinder.ranking.domain.model;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Um posto que pode entrar no ranking.
 *
 * @param availablePrices preco por combustivel, so dos disponiveis:
 *                        indisponivel nao conta como disponivel (2.18)
 * @param averageRating   media de 1 a 5, nula sem avaliacoes
 * @param temporarilyClosed fechado temporariamente (2.42): vai para o fim
 */
public record RankingCandidate(
        UUID stationId,
        double distanceMeters,
        Map<String, BigDecimal> availablePrices,
        BigDecimal averageRating,
        boolean temporarilyClosed
) {

    public RankingCandidate {
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");
        availablePrices = Map.copyOf(Objects.requireNonNull(availablePrices));

        if (!(distanceMeters >= 0)) {
            throw new IllegalArgumentException("Distancia invalida.");
        }

        if (averageRating != null
                && (averageRating.compareTo(BigDecimal.ONE) < 0
                || averageRating.compareTo(BigDecimal.valueOf(5)) > 0)) {
            throw new IllegalArgumentException("Avaliacao media deve estar entre 1 e 5.");
        }
    }
}
