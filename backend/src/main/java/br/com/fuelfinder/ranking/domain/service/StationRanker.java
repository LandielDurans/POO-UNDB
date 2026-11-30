package br.com.fuelfinder.ranking.domain.service;

import br.com.fuelfinder.ranking.domain.enums.RankingCriterion;
import br.com.fuelfinder.ranking.domain.model.RankedStation;
import br.com.fuelfinder.ranking.domain.model.RankingCandidate;
import br.com.fuelfinder.ranking.domain.model.RankingContext;
import br.com.fuelfinder.ranking.domain.model.RankingEntry;
import br.com.fuelfinder.ranking.domain.strategy.RankingStrategy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Ordena candidatos com a estrategia pedida. Regras
 * comuns, antes da estrategia:
 *
 * 1. postos com informacao de preco, se a estrategia
 *    rebaixar quem nao tem (2.32);
 * 2. postos sem preco;
 * 3. postos fechados temporariamente (2.42), que nao
 *    devem ser recomendados.
 */
public final class StationRanker {

    private final Map<RankingCriterion, RankingStrategy> strategies;

    public StationRanker(List<RankingStrategy> strategies) {
        Objects.requireNonNull(strategies, "Estrategias nao podem ser nulas.");

        this.strategies = new EnumMap<>(RankingCriterion.class);
        strategies.forEach(strategy -> this.strategies.put(strategy.criterion(), strategy));

        if (this.strategies.size() != RankingCriterion.values().length) {
            throw new IllegalArgumentException("Cada criterio precisa de uma estrategia.");
        }
    }

    /**
     * @param fuel combustivel escolhido, ou nulo para todos
     */
    public List<RankedStation> rank(
            RankingCriterion criterion,
            List<RankingCandidate> candidates,
            String fuel
    ) {
        Objects.requireNonNull(criterion, "Criterio nao pode ser nulo.");

        RankingStrategy strategy = strategies.get(criterion);
        RankingContext context = RankingContext.of(candidates, fuel);

        Comparator<RankingEntry> order = Comparator
                .comparingInt((RankingEntry entry) -> group(entry, strategy))
                .thenComparing(strategy.order(context))
                .thenComparing(entry -> entry.candidate().stationId());

        List<RankingEntry> sorted = context.entries().stream().sorted(order).toList();
        List<RankedStation> ranked = new ArrayList<>(sorted.size());

        for (int i = 0; i < sorted.size(); i++) {
            RankingEntry entry = sorted.get(i);
            OptionalDouble score = strategy.score(entry, context);

            ranked.add(new RankedStation(
                    i + 1,
                    entry,
                    score.isPresent() ? Math.round(score.getAsDouble() * 10) / 10.0 : null
            ));
        }

        return ranked;
    }

    private static int group(RankingEntry entry, RankingStrategy strategy) {
        if (entry.candidate().temporarilyClosed()) {
            return 2;
        }

        return !entry.hasPrice() && strategy.demotesMissingPrices() ? 1 : 0;
    }
}
