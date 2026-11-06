package br.com.fuelfinder.station.application.port.in;

import br.com.fuelfinder.station.application.model.NearbyStation;
import br.com.fuelfinder.station.application.model.StationPage;
import br.com.fuelfinder.station.application.model.StationView;
import br.com.fuelfinder.station.domain.valueobject.GeoPoint;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.util.List;
import java.util.Optional;

public interface QueryStationsUseCase {

    int MAX_PAGE_SIZE = 50;
    int MAX_NEARBY_RESULTS = 50;
    double MAX_RADIUS_METERS = 50_000;

    /**
     * Busca por nome, endereco ou cidade, sem
     * diferenciar maiusculas nem acentos. Texto vazio
     * lista todos, em ordem alfabetica.
     */
    StationPage search(String text, int page, int size, boolean includeInactive);

    /**
     * Postos ativos ate radiusMeters da origem, do mais
     * proximo ao mais distante. A origem nao e guardada.
     */
    List<NearbyStation> nearby(GeoPoint origin, double radiusMeters, int limit);

    Optional<StationView> findById(StationId id, boolean includeInactive);

    /**
     * Postos ativos da cidade, sem diferenciar acentos
     * nem maiusculas no nome da cidade.
     */
    List<StationId> activeInCity(String city, String state);
}
