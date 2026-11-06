package br.com.fuelfinder.station.application.exception;

public final class UnknownManagerAccountException extends RuntimeException {

    public UnknownManagerAccountException() {
        super("Nenhuma conta com este e-mail.");
    }
}
