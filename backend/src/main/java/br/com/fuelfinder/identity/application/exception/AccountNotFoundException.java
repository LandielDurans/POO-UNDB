package br.com.fuelfinder.identity.application.exception;

public final class AccountNotFoundException extends RuntimeException {

    public AccountNotFoundException() {
        super("Conta nao encontrada.");
    }
}
