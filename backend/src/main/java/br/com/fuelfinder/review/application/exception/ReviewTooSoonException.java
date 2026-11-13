package br.com.fuelfinder.review.application.exception;

import java.time.Instant;
import java.util.Objects;

/**
 * Nova avaliacao do mesmo posto antes do intervalo
 * minimo (2.34: 7 dias).
 */
public final class ReviewTooSoonException extends RuntimeException {

    private final Instant nextAllowedAt;

    public ReviewTooSoonException(Instant nextAllowedAt) {
        super("Voce ja avaliou este posto recentemente.");
        this.nextAllowedAt = Objects.requireNonNull(nextAllowedAt);
    }

    public Instant nextAllowedAt() {
        return nextAllowedAt;
    }
}
