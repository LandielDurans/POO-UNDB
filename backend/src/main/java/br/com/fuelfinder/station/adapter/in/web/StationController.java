package br.com.fuelfinder.station.adapter.in.web;

import br.com.fuelfinder.station.adapter.in.web.dto.StationPageResponse;
import br.com.fuelfinder.station.adapter.in.web.dto.StationResponse;
import br.com.fuelfinder.station.application.exception.StationNotFoundException;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;
import br.com.fuelfinder.station.domain.valueobject.GeoPoint;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@RestController
@RequestMapping(value = "/api/v1/stations", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Stations", description = "Station search for visitors and users")
public class StationController {

    private final QueryStationsUseCase stations;

    public StationController(QueryStationsUseCase stations) {
        this.stations = Objects.requireNonNull(stations);
    }

    @GetMapping
    @Operation(
            operationId = "searchStations",
            summary = "Search active stations by name, address or city",
            description = """
                    Public. Case- and accent-insensitive; an empty
                    query lists all stations alphabetically.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Page of stations"),
            @ApiResponse(responseCode = "400", description = "Invalid paging or query")
    })
    public StationPageResponse search(
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return StationPageResponse.of(stations.search(query, page, size, false));
    }

    @GetMapping("/nearby")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(
            operationId = "findNearbyStations",
            summary = "Active stations near a position, nearest first",
            description = """
                    Requires login. The position is used only for
                    this request and is never stored.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Stations with distance"),
            @ApiResponse(responseCode = "400", description = "Invalid position, radius or limit"),
            @ApiResponse(responseCode = "401", description = "Not authenticated")
    })
    public List<StationResponse> nearby(
            @RequestParam double latitude,
            @RequestParam double longitude,
            @Parameter(description = "Search radius in km, up to 50")
            @RequestParam(defaultValue = "5") double radiusKm,
            @RequestParam(defaultValue = "20") int limit
    ) {
        return stations.nearby(
                        new GeoPoint(latitude, longitude),
                        radiusKm * 1000,
                        limit
                ).stream()
                .map(StationResponse::of)
                .toList();
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getStation", summary = "Get an active station")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Station found"),
            @ApiResponse(responseCode = "404", description = "Unknown or inactive station")
    })
    public StationResponse get(@PathVariable UUID id) {
        StationId stationId = StationId.from(id);

        return stations.findById(stationId, false)
                .map(StationResponse::of)
                .orElseThrow(() -> new StationNotFoundException(stationId));
    }
}
