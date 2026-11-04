package br.com.fuelfinder.station.domain.valueobject;

/**
 * Coordenada geografica (WGS 84, SRID 4326),
 * em graus decimais.
 */
public record GeoPoint(double latitude, double longitude) {

    public GeoPoint {
        if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException(
                    "Latitude deve estar entre -90 e 90."
            );
        }

        if (!Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException(
                    "Longitude deve estar entre -180 e 180."
            );
        }
    }
}
