package br.com.fuelfinder.review.adapter.in.web;

import br.com.fuelfinder.review.adapter.in.web.dto.RatingSummaryResponse;
import br.com.fuelfinder.review.adapter.in.web.dto.ReviewPageResponse;
import br.com.fuelfinder.review.adapter.in.web.dto.ReviewRequest;
import br.com.fuelfinder.review.adapter.in.web.dto.ReviewResponse;
import br.com.fuelfinder.review.application.model.ReviewPage;
import br.com.fuelfinder.review.application.port.in.ManageReviewsUseCase;
import br.com.fuelfinder.review.application.port.in.PublishReviewCommand;
import br.com.fuelfinder.review.application.port.in.QueryReviewsUseCase;
import br.com.fuelfinder.review.domain.model.Review;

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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Avaliacoes de um posto: leitura publica, publicacao
 * com login (2.34).
 */
@RestController
@RequestMapping(value = "/api/v1/stations/{id}/reviews", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Reviews", description = "Station reviews")
@ApiResponse(responseCode = "404", description = "Unknown or inactive station (STATION_NOT_FOUND)")
public class StationReviewController {

    private final ManageReviewsUseCase manage;
    private final QueryReviewsUseCase query;
    private final Clock clock;

    public StationReviewController(ManageReviewsUseCase manage, QueryReviewsUseCase query, Clock clock) {
        this.manage = Objects.requireNonNull(manage);
        this.query = Objects.requireNonNull(query);
        this.clock = Objects.requireNonNull(clock);
    }

    @GetMapping
    @Operation(operationId = "listStationReviews", summary = "Active reviews of a station, newest first")
    public ReviewPageResponse list(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal Jwt jwt
    ) {
        ReviewPage result = query.list(id, page, size);
        UUID viewer = viewer(jwt);
        Instant now = clock.instant();

        return new ReviewPageResponse(
                result.items().stream()
                        .map(review -> ReviewResponse.of(review, viewer, query.editWindow(), now))
                        .toList(),
                result.page(),
                result.size(),
                result.total()
        );
    }

    @GetMapping("/summary")
    @Operation(operationId = "getStationRating", summary = "Average rating of a station, overall and per criterion")
    public RatingSummaryResponse summary(@PathVariable UUID id) {
        return RatingSummaryResponse.of(id, query.summary(id));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @SecurityRequirement(name = "bearerAuth")
    @Operation(
            operationId = "reviewStation",
            summary = "Review a station",
            description = """
                    Published immediately. The overall score is the
                    average of the four scores. The same user can review
                    the same station again only 7 days after the last
                    review, and can edit it for 3 minutes.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Review published"),
            @ApiResponse(responseCode = "400", description = "Invalid scores or comment"),
            @ApiResponse(responseCode = "401", description = "Not authenticated"),
            @ApiResponse(responseCode = "409", description = "Reviewed less than 7 days ago (REVIEW_TOO_SOON)")
    })
    public ResponseEntity<ReviewResponse> publish(
            @PathVariable UUID id,
            @Valid @RequestBody ReviewRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID author = viewer(jwt);
        Review review = manage.publish(new PublishReviewCommand(id, author, request.scores(), request.comment()));

        return ResponseEntity
                .created(URI.create("/api/v1/reviews/" + review.getId()))
                .body(ReviewResponse.of(review, author, query.editWindow(), clock.instant()));
    }

    private static UUID viewer(Jwt jwt) {
        return jwt == null ? null : UUID.fromString(jwt.getSubject());
    }
}
