package br.com.fuelfinder.fuel.application.port.out;

import br.com.fuelfinder.fuel.domain.enums.FuelType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Medias usadas como referencia de plausibilidade.
 */
public interface PriceStatistics {

    /**
     * Media dos precos do posto que valeram desde since:
     * os publicados no periodo e o que estava em vigor no
     * inicio dele. Vazio se o posto nunca publicou preco.
     */
    Optional<BigDecimal> stationAverage(UUID stationId, FuelType fuel, Instant since);

    /**
     * Media dos precos atuais dos postos dados, contando
     * so os atualizados desde since.
     */
    Optional<BigDecimal> currentAverage(Collection<UUID> stationIds, FuelType fuel, Instant since);
}
