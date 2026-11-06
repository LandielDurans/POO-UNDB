package br.com.fuelfinder.navigation.application.model;

import br.com.fuelfinder.navigation.domain.model.Route;

import java.time.Instant;
import java.util.Objects;

public record RouteToStation(
        StationDestination destination,
        Route route,
        ExternalNavigationLinks externalLinks,
        Instant calculatedAt
) {

    public RouteToStation {
        Objects.requireNonNull(destination, "Destino nao pode ser nulo.");
        Objects.requireNonNull(route, "Rota nao pode ser nula.");
        Objects.requireNonNull(externalLinks, "Links externos nao podem ser nulos.");
        Objects.requireNonNull(calculatedAt, "Data do calculo nao pode ser nula.");
    }
}
