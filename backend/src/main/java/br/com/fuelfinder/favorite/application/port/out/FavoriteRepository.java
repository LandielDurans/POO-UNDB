package br.com.fuelfinder.favorite.application.port.out;

import br.com.fuelfinder.favorite.domain.model.Favorite;

import java.util.List;
import java.util.UUID;

public interface FavoriteRepository {

    /**
     * Sem efeito se o posto ja estiver nos favoritos.
     */
    void add(Favorite favorite);

    void remove(UUID userId, UUID stationId);

    /**
     * Do mais recente ao mais antigo.
     */
    List<Favorite> findByUser(UUID userId);
}
