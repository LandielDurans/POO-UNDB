package br.com.fuelfinder.ranking.domain.strategy;

import br.com.fuelfinder.ranking.domain.enums.RankingCriterion;
import br.com.fuelfinder.ranking.domain.model.RankingContext;
import br.com.fuelfinder.ranking.domain.model.RankingEntry;

import java.util.Comparator;

/**
 * Mais barato primeiro; empate, o mais proximo.
 */
public final class CheapestStrategy implements RankingStrategy {

    @Override
    public RankingCriterion criterion() {
        return RankingCriterion.CHEAPEST;
    }

    @Override
    public Comparator<RankingEntry> order(RankingContext context) {
        return Comparator
                .comparing(RankingEntry::priceIndex, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparingDouble(RankingEntry::distanceMeters);
    }
}
