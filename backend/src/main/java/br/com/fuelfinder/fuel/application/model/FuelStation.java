package br.com.fuelfinder.fuel.application.model;

import java.util.Objects;
import java.util.UUID;

/**
 * O que o modulo de combustiveis precisa saber de um
 * posto ativo.
 */
public record FuelStation(UUID id, String city, String state) {

    public FuelStation {
        Objects.requireNonNull(id, "Posto nao pode ser nulo.");
        Objects.requireNonNull(city, "Cidade nao pode ser nula.");
        Objects.requireNonNull(state, "UF nao pode ser nula.");
    }
}
