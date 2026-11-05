package br.com.fuelfinder.navigation.adapter.in.web.dto;

import br.com.fuelfinder.navigation.application.port.in.PlanRouteCommand;
import br.com.fuelfinder.navigation.domain.valueobject.Coordinate;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Pedido de rota. A posicao vai no corpo, e nao na URL,
 * para nao aparecer em logs de proxy nem no historico.
 */
@Schema(description = "Route request from the user's current position to a station")
public record RouteRequest(

        @NotNull
        @Schema(description = "Active station to navigate to")
        UUID stationId,

        @NotNull @Valid
        @Schema(description = "User's current position; used only for this request, never stored")
        Origin origin

) {
    public PlanRouteCommand toCommand() {
        return new PlanRouteCommand(
                stationId,
                new Coordinate(origin.latitude(), origin.longitude())
        );
    }

    @Override
    public String toString() {
        return "RouteRequest[REDACTED]";
    }

    public record Origin(

            @NotNull @DecimalMin("-90") @DecimalMax("90")
            @Schema(example = "-2.5307")
            Double latitude,

            @NotNull @DecimalMin("-180") @DecimalMax("180")
            @Schema(example = "-44.3068")
            Double longitude

    ) {
        @Override
        public String toString() {
            return "Origin[REDACTED]";
        }
    }
}
