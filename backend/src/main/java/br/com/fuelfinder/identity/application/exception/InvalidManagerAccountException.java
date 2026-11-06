package br.com.fuelfinder.identity.application.exception;

/**
 * Conta que nao pode ser gerente: nao ativa ou com
 * papel administrativo.
 */
public final class InvalidManagerAccountException
        extends RuntimeException {

    public InvalidManagerAccountException() {
        super("A conta precisa estar ativa e nao pode ser administrativa.");
    }
}
