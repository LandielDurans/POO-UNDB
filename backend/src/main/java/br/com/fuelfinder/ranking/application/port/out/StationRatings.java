package br.com.fuelfinder.ranking.application.port.out;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Avaliacao media de cada posto (de 1 a 5). Postos sem
 * avaliacao nao aparecem no mapa.
 */
public interface StationRatings {

    Map<UUID, BigDecimal> averagesOf(Collection<UUID> stationIds);
}
