package br.com.fuelfinder.navigation.domain.valueobject;

/**
 * Posicao geografica (WGS 84) usada no roteamento.
 *
 * O modulo de navegacao tem a propria coordenada em
 * vez de reusar o GeoPoint dos postos: as duas evoluem
 * de forma independente (camada anticorrupcao).
 *
 * A posicao do usuario nunca deve ir para logs, entao
 * toString() e as mensagens de validacao nao trazem os
 * valores.
 */
public record Coordinate(double latitude, double longitude) {

    public Coordinate {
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

    @Override
    public String toString() {
        return "Coordinate[REDACTED]";
    }
}
