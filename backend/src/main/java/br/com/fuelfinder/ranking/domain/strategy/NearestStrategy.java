package br.com.fuelfinder.ranking.domain.strategy;

import br.com.fuelfinder.ranking.domain.enums.RankingCriterion;
import br.com.fuelfinder.ranking.domain.model.RankingContext;
import br.com.fuelfinder.ranking.domain.model.RankingEntry;

import java.util.Comparator;

/**
 * Mais proximo primeiro; empate, o mais barato. A
 * distancia e o criterio: falta de preco nao rebaixa.
 */
public final class NearestStrategy implements RankingStrategy {

    @Override
    public RankingCriterion criterion() {
        return RankingCriterion.NEAREST;
    }

    @Override
    public Comparator<RankingEntry> order(RankingContext context) {
        return Comparator
                .comparingDouble(RankingEntry::distanceMeters)
                .thenComparing(RankingEntry::priceIndex, Comparator.nullsLast(Comparator.naturalOrder()));
    }

    @Override
    public boolean demotesMissingPrices() {
        return false;
    }
}
