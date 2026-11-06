package br.com.fuelfinder.fuel.adapter.in.web.dto;

import br.com.fuelfinder.fuel.application.model.FuelEstimate;
import br.com.fuelfinder.fuel.domain.enums.FuelType;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

public record FuelEstimateResponse(

        UUID stationId,
        FuelType fuel,

        @Schema(example = "100.00")
        BigDecimal amount,

        @Schema(description = "Price used, BRL per liter", example = "5.800")
        BigDecimal price,

        @Schema(description = "Approximate liters, rounded down", example = "17.24")
        BigDecimal liters,

        @Schema(description = "The price may be outdated (15 days or more without update)")
        boolean stalePrice,

        @Schema(description = "Present when stalePrice is true")
        String warning

) {

    public static FuelEstimateResponse of(UUID stationId, FuelEstimate estimate) {
        boolean stale = estimate.fuel().stale();

        return new FuelEstimateResponse(
                stationId,
                estimate.fuel().fuel().getFuel(),
                estimate.amount(),
                estimate.fuel().fuel().getPrice().value(),
                estimate.liters(),
                stale,
                stale ? "Calculo feito com um preco possivelmente desatualizado." : null
        );
    }
}
