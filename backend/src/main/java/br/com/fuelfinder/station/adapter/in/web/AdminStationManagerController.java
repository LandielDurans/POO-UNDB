package br.com.fuelfinder.station.adapter.in.web;

import br.com.fuelfinder.station.adapter.in.web.dto.AssignManagerRequest;
import br.com.fuelfinder.station.adapter.in.web.dto.RemoveManagerRequest;
import br.com.fuelfinder.station.adapter.in.web.dto.StationManagerResponse;
import br.com.fuelfinder.station.application.exception.StationHasNoManagerException;
import br.com.fuelfinder.station.application.port.in.ManageStationManagerUseCase;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;
import java.util.UUID;

/**
 * Vinculo de gerentes pelo ADMIN. O papel ADMIN e
 * exigido para todo /api/v1/admin/**.
 */
@RestController
@RequestMapping(
        value = "/api/v1/admin/stations/{id}/manager",
        produces = MediaType.APPLICATION_JSON_VALUE
)
@Tag(name = "Stations (admin)", description = "Station registry management, ADMIN only")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "401", description = "Not authenticated"),
        @ApiResponse(responseCode = "403", description = "Not an ADMIN"),
        @ApiResponse(responseCode = "404", description = "Unknown station")
})
public class AdminStationManagerController {

    private final ManageStationManagerUseCase managers;

    public AdminStationManagerController(ManageStationManagerUseCase managers) {
        this.managers = Objects.requireNonNull(managers);
    }

    @GetMapping
    @Operation(operationId = "getStationManager", summary = "Current manager of a station")
    @ApiResponse(responseCode = "404", description = "No manager (STATION_MANAGER_NOT_FOUND)")
    public StationManagerResponse get(@PathVariable UUID id) {
        return managers.currentManager(StationId.from(id))
                .map(StationManagerResponse::of)
                .orElseThrow(StationHasNoManagerException::new);
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "assignStationManager",
            summary = "Link a manager to a station, replacing the current one",
            description = """
                    Replacing requires a reason. The previous manager
                    loses the role and all sessions in the same
                    operation. The new manager gets the role on the
                    next token refresh or login.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Manager linked"),
            @ApiResponse(responseCode = "400", description = "Invalid e-mail or missing reason"),
            @ApiResponse(
                    responseCode = "409",
                    description = "Ineligible account, account already manages a station, or inactive station"
            )
    })
    public StationManagerResponse assign(
            @PathVariable UUID id,
            @Valid @RequestBody AssignManagerRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        StationId stationId = StationId.from(id);
        managers.assign(stationId, request.email(), request.reason(), request.note(), actor(jwt));

        return get(id);
    }

    @PostMapping(value = "/removal", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "removeStationManager",
            summary = "End the current manager's link; the account loses the role and sessions"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Manager removed"),
            @ApiResponse(responseCode = "404", description = "No manager (STATION_MANAGER_NOT_FOUND)")
    })
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(
            @PathVariable UUID id,
            @Valid @RequestBody RemoveManagerRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        managers.remove(StationId.from(id), request.reason(), request.note(), actor(jwt));
    }

    private static UUID actor(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
