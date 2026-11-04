package br.com.fuelfinder.station.application.exception;

public final class CnpjAlreadyRegisteredException extends RuntimeException {

    public CnpjAlreadyRegisteredException() {
        super("Ja existe um posto ativo com este CNPJ.");
    }
}
