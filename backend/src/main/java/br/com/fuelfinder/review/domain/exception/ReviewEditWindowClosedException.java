package br.com.fuelfinder.review.domain.exception;

/**
 * Passou o prazo de edicao (2.37); a exclusao continua
 * permitida.
 */
public final class ReviewEditWindowClosedException extends RuntimeException {

    public ReviewEditWindowClosedException() {
        super("O prazo para editar esta avaliacao terminou. Ela ainda pode ser excluida.");
    }
}
