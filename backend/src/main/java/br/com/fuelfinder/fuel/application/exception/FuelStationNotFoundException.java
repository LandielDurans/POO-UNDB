package br.com.fuelfinder.fuel.application.exception;

public final class FuelStationNotFoundException extends RuntimeException {

    public FuelStationNotFoundException() {
        super("Posto nao encontrado ou inativo.");
    }
}
