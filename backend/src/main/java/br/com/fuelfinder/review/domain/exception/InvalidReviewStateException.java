package br.com.fuelfinder.review.domain.exception;

public final class InvalidReviewStateException extends RuntimeException {

    public InvalidReviewStateException(String message) {
        super(message);
    }
}
