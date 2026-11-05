package br.com.fuelfinder.navigation.application.model;

import br.com.fuelfinder.navigation.domain.valueobject.Coordinate;

import java.util.Objects;
import java.util.UUID;

/**
 * Posto de destino, com os dados publicos que a tela de
 * navegacao mostra.
 *
 * @param operatingStatus situacao de atendimento agora
 *                        (OPEN, CLOSED ou TEMPORARILY_CLOSED)
 */
public record StationDestination(
        UUID stationId,
        String name,
        String street,
        String city,
        String state,
        Coordinate location,
        String operatingStatus
) {

    public StationDestination {
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");
        Objects.requireNonNull(name, "Nome nao pode ser nulo.");
        Objects.requireNonNull(street, "Endereco nao pode ser nulo.");
        Objects.requireNonNull(city, "Cidade nao pode ser nula.");
        Objects.requireNonNull(state, "UF nao pode ser nula.");
        Objects.requireNonNull(location, "Localizacao nao pode ser nula.");
        Objects.requireNonNull(operatingStatus, "Situacao nao pode ser nula.");
    }
}
