package br.com.fuelfinder.identity.application.exception;

/**
 * Token desconhecido, expirado, ja usado ou substituido
 * por um pedido mais novo. A mensagem e a mesma em todos
 * os casos.
 */
public final class InvalidPasswordResetTokenException extends RuntimeException {

    public InvalidPasswordResetTokenException() {
        super("Link de redefinicao invalido ou expirado. Peca um novo.");
    }
}
