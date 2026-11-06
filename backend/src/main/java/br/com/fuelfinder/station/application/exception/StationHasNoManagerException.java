package br.com.fuelfinder.station.application.exception;

public final class StationHasNoManagerException extends RuntimeException {

    public StationHasNoManagerException() {
        super("Este posto nao tem gerente.");
    }
}
