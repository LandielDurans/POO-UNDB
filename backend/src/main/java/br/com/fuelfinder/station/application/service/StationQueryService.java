package br.com.fuelfinder.station.application.service;

import br.com.fuelfinder.station.application.model.NearbyStation;
import br.com.fuelfinder.station.application.model.StationPage;
import br.com.fuelfinder.station.application.model.StationView;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;
import br.com.fuelfinder.station.application.port.out.StationRepository;
import br.com.fuelfinder.station.domain.model.Station;
import br.com.fuelfinder.station.domain.valueobject.GeoPoint;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.time.Clock;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class StationQueryService implements QueryStationsUseCase {

    private static final int MAX_SEARCH_TEXT = 100;

    private final StationRepository repository;
    private final Clock clock;
    private final ZoneId stationZone;

    /**
     * @param stationZone fuso usado para decidir se o
     *                    horario do posto esta aberto
     */
    public StationQueryService(
            StationRepository repository,
            Clock clock,
            ZoneId stationZone
    ) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
        this.stationZone = Objects.requireNonNull(stationZone);
    }

    @Override
    public StationPage search(
            String text,
            int page,
            int size,
            boolean includeInactive
    ) {
        if (page < 0) {
            throw new IllegalArgumentException("Pagina nao pode ser negativa.");
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "Tamanho da pagina deve estar entre 1 e " + MAX_PAGE_SIZE + "."
            );
        }

        String normalized = normalize(text);
        LocalTime now = localNow();

        List<StationView> items = repository
                .search(normalized, includeInactive, page * size, size)
                .stream()
                .map(station -> view(station, now))
                .toList();

        return new StationPage(
                items,
                page,
                size,
                repository.count(normalized, includeInactive)
        );
    }

    @Override
    public List<NearbyStation> nearby(GeoPoint origin, double radiusMeters, int limit) {
        Objects.requireNonNull(origin, "Origem nao pode ser nula.");

        if (!(radiusMeters > 0) || radiusMeters > MAX_RADIUS_METERS) {
            throw new IllegalArgumentException(
                    "Raio deve ser maior que 0 e no maximo "
                            + (int) (MAX_RADIUS_METERS / 1000) + " km."
            );
        }

        if (limit < 1 || limit > MAX_NEARBY_RESULTS) {
            throw new IllegalArgumentException(
                    "Limite deve estar entre 1 e " + MAX_NEARBY_RESULTS + "."
            );
        }

        LocalTime now = localNow();

        return repository.findNearby(origin, radiusMeters, limit).stream()
                .map(found -> new NearbyStation(
                        view(found.station(), now),
                        found.distanceMeters()
                ))
                .toList();
    }

    @Override
    public Optional<StationView> findById(StationId id, boolean includeInactive) {
        Objects.requireNonNull(id, "Id do posto nao pode ser nulo.");

        return repository.findById(id)
                .filter(station -> includeInactive || station.isActive())
                .map(station -> view(station, localNow()));
    }

    @Override
    public List<StationId> activeInCity(String city, String state) {
        Objects.requireNonNull(city, "Cidade nao pode ser nula.");
        Objects.requireNonNull(state, "UF nao pode ser nula.");

        return repository.findActiveIdsInCity(city.trim(), state.trim().toUpperCase());
    }

    private LocalTime localNow() {
        return LocalTime.ofInstant(clock.instant(), stationZone);
    }

    private static StationView view(Station station, LocalTime now) {
        return new StationView(station, station.operatingStatusAt(now));
    }

    private static String normalize(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }

        String trimmed = text.trim();

        if (trimmed.length() > MAX_SEARCH_TEXT) {
            throw new IllegalArgumentException(
                    "Busca deve ter no maximo " + MAX_SEARCH_TEXT + " caracteres."
            );
        }

        return trimmed;
    }
}
