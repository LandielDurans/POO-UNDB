package br.com.fuelfinder.identity.application.exception;

public final class ManagerAccountNotFoundException
        extends RuntimeException {

    public ManagerAccountNotFoundException() {
        super("Nenhuma conta com este e-mail.");
    }
}
