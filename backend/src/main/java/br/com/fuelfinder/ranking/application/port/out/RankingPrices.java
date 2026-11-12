package br.com.fuelfinder.ranking.application.port.out;

import br.com.fuelfinder.ranking.application.model.PriceTag;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Precos atuais, do modulo de combustiveis.
 */
public interface RankingPrices {

    Map<UUID, List<PriceTag>> pricesOf(Collection<UUID> stationIds);
}
