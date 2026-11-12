package br.com.fuelfinder.ranking.adapter.out.rating;

import br.com.fuelfinder.ranking.application.port.out.StationRatings;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Enquanto o modulo de avaliacoes (Etapa 37) nao existe,
 * nenhum posto tem media: o custo-beneficio usa a nota
 * neutra. A Etapa 37 troca este adapter pelo real.
 */
public final class NoStationRatings implements StationRatings {

    @Override
    public Map<UUID, BigDecimal> averagesOf(Collection<UUID> stationIds) {
        return Map.of();
    }
}
