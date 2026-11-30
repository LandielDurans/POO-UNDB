package br.com.fuelfinder.review.domain.exception;

/**
 * So o autor altera ou exclui a propria avaliacao (2.37).
 */
public final class ReviewNotOwnedException extends RuntimeException {

    public ReviewNotOwnedException() {
        super("Esta avaliacao pertence a outro usuario.");
    }
}
