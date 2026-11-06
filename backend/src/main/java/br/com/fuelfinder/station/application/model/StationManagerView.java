package br.com.fuelfinder.station.application.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Gerente atual de um posto, visivel so para o ADMIN:
 * a identidade do gerente nao e publica (2.7).
 */
public record StationManagerView(UUID userId, String name, String email, Instant since) {

    public StationManagerView {
        Objects.requireNonNull(userId, "Gerente nao pode ser nulo.");
        Objects.requireNonNull(name, "Nome nao pode ser nulo.");
        Objects.requireNonNull(email, "E-mail nao pode ser nulo.");
        Objects.requireNonNull(since, "Inicio nao pode ser nulo.");
    }
}
