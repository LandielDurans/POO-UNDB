package br.com.fuelfinder.ranking.application.model;

import br.com.fuelfinder.ranking.domain.enums.RankingCriterion;

import java.util.List;
import java.util.Objects;

/**
 * @param fuel combustivel comparado, ou nulo para todos
 */
public record StationRanking(RankingCriterion criterion, String fuel, List<RankingItem> items) {

    public StationRanking {
        Objects.requireNonNull(criterion, "Criterio nao pode ser nulo.");
        items = List.copyOf(items);
    }
}
