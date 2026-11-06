package br.com.fuelfinder.station.adapter.in.web;

import br.com.fuelfinder.station.adapter.in.web.dto.AuditEventResponse;
import br.com.fuelfinder.station.adapter.in.web.dto.StationResponse;
import br.com.fuelfinder.station.adapter.in.web.dto.TemporaryClosureRequest;
import br.com.fuelfinder.station.application.exception.NotAStationManagerException;
import br.com.fuelfinder.station.application.port.in.FindManagedStationUseCase;
import br.com.fuelfinder.station.application.port.in.ManageStationsUseCase;
import br.com.fuelfinder.station.application.port.in.QueryStationAuditUseCase;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;
import br.com.fuelfinder.station.domain.valueobject.StationId;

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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * O posto do gerente autenticado (2.67). A URL nunca
 * leva o id do posto: ele vem do vinculo ativo, entao um
 * gerente nao alcanca outra unidade. O papel
 * STATION_MANAGER e exigido em /api/v1/manager/**.
 */
@RestController
@RequestMapping(value = "/api/v1/manager/station", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Station (manager)", description = "The authenticated manager's own station")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "401", description = "Not authenticated"),
        @ApiResponse(
                responseCode = "403",
                description = "Not a station manager (ACCESS_DENIED or NOT_A_STATION_MANAGER)"
        )
})
public class ManagerStationController {

    private final FindManagedStationUseCase managed;
    private final ManageStationsUseCase manage;
    private final QueryStationsUseCase query;
    private final QueryStationAuditUseCase audit;

    public ManagerStationController(
            FindManagedStationUseCase managed,
            ManageStationsUseCase manage,
            QueryStationsUseCase query,
            QueryStationAuditUseCase audit
    ) {
        this.managed = Objects.requireNonNull(managed);
        this.manage = Objects.requireNonNull(manage);
        this.query = Objects.requireNonNull(query);
        this.audit = Objects.requireNonNull(audit);
    }

    @GetMapping
    @Operation(operationId = "getManagedStation", summary = "The station I manage")
    public StationResponse get(@AuthenticationPrincipal Jwt jwt) {
        return load(managed.stationOf(actor(jwt)));
    }

    @PostMapping(value = "/temporary-closure", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(operationId = "closeManagedStation", summary = "Mark my station as temporarily closed")
    @ApiResponse(responseCode = "409", description = "Already closed (INVALID_STATION_STATE)")
    public StationResponse closeTemporarily(
            @Valid @RequestBody TemporaryClosureRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID actor = actor(jwt);
        StationId stationId = managed.stationOf(actor);
        manage.closeTemporarily(stationId, request.reason(), actor);

        return load(stationId);
    }

    @DeleteMapping("/temporary-closure")
    @Operation(operationId = "reopenManagedStation", summary = "End my station's temporary closure")
    @ApiResponse(responseCode = "409", description = "Not closed (INVALID_STATION_STATE)")
    public StationResponse reopen(@AuthenticationPrincipal Jwt jwt) {
        UUID actor = actor(jwt);
        StationId stationId = managed.stationOf(actor);
        manage.reopen(stationId, actor);

        return load(stationId);
    }

    @GetMapping("/audit")
    @Operation(
            operationId = "getManagedStationAudit",
            summary = "Audit trail of my station, newest first (2.55)"
    )
    @ApiResponse(responseCode = "400", description = "Invalid paging (size 1 to 100)")
    public List<AuditEventResponse> audit(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return audit.audit(managed.stationOf(actor(jwt)), page, size).stream()
                .map(AuditEventResponse::of)
                .toList();
    }

    private StationResponse load(StationId id) {
        return query.findById(id, false)
                .map(StationResponse::of)
                .orElseThrow(NotAStationManagerException::new);
    }

    private static UUID actor(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
