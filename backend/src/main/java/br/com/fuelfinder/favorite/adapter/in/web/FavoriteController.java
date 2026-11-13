package br.com.fuelfinder.favorite.adapter.in.web;

import br.com.fuelfinder.favorite.adapter.in.web.dto.FavoriteResponse;
import br.com.fuelfinder.favorite.application.exception.FavoriteStationNotFoundException;
import br.com.fuelfinder.favorite.application.port.in.ManageFavoritesUseCase;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Favoritos do usuario autenticado (2.40). Exige login
 * pela regra padrao da seguranca.
 */
@RestController
@RequestMapping(value = "/api/v1/me/favorites", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Favorites", description = "The logged-in user's favorite stations")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "Not authenticated")
public class FavoriteController {

    private final ManageFavoritesUseCase favorites;

    public FavoriteController(ManageFavoritesUseCase favorites) {
        this.favorites = Objects.requireNonNull(favorites);
    }

    @GetMapping
    @Operation(operationId = "listFavorites", summary = "My favorite stations, most recent first")
    public List<FavoriteResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return favorites.list(user(jwt)).stream().map(FavoriteResponse::of).toList();
    }

    @PutMapping("/{stationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "addFavorite", summary = "Add a station to my favorites (idempotent)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "In the favorites"),
            @ApiResponse(responseCode = "404", description = "Unknown or inactive station (STATION_NOT_FOUND)")
    })
    public void add(@PathVariable UUID stationId, @AuthenticationPrincipal Jwt jwt) {
        favorites.add(user(jwt), stationId);
    }

    @DeleteMapping("/{stationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "removeFavorite", summary = "Remove a station from my favorites (idempotent)")
    public void remove(@PathVariable UUID stationId, @AuthenticationPrincipal Jwt jwt) {
        favorites.remove(user(jwt), stationId);
    }

    @ExceptionHandler(FavoriteStationNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(FavoriteStationNotFoundException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        problem.setTitle("Posto nao encontrado");
        problem.setProperty("code", "STATION_NOT_FOUND");

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    private static UUID user(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
