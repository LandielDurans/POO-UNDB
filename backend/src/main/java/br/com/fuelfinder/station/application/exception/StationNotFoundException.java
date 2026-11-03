package br.com.fuelfinder.station.application.exception;

import br.com.fuelfinder.station.domain.valueobject.StationId;

public final class StationNotFoundException extends RuntimeException {

    public StationNotFoundException(StationId id) {
        super("Posto nao encontrado: " + id);
    }
}
