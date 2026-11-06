package br.com.fuelfinder.navigation.domain.model;

import br.com.fuelfinder.navigation.domain.enums.Maneuver;

import java.time.Duration;
import java.util.Objects;

/**
 * Uma instrucao da rota ("Vire a esquerda na Rua X").
 *
 * @param fromPoint primeiro indice do trecho na geometria da rota
 * @param toPoint   ultimo indice do trecho na geometria da rota
 * @param exitNumber saida da rotatoria, quando houver
 */
public record RouteInstruction(
        String text,
        String streetName,
        Maneuver maneuver,
        double distanceMeters,
        Duration duration,
        int fromPoint,
        int toPoint,
        Integer exitNumber
) {

    public RouteInstruction {
        Objects.requireNonNull(text, "Texto da instrucao nao pode ser nulo.");
        streetName = streetName == null ? "" : streetName;
        Objects.requireNonNull(maneuver, "Manobra nao pode ser nula.");
        Objects.requireNonNull(duration, "Duracao nao pode ser nula.");

        if (!Double.isFinite(distanceMeters) || distanceMeters < 0) {
            throw new IllegalArgumentException(
                    "Distancia da instrucao deve ser maior ou igual a zero."
            );
        }

        if (duration.isNegative()) {
            throw new IllegalArgumentException(
                    "Duracao da instrucao nao pode ser negativa."
            );
        }

        if (fromPoint < 0 || toPoint < fromPoint) {
            throw new IllegalArgumentException(
                    "Trecho da instrucao invalido."
            );
        }

        if (exitNumber != null && exitNumber < 1) {
            throw new IllegalArgumentException(
                    "Saida da rotatoria deve ser positiva."
            );
        }
    }
}
