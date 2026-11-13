package br.com.fuelfinder.ranking.adapter.in.web;

import br.com.fuelfinder.fuel.domain.enums.FuelType;
import br.com.fuelfinder.ranking.adapter.in.web.dto.RankingResponse;
import br.com.fuelfinder.ranking.application.port.in.RankStationsUseCase;
import br.com.fuelfinder.ranking.application.port.in.RankingQuery;
import br.com.fuelfinder.ranking.domain.enums.RankingCriterion;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/**
 * Exige login (regra padrao da seguranca), como a busca
 * por proximidade: usa a localizacao do usuario (2.13).
 */
@RestController
@RequestMapping(value = "/api/v1/rankings", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Ranking", description = "Compare nearby stations")
@SecurityRequirement(name = "bearerAuth")
public class RankingController {

    private final RankStationsUseCase ranking;

    public RankingController(RankStationsUseCase ranking) {
        this.ranking = Objects.requireNonNull(ranking);
    }

    @GetMapping
    @Operation(
            operationId = "rankStations",
            summary = "Rank nearby active stations: cheapest, nearest or best value",
            description = """
                    Best value weighs price > distance > average rating
                    with fixed weights. Stations without price
                    information lose priority (except for NEAREST) and
                    temporarily closed stations go last. Stale prices
                    are not penalized. Without a fuel, all available
                    fuels are compared against the area average. The
                    position is not stored.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ranking, best first"),
            @ApiResponse(responseCode = "400", description = "Invalid position, radius, limit, criterion or fuel"),
            @ApiResponse(responseCode = "401", description = "Not authenticated")
    })
    public ResponseEntity<RankingResponse> rank(
            @RequestParam double latitude,
            @RequestParam double longitude,
            @Parameter(description = "Search radius in km, up to 50")
            @RequestParam(defaultValue = "5") double radiusKm,
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(defaultValue = "BEST_VALUE") RankingCriterion criterion,
            @Parameter(description = "Compare a single fuel; omit to compare all available fuels")
            @RequestParam(required = false) FuelType fuel
    ) {
        RankingResponse body = RankingResponse.of(ranking.rank(new RankingQuery(
                latitude,
                longitude,
                radiusKm * 1000,
                limit,
                criterion,
                fuel == null ? null : fuel.name()
        )));

        // Depende da posicao do usuario: nada de cache.
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
