package br.com.fuelfinder.navigation.application.service;

import br.com.fuelfinder.navigation.application.exception.DestinationNotFoundException;
import br.com.fuelfinder.navigation.application.exception.RouteCalculationFailedException;
import br.com.fuelfinder.navigation.application.exception.RoutingEngineException;
import br.com.fuelfinder.navigation.application.model.ExternalNavigationLinks;
import br.com.fuelfinder.navigation.application.model.RouteToStation;
import br.com.fuelfinder.navigation.application.model.StationDestination;
import br.com.fuelfinder.navigation.application.port.in.PlanRouteCommand;
import br.com.fuelfinder.navigation.application.port.in.PlanRouteUseCase;
import br.com.fuelfinder.navigation.application.port.out.RoutingEngine;
import br.com.fuelfinder.navigation.application.port.out.StationDestinations;
import br.com.fuelfinder.navigation.domain.model.Route;

import java.time.Clock;
import java.util.Objects;

public final class RoutePlanningService implements PlanRouteUseCase {

    private final StationDestinations destinations;
    private final RoutingEngine routingEngine;
    private final Clock clock;

    public RoutePlanningService(
            StationDestinations destinations,
            RoutingEngine routingEngine,
            Clock clock
    ) {
        this.destinations = Objects.requireNonNull(destinations);
        this.routingEngine = Objects.requireNonNull(routingEngine);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public RouteToStation plan(PlanRouteCommand command) {
        Objects.requireNonNull(command, "Comando nao pode ser nulo.");

        // O posto e conferido antes: um id invalido nunca
        // leva a posicao do usuario ao motor de rotas.
        StationDestination destination = destinations
                .findActive(command.stationId())
                .orElseThrow(DestinationNotFoundException::new);

        ExternalNavigationLinks links =
                ExternalNavigationLinks.forDestination(destination.location());

        try {
            Route route = routingEngine.route(command.origin(), destination.location());

            return new RouteToStation(destination, route, links, clock.instant());
        } catch (RoutingEngineException failure) {
            throw new RouteCalculationFailedException(failure.failure(), links);
        }
    }
}
