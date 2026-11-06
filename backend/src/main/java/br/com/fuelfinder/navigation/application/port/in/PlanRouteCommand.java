package br.com.fuelfinder.navigation.application.port.in;

import br.com.fuelfinder.navigation.domain.valueobject.Coordinate;

import java.util.Objects;
import java.util.UUID;

/**
 * Pedido de rota da posicao atual do usuario ate um posto.
 *
 * A origem so existe durante a requisicao: nao e
 * gravada nem registrada em log.
 */
public record PlanRouteCommand(UUID stationId, Coordinate origin) {

    public PlanRouteCommand {
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");
        Objects.requireNonNull(origin, "Origem nao pode ser nula.");
    }

    @Override
    public String toString() {
        return "PlanRouteCommand[REDACTED]";
    }
}
