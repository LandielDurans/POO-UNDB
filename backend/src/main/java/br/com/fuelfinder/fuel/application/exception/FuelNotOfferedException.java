package br.com.fuelfinder.fuel.application.exception;

public final class FuelNotOfferedException extends RuntimeException {

    public FuelNotOfferedException() {
        super("O posto nao tem preco publicado para este combustivel.");
    }
}
