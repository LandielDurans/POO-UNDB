package br.com.fuelfinder.fuel.application.model;

import br.com.fuelfinder.fuel.application.plausibility.PlausibilityCheck;

import java.util.Objects;

public record PriceUpdate(FuelView fuel, PlausibilityCheck check) {

    public PriceUpdate {
        Objects.requireNonNull(fuel, "Combustivel nao pode ser nulo.");
        Objects.requireNonNull(check, "Checagem nao pode ser nula.");
    }
}
