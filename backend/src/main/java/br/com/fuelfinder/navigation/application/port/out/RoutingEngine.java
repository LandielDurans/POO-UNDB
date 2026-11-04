package br.com.fuelfinder.navigation.application.port.out;

import br.com.fuelfinder.navigation.domain.model.Route;
import br.com.fuelfinder.navigation.domain.valueobject.Coordinate;

/**
 * Motor de rotas por ruas (GraphHopper auto-hospedado).
 */
public interface RoutingEngine {

    /**
     * @throws br.com.fuelfinder.navigation.application.exception.RoutingEngineException
     *         em qualquer falha; a excecao nunca carrega coordenadas
     */
    Route route(Coordinate origin, Coordinate destination);
}
