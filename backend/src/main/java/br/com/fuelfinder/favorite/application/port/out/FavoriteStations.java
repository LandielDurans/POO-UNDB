package br.com.fuelfinder.favorite.application.port.out;

import br.com.fuelfinder.favorite.application.model.FavoriteStation;
import br.com.fuelfinder.favorite.domain.model.Favorite;

import java.util.Optional;
import java.util.UUID;

/**
 * Postos, do modulo de postos.
 */
public interface FavoriteStations {

    boolean isActive(UUID stationId);

    /**
     * Vazio se o posto nao estiver mais ativo.
     */
    Optional<FavoriteStation> describe(Favorite favorite);
}
