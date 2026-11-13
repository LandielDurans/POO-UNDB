package br.com.fuelfinder.ranking.domain.enums;

/**
 * As tres formas de comparar postos (2.31).
 */
public enum RankingCriterion {
    /** Mais barato. */
    CHEAPEST,
    /** Mais proximo. */
    NEAREST,
    /** Melhor custo-beneficio: preco > distancia > avaliacao. */
    BEST_VALUE
}
