package br.com.fuelfinder.ranking.domain.strategy;

import br.com.fuelfinder.ranking.domain.enums.RankingCriterion;
import br.com.fuelfinder.ranking.domain.model.RankingContext;
import br.com.fuelfinder.ranking.domain.model.RankingEntry;

import java.util.Comparator;
import java.util.OptionalDouble;

/**
 * Uma forma de ordenar postos (2.31, 2.64). O
 * StationRanker cuida do que vale para todas: postos
 * fechados temporariamente vao para o fim e, quando a
 * estrategia pede, postos sem preco tambem (2.32).
 */
public interface RankingStrategy {

    RankingCriterion criterion();

    /**
     * Ordem dentro do mesmo grupo; o primeiro e o melhor.
     */
    Comparator<RankingEntry> order(RankingContext context);

    /**
     * Nota de 0 a 100, se a estrategia calcular uma.
     */
    default OptionalDouble score(RankingEntry entry, RankingContext context) {
        return OptionalDouble.empty();
    }

    /**
     * Postos sem preco perdem prioridade (2.32). So o
     * "mais proximo" ignora o preco.
     */
    default boolean demotesMissingPrices() {
        return true;
    }
}
