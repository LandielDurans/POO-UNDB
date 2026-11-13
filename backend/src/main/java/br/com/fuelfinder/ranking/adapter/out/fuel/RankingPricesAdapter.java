package br.com.fuelfinder.ranking.adapter.out.fuel;

import br.com.fuelfinder.fuel.application.model.FuelView;
import br.com.fuelfinder.fuel.application.port.in.QueryStationFuelsUseCase;
import br.com.fuelfinder.ranking.application.model.PriceTag;
import br.com.fuelfinder.ranking.application.port.out.RankingPrices;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Ponte para o modulo de combustiveis: uma consulta
 * para todos os postos candidatos.
 */
public final class RankingPricesAdapter implements RankingPrices {

    private final QueryStationFuelsUseCase fuels;

    public RankingPricesAdapter(QueryStationFuelsUseCase fuels) {
        this.fuels = Objects.requireNonNull(fuels);
    }

    @Override
    public Map<UUID, List<PriceTag>> pricesOf(Collection<UUID> stationIds) {
        return fuels.currentFuels(stationIds).entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> entry.getValue().stream().map(RankingPricesAdapter::tag).toList()
                ));
    }

    private static PriceTag tag(FuelView view) {
        return new PriceTag(
                view.fuel().getFuel().name(),
                view.fuel().getPrice().value(),
                view.stale(),
                view.fuel().isAvailable()
        );
    }
}
