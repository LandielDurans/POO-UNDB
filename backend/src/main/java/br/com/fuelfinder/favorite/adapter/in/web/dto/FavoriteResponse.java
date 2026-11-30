package br.com.fuelfinder.favorite.adapter.in.web.dto;

import br.com.fuelfinder.favorite.application.model.FavoriteStation;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

public record FavoriteResponse(
        UUID stationId,
        String name,
        String brand,
        Address address,
        Location location,
        @Schema(allowableValues = {"OPEN", "CLOSED", "TEMPORARILY_CLOSED"})
        String operatingStatus,
        Instant addedAt
) {

    public record Address(String street, String city, String state) {
    }

    public record Location(double latitude, double longitude) {
    }

    public static FavoriteResponse of(FavoriteStation favorite) {
        return new FavoriteResponse(
                favorite.stationId(),
                favorite.name(),
                favorite.brand(),
                new Address(favorite.street(), favorite.city(), favorite.state()),
                new Location(favorite.latitude(), favorite.longitude()),
                favorite.operatingStatus(),
                favorite.addedAt()
        );
    }
}
