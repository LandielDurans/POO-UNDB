package br.com.fuelfinder.identity.application.exception;

public final class SessionNotFoundException extends RuntimeException {

    public SessionNotFoundException() {
        super("Sessao ativa nao encontrada.");
    }
}
