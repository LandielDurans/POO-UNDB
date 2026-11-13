package br.com.fuelfinder.review.application.exception;

public final class ReviewNotFoundException extends RuntimeException {

    public ReviewNotFoundException() {
        super("Avaliacao nao encontrada.");
    }
}
