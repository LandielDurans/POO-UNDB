package br.com.fuelfinder.fuel.adapter.in.web;

import br.com.fuelfinder.fuel.adapter.in.web.dto.FuelEstimateResponse;
import br.com.fuelfinder.fuel.adapter.in.web.dto.FuelResponse;
import br.com.fuelfinder.fuel.adapter.in.web.dto.PriceHistoryResponse;
import br.com.fuelfinder.fuel.adapter.in.web.dto.StationFuelsResponse;
import br.com.fuelfinder.fuel.application.port.in.QueryStationFuelsUseCase;
import br.com.fuelfinder.fuel.domain.enums.FuelType;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Precos publicos de um posto ativo: visitantes tambem
 * consultam (2.13).
 */
@RestController
@RequestMapping(value = "/api/v1/stations/{id}/fuels", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Fuels", description = "Station fuel prices, history and liters estimate")
@ApiResponse(responseCode = "404", description = "Unknown or inactive station (STATION_NOT_FOUND)")
public class StationFuelController {

    private final QueryStationFuelsUseCase fuels;

    public StationFuelController(QueryStationFuelsUseCase fuels) {
        this.fuels = Objects.requireNonNull(fuels);
    }

    @GetMapping
    @Operation(operationId = "getStationFuels", summary = "Price menu: current price and availability per fuel")
    public StationFuelsResponse menu(@PathVariable UUID id) {
        return new StationFuelsResponse(
                id,
                fuels.menu(id).stream().map(FuelResponse::of).toList()
        );
    }

    @GetMapping("/{fuel}/history")
    @Operation(operationId = "getFuelPriceHistory", summary = "Published prices in the last days, oldest first")
    @ApiResponse(responseCode = "400", description = "days outside 1 to 365")
    public PriceHistoryResponse history(
            @PathVariable UUID id,
            @PathVariable FuelType fuel,
            @Parameter(description = "1 to 365") @RequestParam(defaultValue = "30") int days
    ) {
        return new PriceHistoryResponse(
                id,
                fuel,
                days,
                fuels.history(id, fuel, days).stream()
                        .map(change -> new PriceHistoryResponse.Point(
                                change.newPrice().value(),
                                change.previousPrice() == null ? null : change.previousPrice().value(),
                                change.changedAt()
                        ))
                        .toList()
        );
    }

    @GetMapping("/{fuel}/estimate")
    @Operation(
            operationId = "estimateLiters",
            summary = "Approximate liters for an amount in BRL, at the displayed price"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "400", description = "Amount outside R$ 1 to R$ 10,000"),
            @ApiResponse(responseCode = "404", description = "No price for this fuel (FUEL_NOT_OFFERED)"),
            @ApiResponse(responseCode = "409", description = "Fuel unavailable (FUEL_UNAVAILABLE)")
    })
    public FuelEstimateResponse estimate(
            @PathVariable UUID id,
            @PathVariable FuelType fuel,
            @Parameter(description = "BRL, up to 2 decimals", example = "100.00")
            @RequestParam BigDecimal amount
    ) {
        return FuelEstimateResponse.of(id, fuels.estimate(id, fuel, amount));
    }
}
