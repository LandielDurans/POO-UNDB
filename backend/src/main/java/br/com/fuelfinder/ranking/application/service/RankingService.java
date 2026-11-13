package br.com.fuelfinder.ranking.application.service;

import br.com.fuelfinder.ranking.application.model.NearbyCandidate;
import br.com.fuelfinder.ranking.application.model.PriceTag;
import br.com.fuelfinder.ranking.application.model.RankingItem;
import br.com.fuelfinder.ranking.application.model.StationRanking;
import br.com.fuelfinder.ranking.application.model.StationSummary;
import br.com.fuelfinder.ranking.application.port.in.RankStationsUseCase;
import br.com.fuelfinder.ranking.application.port.in.RankingQuery;
import br.com.fuelfinder.ranking.application.port.out.RankingPrices;
import br.com.fuelfinder.ranking.application.port.out.RankingStations;
import br.com.fuelfinder.ranking.application.port.out.StationRatings;
import br.com.fuelfinder.ranking.domain.model.RankedStation;
import br.com.fuelfinder.ranking.domain.model.RankingCandidate;
import br.com.fuelfinder.ranking.domain.service.StationRanker;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class RankingService implements RankStationsUseCase {

    private final RankingStations stations;
    private final RankingPrices prices;
    private final StationRatings ratings;
    private final StationRanker ranker;

    public RankingService(
            RankingStations stations,
            RankingPrices prices,
            StationRatings ratings,
            StationRanker ranker
    ) {
        this.stations = Objects.requireNonNull(stations);
        this.prices = Objects.requireNonNull(prices);
        this.ratings = Objects.requireNonNull(ratings);
        this.ranker = Objects.requireNonNull(ranker);
    }

    @Override
    public StationRanking rank(RankingQuery query) {
        Objects.requireNonNull(query, "Consulta nao pode ser nula.");

        List<NearbyCandidate> nearby = stations.nearby(
                query.latitude(),
                query.longitude(),
                query.radiusMeters(),
                query.limit()
        );

        Map<UUID, NearbyCandidate> byId = nearby.stream()
                .collect(Collectors.toMap(candidate -> candidate.station().id(), Function.identity()));

        Map<UUID, List<PriceTag>> tags = prices.pricesOf(byId.keySet());
        Map<UUID, BigDecimal> averages = ratings.averagesOf(byId.keySet());

        List<RankingCandidate> candidates = nearby.stream()
                .map(candidate -> {
                    UUID id = candidate.station().id();

                    return new RankingCandidate(
                            id,
                            candidate.distanceMeters(),
                            availablePrices(tags.getOrDefault(id, List.of())),
                            averages.get(id),
                            candidate.station().temporarilyClosed()
                    );
                })
                .toList();

        List<RankingItem> items = ranker.rank(query.criterion(), candidates, query.fuel()).stream()
                .map(ranked -> item(ranked, byId, tags, averages, query.fuel()))
                .toList();

        return new StationRanking(query.criterion(), query.fuel(), items);
    }

    // Indisponivel nao entra como disponivel (2.18).
    private static Map<String, BigDecimal> availablePrices(List<PriceTag> tags) {
        Map<String, BigDecimal> available = new HashMap<>();

        tags.stream()
                .filter(PriceTag::available)
                .forEach(tag -> available.put(tag.fuel(), tag.price()));

        return available;
    }

    private static RankingItem item(
            RankedStation ranked,
            Map<UUID, NearbyCandidate> byId,
            Map<UUID, List<PriceTag>> tags,
            Map<UUID, BigDecimal> averages,
            String fuel
    ) {
        UUID id = ranked.entry().candidate().stationId();
        NearbyCandidate nearby = byId.get(id);
        StationSummary station = nearby.station();

        BigDecimal price = fuel == null ? null : ranked.entry().candidate().availablePrices().get(fuel);
        Double relative = fuel == null && ranked.entry().hasPrice()
                ? BigDecimal.valueOf(ranked.entry().priceIndex()).setScale(3, RoundingMode.HALF_UP).doubleValue()
                : null;

        return new RankingItem(
                ranked.position(),
                station,
                nearby.distanceMeters(),
                ranked.entry().priceInfo(),
                price,
                relative,
                tags.getOrDefault(id, List.of()),
                averages.get(id),
                ranked.score()
        );
    }
}
