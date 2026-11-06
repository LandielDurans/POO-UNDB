package br.com.fuelfinder.station.application.exception;

public final class NotAStationManagerException extends RuntimeException {

    public NotAStationManagerException() {
        super("Sua conta nao e gerente de nenhum posto ativo.");
    }
}
