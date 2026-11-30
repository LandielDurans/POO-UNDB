package br.com.fuelfinder.review.domain.model;

import br.com.fuelfinder.review.domain.enums.ModerationReason;
import br.com.fuelfinder.review.domain.enums.ReviewStatus;
import br.com.fuelfinder.review.domain.exception.InvalidReviewStateException;
import br.com.fuelfinder.review.domain.exception.ReviewEditWindowClosedException;
import br.com.fuelfinder.review.domain.exception.ReviewNotOwnedException;
import br.com.fuelfinder.review.domain.valueobject.ReviewScores;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Avaliacao de um posto por um usuario (2.34 a 2.38).
 * Publicada na hora, sem aprovacao; editavel so pelo
 * autor e so por pouco tempo; excluivel pelo autor a
 * qualquer momento; removivel pelo ADMIN.
 */
public final class Review {

    private static final int MAX_COMMENT_LENGTH = 500;
    private static final int MAX_NOTE_LENGTH = 300;

    private final UUID id;
    private final UUID stationId;
    private final UUID authorId;
    private final Instant createdAt;

    private ReviewScores scores;
    private String comment;
    private ReviewStatus status;
    private Instant updatedAt;
    private Instant deletedAt;
    private Removal removal;
    private final long version;

    private Review(
            UUID id,
            UUID stationId,
            UUID authorId,
            ReviewScores scores,
            String comment,
            ReviewStatus status,
            Instant createdAt,
            Instant updatedAt,
            Instant deletedAt,
            Removal removal,
            long version
    ) {
        this.id = Objects.requireNonNull(id, "Id nao pode ser nulo.");
        this.stationId = Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");
        this.authorId = Objects.requireNonNull(authorId, "Autor nao pode ser nulo.");
        this.scores = Objects.requireNonNull(scores, "Notas nao podem ser nulas.");
        this.comment = normalizeComment(comment);
        this.status = Objects.requireNonNull(status, "Status nao pode ser nulo.");
        this.createdAt = Objects.requireNonNull(createdAt, "Criacao nao pode ser nula.");
        this.updatedAt = Objects.requireNonNull(updatedAt, "Atualizacao nao pode ser nula.");
        this.deletedAt = deletedAt;
        this.removal = removal;
        this.version = version;
    }

    public static Review publish(
            UUID stationId,
            UUID authorId,
            ReviewScores scores,
            String comment,
            Instant publishedAt
    ) {
        return new Review(
                UUID.randomUUID(), stationId, authorId, scores, comment,
                ReviewStatus.ACTIVE, publishedAt, publishedAt, null, null, 0
        );
    }

    public static Review reconstitute(
            UUID id,
            UUID stationId,
            UUID authorId,
            ReviewScores scores,
            String comment,
            ReviewStatus status,
            Instant createdAt,
            Instant updatedAt,
            Instant deletedAt,
            Removal removal,
            long version
    ) {
        return new Review(
                id, stationId, authorId, scores, comment,
                status, createdAt, updatedAt, deletedAt, removal, version
        );
    }

    /**
     * Edicao pelo autor ate editWindow depois da
     * publicacao (2.37: 3 minutos).
     */
    public void edit(
            UUID editorId,
            ReviewScores newScores,
            String newComment,
            Instant at,
            Duration editWindow
    ) {
        requireAuthor(editorId);
        requireActive();
        Objects.requireNonNull(at, "Data nao pode ser nula.");

        if (!isEditableAt(at, editWindow)) {
            throw new ReviewEditWindowClosedException();
        }

        this.scores = Objects.requireNonNull(newScores, "Notas nao podem ser nulas.");
        this.comment = normalizeComment(newComment);
        this.updatedAt = at.isBefore(updatedAt) ? updatedAt : at;
    }

    public void deleteBy(UUID actorId, Instant at) {
        requireAuthor(actorId);
        requireActive();
        Objects.requireNonNull(at, "Data nao pode ser nula.");

        this.status = ReviewStatus.DELETED;
        this.deletedAt = at.isBefore(updatedAt) ? updatedAt : at;
        this.updatedAt = deletedAt;
    }

    /**
     * Moderacao posterior pelo ADMIN (2.38).
     */
    public void remove(UUID adminId, ModerationReason reason, String note, Instant at) {
        Objects.requireNonNull(adminId, "ADMIN nao pode ser nulo.");
        Objects.requireNonNull(reason, "Motivo e obrigatorio.");
        Objects.requireNonNull(at, "Data nao pode ser nula.");
        requireActive();

        String normalizedNote = normalize(note, MAX_NOTE_LENGTH, "Observacao");

        if (reason == ModerationReason.OTHER && normalizedNote == null) {
            throw new IllegalArgumentException("Motivo OTHER exige uma observacao.");
        }

        Instant removedAt = at.isBefore(updatedAt) ? updatedAt : at;

        this.status = ReviewStatus.REMOVED;
        this.removal = new Removal(removedAt, adminId, reason, normalizedNote);
        this.updatedAt = removedAt;
    }

    public boolean isEditableAt(Instant at, Duration editWindow) {
        return status == ReviewStatus.ACTIVE && !at.isAfter(createdAt.plus(editWindow));
    }

    public boolean isAuthoredBy(UUID userId) {
        return authorId.equals(userId);
    }

    public BigDecimal overall() {
        return scores.overall();
    }

    public UUID getId() {
        return id;
    }

    public UUID getStationId() {
        return stationId;
    }

    public UUID getAuthorId() {
        return authorId;
    }

    public ReviewScores getScores() {
        return scores;
    }

    public Optional<String> getComment() {
        return Optional.ofNullable(comment);
    }

    public ReviewStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Optional<Instant> getDeletedAt() {
        return Optional.ofNullable(deletedAt);
    }

    public Optional<Removal> getRemoval() {
        return Optional.ofNullable(removal);
    }

    public long getVersion() {
        return version;
    }

    private void requireAuthor(UUID userId) {
        if (!isAuthoredBy(userId)) {
            throw new ReviewNotOwnedException();
        }
    }

    private void requireActive() {
        if (status != ReviewStatus.ACTIVE) {
            throw new InvalidReviewStateException("Avaliacao ja foi excluida ou removida.");
        }
    }

    private static String normalizeComment(String comment) {
        return normalize(comment, MAX_COMMENT_LENGTH, "Comentario");
    }

    private static String normalize(String text, int maxLength, String field) {
        if (text == null || text.isBlank()) {
            return null;
        }

        String normalized = text.trim().replaceAll("\\s+", " ");

        if (normalized.length() > maxLength) {
            throw new IllegalArgumentException(
                    field + " deve ter no maximo " + maxLength + " caracteres."
            );
        }

        return normalized;
    }

    public record Removal(Instant at, UUID by, ModerationReason reason, String note) {

        public Removal {
            Objects.requireNonNull(at, "Data nao pode ser nula.");
            Objects.requireNonNull(by, "ADMIN nao pode ser nulo.");
            Objects.requireNonNull(reason, "Motivo nao pode ser nulo.");
        }
    }
}
