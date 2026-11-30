package br.com.fuelfinder.identity.application.exception;

/**
 * A conta nao esta no estado exigido pela operacao,
 * como bloquear uma conta ainda nao verificada.
 */
public final class InvalidAccountStateException extends RuntimeException {

    public InvalidAccountStateException(String message) {
        super(message);
    }
}
