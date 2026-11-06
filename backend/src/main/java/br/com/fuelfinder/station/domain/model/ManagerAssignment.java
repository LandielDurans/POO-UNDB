package br.com.fuelfinder.station.domain.model;

import br.com.fuelfinder.station.domain.enums.ManagerEndReason;
import br.com.fuelfinder.station.domain.exception.InvalidStationStateException;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Periodo em que uma conta e a gerente responsavel por
 * um posto (2.7). Encerrado, continua no historico.
 */
public final class ManagerAssignment {

    private static final int MAX_NOTE_LENGTH = 300;

    private final UUID id;
    private final StationId stationId;
    private final UUID userId;
    private final Instant assignedAt;
    private final UUID assignedBy;

    private Ending ending;

    private ManagerAssignment(
            UUID id,
            StationId stationId,
            UUID userId,
            Instant assignedAt,
            UUID assignedBy,
            Ending ending
    ) {
        this.id = Objects.requireNonNull(id, "Id nao pode ser nulo.");
        this.stationId = Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");
        this.userId = Objects.requireNonNull(userId, "Gerente nao pode ser nulo.");
        this.assignedAt = Objects.requireNonNull(assignedAt, "Inicio nao pode ser nulo.");
        this.assignedBy = Objects.requireNonNull(assignedBy, "Responsavel nao pode ser nulo.");
        this.ending = ending;

        if (ending != null && ending.at().isBefore(assignedAt)) {
            throw new IllegalArgumentException("Fim nao pode ser anterior ao inicio.");
        }
    }

    public static ManagerAssignment assign(
            StationId stationId,
            UUID userId,
            UUID assignedBy,
            Instant assignedAt
    ) {
        return new ManagerAssignment(
                UUID.randomUUID(),
                stationId,
                userId,
                assignedAt,
                assignedBy,
                null
        );
    }

    public static ManagerAssignment reconstitute(
            UUID id,
            StationId stationId,
            UUID userId,
            Instant assignedAt,
            UUID assignedBy,
            Ending ending
    ) {
        return new ManagerAssignment(id, stationId, userId, assignedAt, assignedBy, ending);
    }

    public void end(ManagerEndReason reason, String note, UUID endedBy, Instant endedAt) {
        Objects.requireNonNull(reason, "Motivo da saida e obrigatorio.");
        Objects.requireNonNull(endedBy, "Responsavel nao pode ser nulo.");
        Objects.requireNonNull(endedAt, "Data nao pode ser nula.");

        if (ending != null) {
            throw new InvalidStationStateException("Vinculo do gerente ja foi encerrado.");
        }

        String normalizedNote = normalizeNote(note);

        if (reason == ManagerEndReason.OTHER && normalizedNote == null) {
            throw new IllegalArgumentException("Motivo OTHER exige uma observacao.");
        }

        // O relogio pode ficar atras do inicio por milissegundos.
        Instant at = endedAt.isBefore(assignedAt) ? assignedAt : endedAt;

        this.ending = new Ending(at, endedBy, reason, normalizedNote);
    }

    public boolean isActive() {
        return ending == null;
    }

    public UUID getId() {
        return id;
    }

    public StationId getStationId() {
        return stationId;
    }

    public UUID getUserId() {
        return userId;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }

    public UUID getAssignedBy() {
        return assignedBy;
    }

    public Optional<Ending> getEnding() {
        return Optional.ofNullable(ending);
    }

    private static String normalizeNote(String note) {
        if (note == null || note.isBlank()) {
            return null;
        }

        String normalized = note.trim().replaceAll("\\s+", " ");

        if (normalized.length() > MAX_NOTE_LENGTH) {
            throw new IllegalArgumentException(
                    "Observacao deve ter no maximo " + MAX_NOTE_LENGTH + " caracteres."
            );
        }

        return normalized;
    }

    public record Ending(Instant at, UUID by, ManagerEndReason reason, String note) {

        public Ending {
            Objects.requireNonNull(at, "Data nao pode ser nula.");
            Objects.requireNonNull(by, "Responsavel nao pode ser nulo.");
            Objects.requireNonNull(reason, "Motivo nao pode ser nulo.");
        }
    }
}
