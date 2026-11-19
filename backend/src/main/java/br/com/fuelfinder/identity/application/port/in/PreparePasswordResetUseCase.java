package br.com.fuelfinder.identity.application.port.in;

import br.com.fuelfinder.identity.application.model.PasswordResetEmail;
import br.com.fuelfinder.identity.domain.valueobject.Email;

import java.util.Optional;

/**
 * Emite o token de redefinicao, sem enviar nada. Vazio
 * quando nao ha conta ativa com senha para o e-mail, ou
 * quando o ultimo pedido e recente demais.
 */
public interface PreparePasswordResetUseCase {

    Optional<PasswordResetEmail> prepare(Email email);
}
