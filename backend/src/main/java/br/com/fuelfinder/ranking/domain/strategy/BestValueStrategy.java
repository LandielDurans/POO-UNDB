package br.com.fuelfinder.ranking.domain.strategy;

import br.com.fuelfinder.ranking.domain.enums.RankingCriterion;
import br.com.fuelfinder.ranking.domain.model.RankingContext;
import br.com.fuelfinder.ranking.domain.model.RankingEntry;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.OptionalDouble;

/**
 * Custo-beneficio (2.31): so preco, distancia e
 * avaliacao media, com pesos fixos que seguem a
 * prioridade preco > distancia > avaliacao.
 *
 * <pre>
 * nota = 100 x (0,5 x preco + 0,3 x distancia + 0,2 x avaliacao)
 *            x (0,7 + 0,3 x cobertura)
 * </pre>
 *
 * Preco e distancia vao de 0 (pior entre os candidatos)
 * a 1 (melhor). A avaliacao vai de 0 (nota 1) a 1 (nota
 * 5); sem avaliacoes, vale 0,5 (neutra). A cobertura
 * reduz a nota de quem nao informa todos os combustiveis
 * comparados (2.33). Preco desatualizado nao pesa.
 */
public final class BestValueStrategy implements RankingStrategy {

    static final double PRICE_WEIGHT = 0.5;
    static final double DISTANCE_WEIGHT = 0.3;
    static final double RATING_WEIGHT = 0.2;
    static final double NEUTRAL_RATING = 0.5;
    static final double COVERAGE_FLOOR = 0.7;

    @Override
    public RankingCriterion criterion() {
        return RankingCriterion.BEST_VALUE;
    }

    @Override
    public Comparator<RankingEntry> order(RankingContext context) {
        return Comparator
                .comparingDouble((RankingEntry entry) -> score(entry, context).orElse(-1))
                .reversed()
                .thenComparing(RankingEntry::priceIndex, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparingDouble(RankingEntry::distanceMeters);
    }

    @Override
    public OptionalDouble score(RankingEntry entry, RankingContext context) {
        if (!entry.hasPrice()) {
            return OptionalDouble.empty();
        }

        double price = closeness(entry.priceIndex(), context.minPrice(), context.maxPrice());
        double distance = closeness(entry.distanceMeters(), context.minDistance(), context.maxDistance());
        double rating = rating(entry.candidate().averageRating());

        double weighted = PRICE_WEIGHT * price + DISTANCE_WEIGHT * distance + RATING_WEIGHT * rating;
        double completeness = COVERAGE_FLOOR + (1 - COVERAGE_FLOOR) * entry.coverage();

        return OptionalDouble.of(100 * weighted * completeness);
    }

    // 1 para o menor valor entre os candidatos, 0 para o maior.
    private static double closeness(double value, OptionalDouble min, OptionalDouble max) {
        double low = min.orElse(value);
        double high = max.orElse(value);

        if (high == low) {
            return 1;
        }

        // Fechados ficam fora dos limites e podem cair fora da faixa.
        return Math.clamp((high - value) / (high - low), 0.0, 1.0);
    }

    private static double rating(BigDecimal average) {
        return average == null ? NEUTRAL_RATING : (average.doubleValue() - 1) / 4;
    }
}
