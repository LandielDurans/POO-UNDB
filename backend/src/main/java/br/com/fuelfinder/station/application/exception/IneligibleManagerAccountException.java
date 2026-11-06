package br.com.fuelfinder.station.application.exception;

/**
 * Conta que nao pode ser gerente: nao ativa ou administrativa.
 */
public final class IneligibleManagerAccountException extends RuntimeException {

    public IneligibleManagerAccountException() {
        super("A conta precisa estar ativa e nao pode ser administrativa.");
    }
}
