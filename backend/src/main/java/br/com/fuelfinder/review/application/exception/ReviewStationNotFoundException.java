package br.com.fuelfinder.review.application.exception;

public final class ReviewStationNotFoundException extends RuntimeException {

    public ReviewStationNotFoundException() {
        super("Posto nao encontrado ou inativo.");
    }
}
