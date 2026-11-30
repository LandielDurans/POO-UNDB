package br.com.fuelfinder.ranking.application.port.in;

import br.com.fuelfinder.ranking.domain.enums.RankingCriterion;

import java.util.Objects;

/**
 * Ranking ao redor de uma posicao. A posicao so serve a
 * esta consulta: nao e guardada nem registrada (2.14).
 *
 * @param fuel combustivel a comparar, ou nulo para todos (2.32)
 */
public record RankingQuery(
        double latitude,
        double longitude,
        double radiusMeters,
        int limit,
        RankingCriterion criterion,
        String fuel
) {

    public RankingQuery {
        Objects.requireNonNull(criterion, "Criterio nao pode ser nulo.");
    }

    @Override
    public String toString() {
        return "RankingQuery[criterion=" + criterion + ", fuel=" + fuel + ", position=REDACTED]";
    }
}
