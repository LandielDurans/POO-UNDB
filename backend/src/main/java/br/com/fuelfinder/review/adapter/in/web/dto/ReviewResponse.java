package br.com.fuelfinder.review.adapter.in.web.dto;

import br.com.fuelfinder.review.domain.model.Review;
import br.com.fuelfinder.review.domain.valueobject.ReviewScores;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * A identidade do autor nao e exposta; "mine" indica as
 * avaliacoes do proprio usuario logado.
 */
public record ReviewResponse(

        UUID id,
        UUID stationId,
        Scores scores,

        @Schema(description = "Average of the four scores, computed by the backend", example = "4.25")
        BigDecimal overall,

        String comment,
        Instant createdAt,
        Instant updatedAt,

        @Schema(description = "Written by the logged-in user")
        boolean mine,

        @Schema(description = "Mine and still editable until this instant; null otherwise")
        Instant editableUntil

) {

    public record Scores(int service, int cleanliness, int fuelQuality, int price) {
    }

    public static ReviewResponse of(Review review, UUID viewerId, Duration editWindow, Instant now) {
        ReviewScores scores = review.getScores();
        boolean mine = viewerId != null && review.isAuthoredBy(viewerId);

        return new ReviewResponse(
                review.getId(),
                review.getStationId(),
                new Scores(scores.service(), scores.cleanliness(), scores.fuelQuality(), scores.price()),
                review.overall(),
                review.getComment().orElse(null),
                review.getCreatedAt(),
                review.getUpdatedAt(),
                mine,
                mine && review.isEditableAt(now, editWindow)
                        ? review.getCreatedAt().plus(editWindow)
                        : null
        );
    }
}
