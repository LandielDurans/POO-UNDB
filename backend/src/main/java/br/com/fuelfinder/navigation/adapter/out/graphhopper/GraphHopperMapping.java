package br.com.fuelfinder.navigation.adapter.out.graphhopper;

import br.com.fuelfinder.navigation.adapter.out.graphhopper.dto.GhErrorResponse;
import br.com.fuelfinder.navigation.adapter.out.graphhopper.dto.GhRouteResponse;
import br.com.fuelfinder.navigation.application.exception.RouteFailure;
import br.com.fuelfinder.navigation.application.exception.RoutingEngineException;
import br.com.fuelfinder.navigation.domain.enums.Maneuver;
import br.com.fuelfinder.navigation.domain.model.Route;
import br.com.fuelfinder.navigation.domain.model.RouteInstruction;
import br.com.fuelfinder.navigation.domain.valueobject.Coordinate;

import java.time.Duration;
import java.util.List;

/**
 * Traducao entre o formato do GraphHopper e o dominio.
 */
final class GraphHopperMapping {

    private GraphHopperMapping() {
    }

    /**
     * Converte a resposta 200. Resposta incompleta ou
     * incoerente conta como motor indisponivel.
     */
    static Route toRoute(GhRouteResponse response) {
        try {
            GhRouteResponse.Path path = response.paths().getFirst();

            List<Coordinate> geometry = path.points().coordinates().stream()
                    .map(point -> new Coordinate(point.get(1), point.get(0)))
                    .toList();

            List<RouteInstruction> instructions = path.instructions().stream()
                    .map(GraphHopperMapping::toInstruction)
                    .toList();

            GhRouteResponse.Info info = response.info();

            return new Route(
                    path.distance(),
                    Duration.ofMillis(path.time()),
                    geometry,
                    instructions,
                    info == null ? List.of() : info.copyrights(),
                    info == null ? null : info.roadDataTimestamp()
            );
        } catch (RuntimeException invalid) {
            // So o tipo: a mensagem de validacao nao traz
            // valores, mas nao vale arriscar.
            throw new RoutingEngineException(
                    RouteFailure.ENGINE_UNAVAILABLE,
                    "resposta invalida (" + invalid.getClass().getSimpleName() + ")"
            );
        }
    }

    /**
     * Classifica um 400. Erros de ponto valem pelo indice:
     * 0 e a origem, 1 o posto; a origem tem precedencia.
     */
    static RoutingEngineException classify(GhErrorResponse error) {
        List<GhErrorResponse.Hint> hints =
                error == null || error.hints() == null ? List.of() : error.hints();

        boolean originBad = false;
        boolean destinationBad = false;
        boolean noRoute = false;
        String unexpected = null;

        for (GhErrorResponse.Hint hint : hints) {
            String type = simpleName(hint.details());

            switch (type) {
                case "PointOutOfBoundsException", "PointNotFoundException" -> {
                    if (Integer.valueOf(1).equals(hint.pointIndex())) {
                        destinationBad = true;
                    } else {
                        originBad = true;
                    }
                }
                case "ConnectionNotFoundException", "MaximumNodesExceededException" ->
                        noRoute = true;
                default -> unexpected = type;
            }
        }

        if (originBad) {
            return new RoutingEngineException(RouteFailure.ORIGIN_NOT_ROUTABLE, "HTTP 400");
        }

        if (destinationBad) {
            return new RoutingEngineException(RouteFailure.DESTINATION_NOT_ROUTABLE, "HTTP 400");
        }

        if (noRoute) {
            return new RoutingEngineException(RouteFailure.NO_ROUTE, "HTTP 400");
        }

        // Erro inesperado (ex.: perfil inexistente): e
        // configuracao nossa, nao culpa do usuario.
        return new RoutingEngineException(
                RouteFailure.ENGINE_UNAVAILABLE,
                "HTTP 400 " + (unexpected == null ? "sem detalhes" : unexpected)
        );
    }

    static Maneuver maneuver(Integer sign) {
        if (sign == null) {
            return Maneuver.UNKNOWN;
        }

        return switch (sign) {
            case 0 -> Maneuver.CONTINUE;
            case -1 -> Maneuver.TURN_SLIGHT_LEFT;
            case -2 -> Maneuver.TURN_LEFT;
            case -3 -> Maneuver.TURN_SHARP_LEFT;
            case 1 -> Maneuver.TURN_SLIGHT_RIGHT;
            case 2 -> Maneuver.TURN_RIGHT;
            case 3 -> Maneuver.TURN_SHARP_RIGHT;
            case 4 -> Maneuver.ARRIVE;
            case 5 -> Maneuver.VIA_REACHED;
            case 6 -> Maneuver.ENTER_ROUNDABOUT;
            case -6 -> Maneuver.LEAVE_ROUNDABOUT;
            case 7 -> Maneuver.KEEP_RIGHT;
            case -7 -> Maneuver.KEEP_LEFT;
            case 8 -> Maneuver.U_TURN_RIGHT;
            case -8 -> Maneuver.U_TURN_LEFT;
            case -98 -> Maneuver.U_TURN;
            case 9 -> Maneuver.FERRY;
            default -> Maneuver.UNKNOWN;
        };
    }

    private static RouteInstruction toInstruction(GhRouteResponse.Instruction instruction) {
        // Rota que termina dentro da rotatoria, antes de qualquer
        // saida, vem com exit_number 0: nao ha saida a informar.
        Integer exit = instruction.exitNumber();

        return new RouteInstruction(
                instruction.text(),
                instruction.streetName(),
                maneuver(instruction.sign()),
                instruction.distance(),
                Duration.ofMillis(instruction.time()),
                instruction.interval().get(0),
                instruction.interval().get(1),
                exit != null && exit > 0 ? exit : null
        );
    }

    // "details" traz o nome completo da classe.
    private static String simpleName(String details) {
        if (details == null || details.isBlank()) {
            return "";
        }

        return details.substring(details.lastIndexOf('.') + 1);
    }
}
