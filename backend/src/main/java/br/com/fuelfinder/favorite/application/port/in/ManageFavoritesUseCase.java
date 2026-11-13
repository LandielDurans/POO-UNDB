package br.com.fuelfinder.favorite.application.port.in;

import br.com.fuelfinder.favorite.application.model.FavoriteStation;

import java.util.List;
import java.util.UUID;

/**
 * Favoritos do usuario autenticado (2.40). Adicionar e
 * remover sao idempotentes.
 */
public interface ManageFavoritesUseCase {

    /**
     * @throws br.com.fuelfinder.favorite.application.exception.FavoriteStationNotFoundException
     */
    void add(UUID userId, UUID stationId);

    void remove(UUID userId, UUID stationId);

    /**
     * Do mais recente ao mais antigo; postos inativados
     * saem da lista.
     */
    List<FavoriteStation> list(UUID userId);
}
