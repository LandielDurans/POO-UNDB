package br.com.fuelfinder.fuel.application.model;

import br.com.fuelfinder.fuel.domain.model.StationFuel;

import java.util.Objects;

/**
 * Combustivel com o "desatualizado" (2.24) calculado
 * no momento da consulta.
 */
public record FuelView(StationFuel fuel, boolean stale) {

    public FuelView {
        Objects.requireNonNull(fuel, "Combustivel nao pode ser nulo.");
    }
}
