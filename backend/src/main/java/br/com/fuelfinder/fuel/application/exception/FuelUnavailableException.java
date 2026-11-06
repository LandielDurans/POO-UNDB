package br.com.fuelfinder.fuel.application.exception;

public final class FuelUnavailableException extends RuntimeException {

    public FuelUnavailableException() {
        super("Combustivel indisponivel neste posto no momento.");
    }
}
