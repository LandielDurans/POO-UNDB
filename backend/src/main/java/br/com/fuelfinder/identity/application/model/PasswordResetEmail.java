package br.com.fuelfinder.identity.application.model;

import br.com.fuelfinder.identity.domain.valueobject.Email;

import java.time.Instant;
import java.util.Objects;

/**
 * E-mail de redefinicao de senha pronto para envio. O
 * token bruto so existe aqui e no corpo da mensagem.
 */
public record PasswordResetEmail(Email recipient, String name, String token, Instant expiresAt) {

    public PasswordResetEmail {
        Objects.requireNonNull(recipient, "Destinatario nao pode ser nulo.");
        Objects.requireNonNull(name, "Nome nao pode ser nulo.");
        Objects.requireNonNull(token, "Token nao pode ser nulo.");
        Objects.requireNonNull(expiresAt, "Expiracao nao pode ser nula.");

        if (token.isBlank()) {
            throw new IllegalArgumentException("Token nao pode estar vazio.");
        }
    }

    // Nunca expor o token em logs.
    @Override
    public String toString() {
        return "PasswordResetEmail[REDACTED]";
    }
}
