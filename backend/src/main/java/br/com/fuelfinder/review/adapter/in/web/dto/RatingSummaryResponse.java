package br.com.fuelfinder.review.adapter.in.web.dto;

import br.com.fuelfinder.review.application.model.RatingSummary;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "Averages of the station's active reviews; null without reviews")
public record RatingSummaryResponse(
        UUID stationId,
        long count,
        BigDecimal averageRating,
        BigDecimal service,
        BigDecimal cleanliness,
        BigDecimal fuelQuality,
        BigDecimal price
) {

    public static RatingSummaryResponse of(UUID stationId, RatingSummary summary) {
        return new RatingSummaryResponse(
                stationId,
                summary.count(),
                summary.overall(),
                summary.service(),
                summary.cleanliness(),
                summary.fuelQuality(),
                summary.price()
        );
    }
}
