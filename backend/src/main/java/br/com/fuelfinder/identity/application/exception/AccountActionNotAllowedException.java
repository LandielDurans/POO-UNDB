package br.com.fuelfinder.identity.application.exception;

/**
 * O ator nao pode alterar esta conta: a propria, um
 * ADMIN sem ser SUPER_ADMIN, ou o SUPER_ADMIN.
 */
public final class AccountActionNotAllowedException extends RuntimeException {

    public AccountActionNotAllowedException() {
        super("Seu perfil nao permite alterar esta conta.");
    }
}
