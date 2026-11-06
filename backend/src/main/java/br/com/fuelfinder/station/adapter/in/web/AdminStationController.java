package br.com.fuelfinder.station.adapter.in.web;

import br.com.fuelfinder.station.adapter.in.web.dto.InactivationRequest;
import br.com.fuelfinder.station.adapter.in.web.dto.StationPageResponse;
import br.com.fuelfinder.station.adapter.in.web.dto.StationRequest;
import br.com.fuelfinder.station.adapter.in.web.dto.StationResponse;
import br.com.fuelfinder.station.adapter.in.web.dto.TemporaryClosureRequest;
import br.com.fuelfinder.station.application.exception.StationNotFoundException;
import br.com.fuelfinder.station.application.port.in.ManageStationsUseCase;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

import java.net.URI;
import java.util.Objects;
import java.util.UUID;

/**
 * Administracao de postos. O acesso (papel ADMIN) e
 * exigido para todo /api/v1/admin/** na configuracao
 * de seguranca.
 */
@RestController
@RequestMapping(value = "/api/v1/admin/stations", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Stations (admin)", description = "Station registry management, ADMIN only")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "401", description = "Not authenticated"),
        @ApiResponse(responseCode = "403", description = "Not an ADMIN")
})
public class AdminStationController {

    private final ManageStationsUseCase manage;
    private final QueryStationsUseCase query;

    public AdminStationController(
            ManageStationsUseCase manage,
            QueryStationsUseCase query
    ) {
        this.manage = Objects.requireNonNull(manage);
        this.query = Objects.requireNonNull(query);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(operationId = "registerStation", summary = "Register a station")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Station registered"),
            @ApiResponse(responseCode = "400", description = "Invalid data or CNPJ"),
            @ApiResponse(
                    responseCode = "409",
                    description = "CNPJ already used by an active station (CNPJ_ALREADY_REGISTERED)"
            )
    })
    public ResponseEntity<StationResponse> register(
            @Valid @RequestBody StationRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        StationId id = manage.register(request.toCommand(), actor(jwt));

        return ResponseEntity
                .created(URI.create("/api/v1/admin/stations/" + id))
                .body(load(id));
    }

    @GetMapping
    @Operation(
            operationId = "adminSearchStations",
            summary = "Search stations, including inactive ones by default"
    )
    public StationPageResponse search(
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "true") boolean includeInactive
    ) {
        return StationPageResponse.of(
                this.query.search(query, page, size, includeInactive)
        );
    }

    @GetMapping("/{id}")
    @Operation(operationId = "adminGetStation", summary = "Get a station, active or not")
    @ApiResponse(responseCode = "404", description = "Unknown station")
    public StationResponse get(@PathVariable UUID id) {
        return load(StationId.from(id));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(operationId = "updateStation", summary = "Replace a station's structural data")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Station updated"),
            @ApiResponse(responseCode = "404", description = "Unknown station"),
            @ApiResponse(
                    responseCode = "409",
                    description = "CNPJ in use, inactive station or concurrent change"
            )
    })
    public StationResponse update(
            @PathVariable UUID id,
            @Valid @RequestBody StationRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        StationId stationId = StationId.from(id);
        manage.update(stationId, request.toCommand(), actor(jwt));

        return load(stationId);
    }

    @PostMapping(value = "/{id}/temporary-closure", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "closeStationTemporarily",
            summary = "Mark a station as temporarily closed"
    )
    @ApiResponse(responseCode = "409", description = "Already closed or inactive")
    public StationResponse closeTemporarily(
            @PathVariable UUID id,
            @Valid @RequestBody TemporaryClosureRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        StationId stationId = StationId.from(id);
        manage.closeTemporarily(stationId, request.reason(), actor(jwt));

        return load(stationId);
    }

    @DeleteMapping("/{id}/temporary-closure")
    @Operation(operationId = "reopenStation", summary = "End a temporary closure")
    @ApiResponse(responseCode = "409", description = "Not temporarily closed or inactive")
    public StationResponse reopen(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        StationId stationId = StationId.from(id);
        manage.reopen(stationId, actor(jwt));

        return load(stationId);
    }

    @PostMapping(value = "/{id}/inactivation", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "inactivateStation",
            summary = "Inactivate a station (logical; history is kept)"
    )
    @ApiResponse(responseCode = "409", description = "Already inactive")
    public StationResponse inactivate(
            @PathVariable UUID id,
            @Valid @RequestBody InactivationRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        StationId stationId = StationId.from(id);
        manage.inactivate(stationId, request.reason(), request.note(), actor(jwt));

        return load(stationId);
    }

    private StationResponse load(StationId id) {
        return query.findById(id, true)
                .map(StationResponse::of)
                .orElseThrow(() -> new StationNotFoundException(id));
    }

    private static UUID actor(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
