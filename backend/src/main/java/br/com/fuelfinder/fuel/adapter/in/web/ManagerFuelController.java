package br.com.fuelfinder.fuel.adapter.in.web;

import br.com.fuelfinder.fuel.adapter.in.web.dto.FuelAuditEventResponse;
import br.com.fuelfinder.fuel.adapter.in.web.dto.FuelResponse;
import br.com.fuelfinder.fuel.adapter.in.web.dto.PriceUpdateResponse;
import br.com.fuelfinder.fuel.adapter.in.web.dto.PublishPriceRequest;
import br.com.fuelfinder.fuel.adapter.in.web.dto.StationFuelsResponse;
import br.com.fuelfinder.fuel.adapter.in.web.dto.UnavailabilityRequest;
import br.com.fuelfinder.fuel.application.port.in.ManageStationFuelsUseCase;
import br.com.fuelfinder.fuel.application.port.in.PublishPriceCommand;
import br.com.fuelfinder.fuel.application.port.in.QueryStationFuelsUseCase;
import br.com.fuelfinder.fuel.application.port.out.FuelStations;
import br.com.fuelfinder.fuel.domain.enums.FuelType;
import br.com.fuelfinder.fuel.domain.valueobject.Justification;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Combustiveis do posto do gerente autenticado (2.45).
 * O posto vem do vinculo ativo, nunca da URL. O papel
 * STATION_MANAGER e exigido em /api/v1/manager/**.
 */
@RestController
@RequestMapping(value = "/api/v1/manager/station/fuels", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Station (manager)", description = "The authenticated manager's own station")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "401", description = "Not authenticated"),
        @ApiResponse(
                responseCode = "403",
                description = "Not a station manager (ACCESS_DENIED or NOT_A_STATION_MANAGER)"
        )
})
public class ManagerFuelController {

    private final ManageStationFuelsUseCase manage;
    private final QueryStationFuelsUseCase query;
    private final FuelStations stations;

    public ManagerFuelController(
            ManageStationFuelsUseCase manage,
            QueryStationFuelsUseCase query,
            FuelStations stations
    ) {
        this.manage = Objects.requireNonNull(manage);
        this.query = Objects.requireNonNull(query);
        this.stations = Objects.requireNonNull(stations);
    }

    @GetMapping
    @Operation(operationId = "getManagedStationFuels", summary = "My station's price menu")
    public StationFuelsResponse menu(@AuthenticationPrincipal Jwt jwt) {
        UUID stationId = stations.managedBy(actor(jwt));

        return new StationFuelsResponse(
                stationId,
                query.menu(stationId).stream().map(FuelResponse::of).toList()
        );
    }

    @PutMapping(value = "/{fuel}/price", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "publishFuelPrice",
            summary = "Publish a price, effective immediately",
            description = """
                    Checked against the station's 7-day average or,
                    without it, the city's. Off by more than 35%:
                    422 PRICE_OUT_OF_RANGE, nothing published; send
                    again with confirmOutlier=true to publish.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Price published"),
            @ApiResponse(responseCode = "400", description = "Invalid price or justification"),
            @ApiResponse(
                    responseCode = "409",
                    description = "Concurrent change (PRICE_MODIFIED)"
            ),
            @ApiResponse(
                    responseCode = "422",
                    description = "Outside the plausible range (PRICE_OUT_OF_RANGE)"
            )
    })
    public PriceUpdateResponse publishPrice(
            @PathVariable FuelType fuel,
            @Valid @RequestBody PublishPriceRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID actor = actor(jwt);

        return PriceUpdateResponse.of(manage.publishPrice(new PublishPriceCommand(
                stations.managedBy(actor),
                fuel,
                request.price(),
                request.confirmed(),
                request.justification(),
                request.justificationNote(),
                actor
        )));
    }

    @PostMapping(value = "/{fuel}/unavailability", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(operationId = "markFuelUnavailable", summary = "Mark a fuel as unavailable; the price is kept")
    @ApiResponses({
            @ApiResponse(responseCode = "404", description = "No price for this fuel (FUEL_NOT_OFFERED)"),
            @ApiResponse(responseCode = "409", description = "Already unavailable (INVALID_FUEL_STATE)")
    })
    public FuelResponse markUnavailable(
            @PathVariable FuelType fuel,
            @Valid @RequestBody UnavailabilityRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID actor = actor(jwt);

        return FuelResponse.of(manage.markUnavailable(
                stations.managedBy(actor),
                fuel,
                Justification.of(request.reason(), request.note()),
                actor
        ));
    }

    @DeleteMapping("/{fuel}/unavailability")
    @Operation(operationId = "reactivateFuel", summary = "Make a fuel available again")
    @ApiResponses({
            @ApiResponse(responseCode = "404", description = "No price for this fuel (FUEL_NOT_OFFERED)"),
            @ApiResponse(responseCode = "409", description = "Already available (INVALID_FUEL_STATE)")
    })
    public FuelResponse reactivate(
            @PathVariable FuelType fuel,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID actor = actor(jwt);

        return FuelResponse.of(manage.reactivate(stations.managedBy(actor), fuel, actor));
    }

    @GetMapping("/audit")
    @Operation(
            operationId = "getManagedStationFuelAudit",
            summary = "Fuel audit of my station, newest first: outlier prices and availability (2.55)"
    )
    @ApiResponse(responseCode = "400", description = "Invalid paging (size 1 to 100)")
    public List<FuelAuditEventResponse> audit(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return query.audit(stations.managedBy(actor(jwt)), page, size).stream()
                .map(FuelAuditEventResponse::of)
                .toList();
    }

    private static UUID actor(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
