package br.com.fuelfinder.fuel.adapter.in.web.dto;

import br.com.fuelfinder.fuel.application.model.FuelView;
import br.com.fuelfinder.fuel.domain.enums.FuelType;
import br.com.fuelfinder.fuel.domain.model.StationFuel;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

@Schema(description = "A fuel on a station's price menu")
public record FuelResponse(

        FuelType fuel,

        @Schema(description = "BRL per liter, up to 3 decimals", example = "5.899")
        BigDecimal price,

        Instant priceUpdatedAt,

        @Schema(description = "No price update for 15 days or more; the price may be outdated")
        boolean stale,

        boolean available,

        @Schema(description = "Present only while unavailable")
        Unavailability unavailability

) {

    public record Unavailability(String reason, String note, Instant since) {
    }

    public static FuelResponse of(FuelView view) {
        StationFuel fuel = view.fuel();

        return new FuelResponse(
                fuel.getFuel(),
                fuel.getPrice().value(),
                fuel.getPriceUpdatedAt(),
                view.stale(),
                fuel.isAvailable(),
                fuel.getUnavailability()
                        .map(value -> new Unavailability(
                                value.reason().reason().name(),
                                value.reason().note(),
                                value.since()
                        ))
                        .orElse(null)
        );
    }
}
