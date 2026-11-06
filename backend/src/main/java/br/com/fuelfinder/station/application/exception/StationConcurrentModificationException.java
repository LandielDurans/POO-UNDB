package br.com.fuelfinder.station.application.exception;

public final class StationConcurrentModificationException extends RuntimeException {

    public StationConcurrentModificationException() {
        super("O posto foi alterado por outra operacao. Recarregue e tente de novo.");
    }
}
