package br.com.fuelfinder.station.domain.exception;

/**
 * Operacao incompativel com o estado atual do posto,
 * como reabrir um posto que nao esta fechado.
 */
public final class InvalidStationStateException extends RuntimeException {

    public InvalidStationStateException(String message) {
        super(message);
    }
}
