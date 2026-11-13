package br.com.fuelfinder.favorite.application.service;

import br.com.fuelfinder.favorite.application.exception.FavoriteStationNotFoundException;
import br.com.fuelfinder.favorite.application.model.FavoriteStation;
import br.com.fuelfinder.favorite.application.port.in.ManageFavoritesUseCase;
import br.com.fuelfinder.favorite.application.port.out.FavoriteRepository;
import br.com.fuelfinder.favorite.application.port.out.FavoriteStations;
import br.com.fuelfinder.favorite.domain.model.Favorite;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class FavoriteService implements ManageFavoritesUseCase {

    private final FavoriteRepository repository;
    private final FavoriteStations stations;
    private final Clock clock;

    public FavoriteService(FavoriteRepository repository, FavoriteStations stations, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.stations = Objects.requireNonNull(stations);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public void add(UUID userId, UUID stationId) {
        Objects.requireNonNull(userId, "Usuario nao pode ser nulo.");
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");

        if (!stations.isActive(stationId)) {
            throw new FavoriteStationNotFoundException();
        }

        repository.add(new Favorite(userId, stationId, clock.instant()));
    }

    @Override
    public void remove(UUID userId, UUID stationId) {
        Objects.requireNonNull(userId, "Usuario nao pode ser nulo.");
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");

        repository.remove(userId, stationId);
    }

    @Override
    public List<FavoriteStation> list(UUID userId) {
        Objects.requireNonNull(userId, "Usuario nao pode ser nulo.");

        return repository.findByUser(userId).stream()
                .map(stations::describe)
                .flatMap(Optional::stream)
                .toList();
    }
}
