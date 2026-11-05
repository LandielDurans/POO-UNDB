package br.com.fuelfinder.navigation.adapter.in.web.dto;

import br.com.fuelfinder.navigation.application.model.ExternalNavigationLinks;
import br.com.fuelfinder.navigation.application.model.RouteToStation;
import br.com.fuelfinder.navigation.application.model.StationDestination;
import br.com.fuelfinder.navigation.domain.model.Route;
import br.com.fuelfinder.navigation.domain.model.RouteInstruction;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Schema(description = "Car route to a station")
public record RouteResponse(

        Station station,

        @Schema(description = "Route length in meters", example = "10805")
        long distanceMeters,

        @Schema(description = "Estimated driving time in seconds", example = "802")
        long durationSeconds,

        @Schema(description = "Route bounding box: [minLongitude, minLatitude, maxLongitude, maxLatitude]")
        List<Double> bbox,

        @Schema(description = "GeoJSON LineString; coordinates are [longitude, latitude]")
        Geometry geometry,

        @Schema(description = "Turn-by-turn instructions in Brazilian Portuguese")
        List<Instruction> instructions,

        @Schema(description = "Open the destination in an external navigation app")
        ExternalLinks externalLinks,

        Attribution attribution,

        @Schema(description = "Date of the road data used, when known")
        String mapDataTimestamp,

        Instant calculatedAt

) {
    public static final String OSM_COPYRIGHT_URL = "https://www.openstreetmap.org/copyright";

    // O Spring MVC registra o corpo em TRACE, e o tracado
    // comeca no ponto da rua mais proximo da origem.
    @Override
    public String toString() {
        return "RouteResponse[REDACTED]";
    }

    public record Station(
            UUID id,
            String name,
            Address address,
            Location location,
            @Schema(allowableValues = {"OPEN", "CLOSED", "TEMPORARILY_CLOSED"})
            String operatingStatus
    ) {
    }

    public record Address(String street, String city, String state) {
    }

    public record Location(double latitude, double longitude) {
    }

    public record Geometry(
            @Schema(example = "LineString")
            String type,
            List<List<Double>> coordinates
    ) {
    }

    public record Instruction(
            @Schema(example = "Vire à esquerda na Avenida Jerônimo de Albuquerque")
            String text,
            String streetName,
            @Schema(description = "Maneuver, e.g. CONTINUE, TURN_LEFT, KEEP_RIGHT, ENTER_ROUNDABOUT, ARRIVE")
            String maneuver,
            long distanceMeters,
            long durationSeconds,
            @Schema(description = "[first, last] indexes into geometry.coordinates")
            List<Integer> pointRange,
            @Schema(description = "Roundabout exit; null when not applicable or when the route ends inside the roundabout")
            Integer exitNumber
    ) {
    }

    public record ExternalLinks(String googleMaps, String waze) {

        public static ExternalLinks of(ExternalNavigationLinks links) {
            return new ExternalLinks(links.googleMaps().toString(), links.waze().toString());
        }
    }

    @Schema(description = "Map data credits that must be shown with the route (ODbL)")
    public record Attribution(List<String> copyrights, String url) {
    }

    public static RouteResponse of(RouteToStation result) {
        StationDestination destination = result.destination();
        Route route = result.route();

        return new RouteResponse(
                new Station(
                        destination.stationId(),
                        destination.name(),
                        new Address(destination.street(), destination.city(), destination.state()),
                        new Location(
                                destination.location().latitude(),
                                destination.location().longitude()
                        ),
                        destination.operatingStatus()
                ),
                Math.round(route.distanceMeters()),
                seconds(route.duration()),
                route.boundingBox(),
                new Geometry(
                        "LineString",
                        route.geometry().stream()
                                .map(point -> List.of(point.longitude(), point.latitude()))
                                .toList()
                ),
                route.instructions().stream().map(RouteResponse::instruction).toList(),
                ExternalLinks.of(result.externalLinks()),
                new Attribution(route.dataCopyrights(), OSM_COPYRIGHT_URL),
                route.mapDataTimestamp(),
                result.calculatedAt()
        );
    }

    private static Instruction instruction(RouteInstruction instruction) {
        return new Instruction(
                instruction.text(),
                instruction.streetName(),
                instruction.maneuver().name(),
                Math.round(instruction.distanceMeters()),
                seconds(instruction.duration()),
                List.of(instruction.fromPoint(), instruction.toPoint()),
                instruction.exitNumber()
        );
    }

    private static long seconds(Duration duration) {
        return Math.round(duration.toMillis() / 1000.0);
    }
}
