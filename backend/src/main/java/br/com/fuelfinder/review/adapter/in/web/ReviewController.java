package br.com.fuelfinder.review.adapter.in.web;

import br.com.fuelfinder.review.adapter.in.web.dto.ReviewRequest;
import br.com.fuelfinder.review.adapter.in.web.dto.ReviewResponse;
import br.com.fuelfinder.review.application.port.in.ManageReviewsUseCase;
import br.com.fuelfinder.review.application.port.in.QueryReviewsUseCase;
import br.com.fuelfinder.review.domain.model.Review;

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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

/**
 * Edicao e exclusao pelo autor (2.37).
 */
@RestController
@RequestMapping(value = "/api/v1/reviews/{reviewId}", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Reviews", description = "Station reviews")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "401", description = "Not authenticated"),
        @ApiResponse(responseCode = "403", description = "Someone else's review (REVIEW_NOT_OWNED)"),
        @ApiResponse(responseCode = "404", description = "Unknown review (REVIEW_NOT_FOUND)")
})
public class ReviewController {

    private final ManageReviewsUseCase manage;
    private final QueryReviewsUseCase query;
    private final Clock clock;

    public ReviewController(ManageReviewsUseCase manage, QueryReviewsUseCase query, Clock clock) {
        this.manage = Objects.requireNonNull(manage);
        this.query = Objects.requireNonNull(query);
        this.clock = Objects.requireNonNull(clock);
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(operationId = "editReview", summary = "Edit my review, up to 3 minutes after publishing")
    @ApiResponse(
            responseCode = "409",
            description = "Edit window closed (REVIEW_EDIT_WINDOW_CLOSED) or review deleted/removed"
    )
    public ReviewResponse edit(
            @PathVariable UUID reviewId,
            @Valid @RequestBody ReviewRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID editor = actor(jwt);
        Review review = manage.edit(reviewId, editor, request.scores(), request.comment());

        return ReviewResponse.of(review, editor, query.editWindow(), clock.instant());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteReview", summary = "Delete my review, at any time")
    public void delete(@PathVariable UUID reviewId, @AuthenticationPrincipal Jwt jwt) {
        manage.delete(reviewId, actor(jwt));
    }

    private static UUID actor(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
