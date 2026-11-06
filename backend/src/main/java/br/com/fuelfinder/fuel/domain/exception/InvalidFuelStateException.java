package br.com.fuelfinder.fuel.domain.exception;

/**
 * Operacao incompativel com o estado do combustivel,
 * como reativar um combustivel que ja esta disponivel.
 */
public final class InvalidFuelStateException extends RuntimeException {

    public InvalidFuelStateException(String message) {
        super(message);
    }
}
