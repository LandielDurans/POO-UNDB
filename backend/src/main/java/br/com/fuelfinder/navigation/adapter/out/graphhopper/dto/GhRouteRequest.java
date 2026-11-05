package br.com.fuelfinder.navigation.adapter.out.graphhopper.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Corpo do POST /route do GraphHopper.
 *
 * Lista fechada de campos: nunca enviamos custom_model,
 * ch.disable ou qualquer valor vindo do cliente
 * (custom_model foi a porta da falha GHSA-mg8w-mq9r-f9c6).
 *
 * @param points pares [longitude, latitude]: origem e destino
 */
public record GhRouteRequest(
        List<List<Double>> points,
        String profile,
        String locale,
        boolean instructions,
        @JsonProperty("calc_points") boolean calcPoints,
        @JsonProperty("points_encoded") boolean pointsEncoded
) {

    public static GhRouteRequest of(
            double originLatitude,
            double originLongitude,
            double destinationLatitude,
            double destinationLongitude,
            String profile,
            String locale
    ) {
        return new GhRouteRequest(
                List.of(
                        List.of(originLongitude, originLatitude),
                        List.of(destinationLongitude, destinationLatitude)
                ),
                profile,
                locale,
                true,
                true,
                false
        );
    }

    // O RestClient registra o corpo enviado em DEBUG.
    @Override
    public String toString() {
        return "GhRouteRequest[REDACTED]";
    }
}
