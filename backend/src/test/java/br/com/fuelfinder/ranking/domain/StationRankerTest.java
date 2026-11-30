package br.com.fuelfinder.ranking.domain;

import br.com.fuelfinder.ranking.domain.enums.PriceInfo;
import br.com.fuelfinder.ranking.domain.enums.RankingCriterion;
import br.com.fuelfinder.ranking.domain.model.RankedStation;
import br.com.fuelfinder.ranking.domain.model.RankingCandidate;
import br.com.fuelfinder.ranking.domain.service.StationRanker;
import br.com.fuelfinder.ranking.domain.strategy.BestValueStrategy;
import br.com.fuelfinder.ranking.domain.strategy.CheapestStrategy;
import br.com.fuelfinder.ranking.domain.strategy.NearestStrategy;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class StationRankerTest {

    private static final String GASOLINE = "REGULAR_GASOLINE";
    private static final String ETHANOL = "ETHANOL";

    private final StationRanker ranker = new StationRanker(List.of(
            new CheapestStrategy(), new NearestStrategy(), new BestValueStrategy()
    ));

    // A: perto e caro; B: longe e barato; C: sem preco; D: o mais
    // barato e o mais perto, mas fechado temporariamente.
    private final RankingCandidate a = candidate(1000, Map.of(GASOLINE, "6.00"), null, false);
    private final RankingCandidate b = candidate(3000, Map.of(GASOLINE, "5.50"), null, false);
    private final RankingCandidate c = candidate(500, Map.of(), null, false);
    private final RankingCandidate d = candidate(200, Map.of(GASOLINE, "5.00"), null, true);

    @Test
    void shouldRankCheapestFirstWithMissingPricesAndClosedStationsLast() {
        assertEquals(List.of(b, a, c, d), order(RankingCriterion.CHEAPEST, GASOLINE));
    }

    @Test
    void shouldRankNearestWithoutDemotingMissingPrices() {
        // Fechado vai para o fim mesmo sendo o mais perto.
        assertEquals(List.of(c, a, b, d), order(RankingCriterion.NEAREST, GASOLINE));
    }

    @Test
    void shouldWeighPriceAboveDistanceForBestValue() {
        List<RankedStation> ranked = ranker.rank(RankingCriterion.BEST_VALUE, List.of(a, b, c, d), GASOLINE);

        assertEquals(List.of(b, a, c, d), candidates(ranked));

        // B: preco 1, distancia 0, avaliacao neutra -> 100 x (0,5 + 0 + 0,1) = 60.
        // A: preco 0, distancia 1 -> 100 x (0 + 0,3 + 0,1) = 40.
        assertEquals(60.0, ranked.get(0).score());
        assertEquals(40.0, ranked.get(1).score());
        assertNull(ranked.get(2).score());
        assertEquals(PriceInfo.MISSING, ranked.get(2).entry().priceInfo());
    }

    @Test
    void shouldUseAverageRatingAsTheLastCriterion() {
        RankingCandidate liked = candidate(1000, Map.of(GASOLINE, "6.00"), "5.0", false);
        RankingCandidate disliked = candidate(1000, Map.of(GASOLINE, "6.00"), "1.0", false);
        RankingCandidate unrated = candidate(1000, Map.of(GASOLINE, "6.00"), null, false);

        List<RankedStation> ranked = ranker.rank(
                RankingCriterion.BEST_VALUE, List.of(disliked, unrated, liked), GASOLINE
        );

        assertEquals(List.of(liked, unrated, disliked), candidates(ranked));
        assertEquals(List.of(100.0, 90.0, 80.0), ranked.stream().map(RankedStation::score).toList());
    }

    @Test
    void shouldCompareAllFuelsAgainstTheAreaAverageWithoutAFilter() {
        // Media da regiao: gasolina 5,70 e etanol 4,00.
        RankingCandidate complete = candidate(1000, Map.of(GASOLINE, "6.00", ETHANOL, "4.00"), null, false);
        RankingCandidate gasolineOnly = candidate(1000, Map.of(GASOLINE, "5.40"), null, false);

        List<RankedStation> ranked = ranker.rank(
                RankingCriterion.CHEAPEST, List.of(complete, gasolineOnly), null
        );

        assertEquals(List.of(gasolineOnly, complete), candidates(ranked));
        assertEquals(5.40 / 5.70, ranked.get(0).entry().priceIndex(), 1e-9);
        assertEquals((6.00 / 5.70 + 1) / 2, ranked.get(1).entry().priceIndex(), 1e-9);
        assertEquals(PriceInfo.PARTIAL, ranked.get(0).entry().priceInfo());
        assertEquals(0.5, ranked.get(0).entry().coverage());
        assertEquals(PriceInfo.COMPLETE, ranked.get(1).entry().priceInfo());
    }

    @Test
    void shouldReduceTheScoreOfIncompletePriceInformation() {
        RankingCandidate complete = candidate(1000, Map.of(GASOLINE, "6.00", ETHANOL, "4.00"), null, false);
        RankingCandidate gasolineOnly = candidate(1000, Map.of(GASOLINE, "5.40"), null, false);

        List<RankedStation> ranked = ranker.rank(
                RankingCriterion.BEST_VALUE, List.of(complete, gasolineOnly), null
        );

        // Mais barato, mas so com metade dos combustiveis:
        // 100 x (0,5 + 0,3 + 0,1) x (0,7 + 0,3 x 0,5) = 76,5.
        assertEquals(76.5, ranked.get(0).score());
        assertEquals(40.0, ranked.get(1).score());
    }

    @Test
    void shouldNumberPositionsAndRequireEveryStrategy() {
        List<RankedStation> ranked = ranker.rank(RankingCriterion.NEAREST, List.of(a, b), GASOLINE);

        assertEquals(List.of(1, 2), ranked.stream().map(RankedStation::position).toList());
        assertTrue(ranker.rank(RankingCriterion.CHEAPEST, List.of(), null).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new StationRanker(List.of(new CheapestStrategy())));
    }

    private List<RankingCandidate> order(RankingCriterion criterion, String fuel) {
        return candidates(ranker.rank(criterion, List.of(a, b, c, d), fuel));
    }

    private static List<RankingCandidate> candidates(List<RankedStation> ranked) {
        return ranked.stream().map(station -> station.entry().candidate()).toList();
    }

    private static RankingCandidate candidate(
            double distance,
            Map<String, String> prices,
            String rating,
            boolean closed
    ) {
        Map<String, BigDecimal> parsed = new HashMap<>();
        prices.forEach((fuel, price) -> parsed.put(fuel, new BigDecimal(price)));

        return new RankingCandidate(
                UUID.randomUUID(),
                distance,
                parsed,
                rating == null ? null : new BigDecimal(rating),
                closed
        );
    }
}
