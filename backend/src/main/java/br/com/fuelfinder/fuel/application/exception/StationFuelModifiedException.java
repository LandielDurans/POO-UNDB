package br.com.fuelfinder.fuel.application.exception;

public final class StationFuelModifiedException extends RuntimeException {

    public StationFuelModifiedException() {
        super("O combustivel foi alterado por outra operacao. Recarregue e tente de novo.");
    }
}
