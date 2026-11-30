package br.com.fuelfinder.identity.application.service;

import br.com.fuelfinder.identity.application.port.in.PreparePasswordResetUseCase;
import br.com.fuelfinder.identity.application.port.in.RequestPasswordResetUseCase;
import br.com.fuelfinder.identity.application.port.out.PasswordResetEmailSender;
import br.com.fuelfinder.identity.domain.valueobject.Email;

import java.util.Objects;

/**
 * Emite o token (transacao propria) e so depois envia o
 * e-mail: o envio nunca segura uma transacao aberta.
 */
public final class RequestPasswordResetService implements RequestPasswordResetUseCase {

    private final PreparePasswordResetUseCase preparation;
    private final PasswordResetEmailSender sender;

    public RequestPasswordResetService(
            PreparePasswordResetUseCase preparation,
            PasswordResetEmailSender sender
    ) {
        this.preparation = Objects.requireNonNull(preparation);
        this.sender = Objects.requireNonNull(sender);
    }

    @Override
    public void request(Email email) {
        Objects.requireNonNull(email, "Email nao pode ser nulo.");

        preparation.prepare(email).ifPresent(sender::send);
    }
}
