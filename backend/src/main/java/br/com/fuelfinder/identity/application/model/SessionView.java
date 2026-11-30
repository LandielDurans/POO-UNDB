package br.com.fuelfinder.identity.application.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Sessao ativa de um dispositivo ou navegador. Nao
 * guardamos IP nem dados do aparelho (2.56).
 */
public record SessionView(UUID id, Instant createdAt, Instant lastRefreshedAt, Instant expiresAt) {

    public SessionView {
        Objects.requireNonNull(id);
        Objects.requireNonNull(createdAt);
        Objects.requireNonNull(lastRefreshedAt);
        Objects.requireNonNull(expiresAt);
    }
}
