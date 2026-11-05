package br.com.fuelfinder.navigation.application.exception;

public final class DestinationNotFoundException extends RuntimeException {

    public DestinationNotFoundException() {
        super("Posto nao encontrado ou inativo.");
    }
}
