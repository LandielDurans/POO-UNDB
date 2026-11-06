package br.com.fuelfinder.station.application.exception;

/**
 * No MVP, cada gerente administra uma unica unidade (2.7).
 */
public final class UserAlreadyManagesStationException extends RuntimeException {

    public UserAlreadyManagesStationException() {
        super("Esta conta ja e gerente de um posto.");
    }
}
