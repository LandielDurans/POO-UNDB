package br.com.fuelfinder.navigation.adapter.in.web;

import br.com.fuelfinder.navigation.adapter.in.web.dto.RouteRequest;
import br.com.fuelfinder.navigation.adapter.in.web.dto.RouteResponse;
import br.com.fuelfinder.navigation.application.port.in.PlanRouteUseCase;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/**
 * Rota ate um posto. Exige login (especificacao 2.13).
 *
 * O usuario autenticado nao e lido aqui de proposito:
 * nenhuma posicao fica associada a alguem.
 */
@RestController
@RequestMapping(value = "/api/v1/navigation", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Navigation", description = "Car routes to stations with self-hosted GraphHopper")
@SecurityRequirement(name = "bearerAuth")
public class NavigationController {

    private final PlanRouteUseCase planRoute;

    public NavigationController(PlanRouteUseCase planRoute) {
        this.planRoute = Objects.requireNonNull(planRoute);
    }

    @PostMapping(value = "/routes", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "planRoute",
            summary = "Car route from the user's position to a station",
            description = """
                    Requires login. Stateless: to recalculate, call again \
                    with the current position. The position is used only \
                    for this request and is never stored or logged.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Route calculated"),
            @ApiResponse(responseCode = "400", description = "Invalid request"),
            @ApiResponse(responseCode = "401", description = "Not authenticated"),
            @ApiResponse(responseCode = "404", description = "Unknown or inactive station (STATION_NOT_FOUND)"),
            @ApiResponse(
                    responseCode = "422",
                    description = "No route: ORIGIN_NOT_ROUTABLE, DESTINATION_NOT_ROUTABLE "
                            + "or ROUTE_NOT_FOUND; includes externalLinks"
            ),
            @ApiResponse(
                    responseCode = "503",
                    description = "Routing unavailable (ROUTING_UNAVAILABLE), with Retry-After "
                            + "and externalLinks"
            ),
            @ApiResponse(
                    responseCode = "504",
                    description = "Routing timed out (ROUTING_TIMEOUT); includes externalLinks"
            )
    })
    public ResponseEntity<RouteResponse> planRoute(@Valid @RequestBody RouteRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(RouteResponse.of(planRoute.plan(request.toCommand())));
    }
}
