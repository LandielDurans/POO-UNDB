package br.com.fuelfinder.fuel.adapter.in.web.dto;

import br.com.fuelfinder.fuel.application.model.PriceUpdate;
import br.com.fuelfinder.fuel.application.plausibility.PlausibilityCheck;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

public record PriceUpdateResponse(

        FuelResponse fuel,

        @Schema(description = "Reference used by the plausibility check; null when none was available")
        Plausibility plausibility

) {

    public record Plausibility(
            BigDecimal reference,
            @Schema(allowableValues = {"STATION_HISTORY", "CITY_AVERAGE"})
            String referenceSource,
            BigDecimal deviationPercent,
            boolean outlierConfirmed
    ) {
    }

    public static PriceUpdateResponse of(PriceUpdate update) {
        PlausibilityCheck check = update.check();

        return new PriceUpdateResponse(
                FuelResponse.of(update.fuel()),
                check.getReference()
                        .map(reference -> new Plausibility(
                                reference.value(),
                                reference.source().name(),
                                check.deviationPercent().orElseThrow(),
                                check.outOfRange()
                        ))
                        .orElse(null)
        );
    }
}
