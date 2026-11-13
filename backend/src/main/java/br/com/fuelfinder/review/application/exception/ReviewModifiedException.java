package br.com.fuelfinder.review.application.exception;

public final class ReviewModifiedException extends RuntimeException {

    public ReviewModifiedException() {
        super("A avaliacao foi alterada por outra operacao. Recarregue e tente de novo.");
    }
}
