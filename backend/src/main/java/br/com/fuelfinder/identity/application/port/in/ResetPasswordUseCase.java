package br.com.fuelfinder.identity.application.port.in;

/**
 * Define a nova senha com o token recebido por e-mail.
 * Encerra todas as sessoes da conta.
 *
 * @throws br.com.fuelfinder.identity.application.exception.InvalidPasswordResetTokenException
 * @throws IllegalArgumentException senha fora da politica
 */
public interface ResetPasswordUseCase {

    void reset(String token, String newPassword);
}
