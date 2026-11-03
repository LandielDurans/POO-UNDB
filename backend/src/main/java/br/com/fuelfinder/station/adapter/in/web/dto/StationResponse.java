package br.com.fuelfinder.station.adapter.in.web.dto;

import br.com.fuelfinder.station.application.model.NearbyStation;
import br.com.fuelfinder.station.application.model.StationView;
import br.com.fuelfinder.station.domain.model.Station;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

@Schema(description = "Station with its operating status at request time")
public record StationResponse(

        UUID id,

        @Schema(example = "Posto Litoraneo")
        String name,

        @Schema(example = "11.222.333/0001-81")
        String cnpj,

        @Schema(description = "Null for unbranded stations", example = "Ipiranga")
        String brand,

        Address address,

        Location location,

        OpeningHours openingHours,

        @Schema(
                description = "Derived from opening hours and temporary closure",
                allowableValues = {"OPEN", "CLOSED", "TEMPORARILY_CLOSED"}
        )
        String operatingStatus,

        @Schema(description = "Present only while temporarily closed")
        TemporaryClosure temporaryClosure,

        @Schema(description = "Only in nearby search: straight-line distance in meters")
        Long distanceMeters,

        @Schema(allowableValues = {"ACTIVE", "INACTIVE"})
        String status,

        @Schema(description = "Present only for inactive stations (admin routes)")
        Inactivation inactivation

) {
    public record Address(String street, String city, String state) {
    }

    public record Location(double latitude, double longitude) {
    }

    public record OpeningHours(boolean alwaysOpen, LocalTime opensAt, LocalTime closesAt) {
    }

    public record TemporaryClosure(Instant since, String reason) {
    }

    public record Inactivation(Instant at, String reason, String note) {
    }

    public static StationResponse of(StationView view) {
        return of(view, null);
    }

    public static StationResponse of(NearbyStation nearby) {
        return of(nearby.view(), Math.round(nearby.distanceMeters()));
    }

    private static StationResponse of(StationView view, Long distanceMeters) {
        Station station = view.station();

        return new StationResponse(
                station.getId().value(),
                station.getName(),
                station.getCnpj().formatted(),
                station.getBrand().orElse(null),
                new Address(
                        station.getAddress().street(),
                        station.getAddress().city(),
                        station.getAddress().state()
                ),
                new Location(
                        station.getLocation().latitude(),
                        station.getLocation().longitude()
                ),
                new OpeningHours(
                        station.getOpeningHours().alwaysOpen(),
                        station.getOpeningHours().opensAt(),
                        station.getOpeningHours().closesAt()
                ),
                view.operatingStatus().name(),
                station.getTemporaryClosure()
                        .map(closure -> new TemporaryClosure(
                                closure.since(), closure.reason()
                        ))
                        .orElse(null),
                distanceMeters,
                station.getStatus().name(),
                station.getInactivation()
                        .map(inactivation -> new Inactivation(
                                inactivation.at(),
                                inactivation.reason().name(),
                                inactivation.note()
                        ))
                        .orElse(null)
        );
    }
}
