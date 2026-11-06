package br.com.fuelfinder.navigation.domain.model;

import br.com.fuelfinder.navigation.domain.valueobject.Coordinate;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * Rota de carro calculada entre dois pontos.
 *
 * A geometria comeca no ponto da rua mais proximo da
 * origem (nao na posicao exata enviada) e termina no
 * ponto mais proximo do destino.
 *
 * @param mapDataTimestamp data dos dados do mapa, quando informada
 */
public record Route(
        double distanceMeters,
        Duration duration,
        List<Coordinate> geometry,
        List<RouteInstruction> instructions,
        List<String> dataCopyrights,
        String mapDataTimestamp
) {

    public Route {
        Objects.requireNonNull(duration, "Duracao nao pode ser nula.");
        Objects.requireNonNull(geometry, "Geometria nao pode ser nula.");
        Objects.requireNonNull(instructions, "Instrucoes nao podem ser nulas.");

        if (!Double.isFinite(distanceMeters) || distanceMeters < 0) {
            throw new IllegalArgumentException(
                    "Distancia deve ser maior ou igual a zero."
            );
        }

        if (duration.isNegative()) {
            throw new IllegalArgumentException("Duracao nao pode ser negativa.");
        }

        if (geometry.isEmpty()) {
            throw new IllegalArgumentException("Rota sem geometria.");
        }

        // Origem e destino no mesmo ponto da rua: uma linha
        // precisa de dois pontos, entao o ponto e repetido.
        geometry = geometry.size() == 1
                ? List.of(geometry.getFirst(), geometry.getFirst())
                : List.copyOf(geometry);

        if (instructions.isEmpty()) {
            throw new IllegalArgumentException("Rota sem instrucoes.");
        }

        instructions = List.copyOf(instructions);

        for (RouteInstruction instruction : instructions) {
            if (instruction.toPoint() >= geometry.size()) {
                throw new IllegalArgumentException(
                        "Instrucao aponta para fora da geometria."
                );
            }
        }

        dataCopyrights = dataCopyrights == null
                ? List.of()
                : List.copyOf(dataCopyrights);
    }

    /**
     * Retangulo que envolve a rota, no formato
     * [lonMin, latMin, lonMax, latMax] (GeoJSON).
     */
    public List<Double> boundingBox() {
        double minLat = Double.POSITIVE_INFINITY;
        double minLon = Double.POSITIVE_INFINITY;
        double maxLat = Double.NEGATIVE_INFINITY;
        double maxLon = Double.NEGATIVE_INFINITY;

        for (Coordinate point : geometry) {
            minLat = Math.min(minLat, point.latitude());
            minLon = Math.min(minLon, point.longitude());
            maxLat = Math.max(maxLat, point.latitude());
            maxLon = Math.max(maxLon, point.longitude());
        }

        return List.of(minLon, minLat, maxLon, maxLat);
    }
}
