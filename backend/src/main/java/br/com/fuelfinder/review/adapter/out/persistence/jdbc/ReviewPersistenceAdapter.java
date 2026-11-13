package br.com.fuelfinder.review.adapter.out.persistence.jdbc;

import br.com.fuelfinder.review.application.exception.ReviewModifiedException;
import br.com.fuelfinder.review.application.model.ModerationEvent;
import br.com.fuelfinder.review.application.model.RatingSummary;
import br.com.fuelfinder.review.application.port.out.ReviewRepository;
import br.com.fuelfinder.review.domain.enums.ModerationReason;
import br.com.fuelfinder.review.domain.enums.ReviewStatus;
import br.com.fuelfinder.review.domain.model.Review;
import br.com.fuelfinder.review.domain.valueobject.ReviewScores;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ReviewPersistenceAdapter implements ReviewRepository {

    private static final String COLUMNS = """
            id, station_id, author_id,
            service_score, cleanliness_score, fuel_quality_score, price_score,
            comment, status, created_at, updated_at, deleted_at,
            removed_at, removed_by, removal_reason, removal_note, version
            """;

    private static final RowMapper<Review> REVIEW = ReviewPersistenceAdapter::map;

    private final JdbcTemplate jdbc;

    public ReviewPersistenceAdapter(JdbcTemplate jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void lockAuthorStation(UUID authorId, UUID stationId) {
        // Trava de transacao do PostgreSQL: solta no commit ou rollback.
        jdbc.query(
                "SELECT pg_advisory_xact_lock(hashtextextended(?, 0))",
                rs -> {
                },
                authorId + ":" + stationId
        );
    }

    @Override
    public Optional<Instant> lastReviewAt(UUID authorId, UUID stationId) {
        Timestamp last = jdbc.queryForObject(
                "SELECT MAX(created_at) FROM review_reviews WHERE author_id = ? AND station_id = ?",
                Timestamp.class,
                authorId,
                stationId
        );

        return Optional.ofNullable(last).map(Timestamp::toInstant);
    }

    @Override
    public void insert(Review review) {
        Objects.requireNonNull(review, "Avaliacao nao pode ser nula.");
        ReviewScores scores = review.getScores();

        jdbc.update(
                """
                INSERT INTO review_reviews
                    (id, station_id, author_id,
                     service_score, cleanliness_score, fuel_quality_score, price_score,
                     overall, comment, status, created_at, updated_at, version)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)
                """,
                review.getId(),
                review.getStationId(),
                review.getAuthorId(),
                scores.service(),
                scores.cleanliness(),
                scores.fuelQuality(),
                scores.price(),
                review.overall(),
                review.getComment().orElse(null),
                review.getStatus().name(),
                Timestamp.from(review.getCreatedAt()),
                Timestamp.from(review.getUpdatedAt())
        );
    }

    @Override
    public void update(Review review) {
        Objects.requireNonNull(review, "Avaliacao nao pode ser nula.");
        ReviewScores scores = review.getScores();
        Optional<Review.Removal> removal = review.getRemoval();

        int updated = jdbc.update(
                """
                UPDATE review_reviews
                SET service_score = ?, cleanliness_score = ?, fuel_quality_score = ?,
                    price_score = ?, overall = ?, comment = ?, status = ?,
                    updated_at = ?, deleted_at = ?,
                    removed_at = ?, removed_by = ?, removal_reason = ?, removal_note = ?,
                    version = version + 1
                WHERE id = ? AND version = ?
                """,
                scores.service(),
                scores.cleanliness(),
                scores.fuelQuality(),
                scores.price(),
                review.overall(),
                review.getComment().orElse(null),
                review.getStatus().name(),
                Timestamp.from(review.getUpdatedAt()),
                review.getDeletedAt().map(Timestamp::from).orElse(null),
                removal.map(value -> Timestamp.from(value.at())).orElse(null),
                removal.map(Review.Removal::by).orElse(null),
                removal.map(value -> value.reason().name()).orElse(null),
                removal.map(Review.Removal::note).orElse(null),
                review.getId(),
                review.getVersion()
        );

        if (updated != 1) {
            throw new ReviewModifiedException();
        }
    }

    @Override
    public void recordModeration(ModerationEvent event) {
        jdbc.update(
                """
                INSERT INTO review_moderation_events
                    (id, review_id, action, actor_id, reason, note, occurred_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                event.reviewId(),
                event.action(),
                event.actorId(),
                event.reason().name(),
                event.note(),
                Timestamp.from(event.occurredAt())
        );
    }

    @Override
    public Optional<Review> findById(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM review_reviews WHERE id = ?", REVIEW, id)
                .stream().findFirst();
    }

    @Override
    public List<Review> findActive(UUID stationId, int offset, int limit) {
        return jdbc.query(
                "SELECT " + COLUMNS + " FROM review_reviews"
                        + " WHERE station_id = ? AND status = 'ACTIVE'"
                        + " ORDER BY created_at DESC, id LIMIT ? OFFSET ?",
                REVIEW,
                stationId,
                limit,
                offset
        );
    }

    @Override
    public long countActive(UUID stationId) {
        Long total = jdbc.queryForObject(
                "SELECT COUNT(*) FROM review_reviews WHERE station_id = ? AND status = 'ACTIVE'",
                Long.class,
                stationId
        );

        return total == null ? 0 : total;
    }

    @Override
    public RatingSummary summary(UUID stationId) {
        return jdbc.queryForObject(
                """
                SELECT COUNT(*) AS total,
                       ROUND(AVG(overall), 2) AS overall,
                       ROUND(AVG(service_score), 2) AS service,
                       ROUND(AVG(cleanliness_score), 2) AS cleanliness,
                       ROUND(AVG(fuel_quality_score), 2) AS fuel_quality,
                       ROUND(AVG(price_score), 2) AS price
                FROM review_reviews
                WHERE station_id = ? AND status = 'ACTIVE'
                """,
                (rs, rowNum) -> new RatingSummary(
                        rs.getLong("total"),
                        rs.getBigDecimal("overall"),
                        rs.getBigDecimal("service"),
                        rs.getBigDecimal("cleanliness"),
                        rs.getBigDecimal("fuel_quality"),
                        rs.getBigDecimal("price")
                ),
                stationId
        );
    }

    @Override
    public Map<UUID, BigDecimal> averagesOf(Collection<UUID> stationIds) {
        String placeholders = String.join(", ", Collections.nCopies(stationIds.size(), "?"));
        Map<UUID, BigDecimal> averages = new HashMap<>();

        jdbc.query(
                "SELECT station_id, ROUND(AVG(overall), 2) AS average FROM review_reviews"
                        + " WHERE status = 'ACTIVE' AND station_id IN (" + placeholders + ")"
                        + " GROUP BY station_id",
                rs -> {
                    averages.put(rs.getObject("station_id", UUID.class), rs.getBigDecimal("average"));
                },
                new ArrayList<>(stationIds).toArray()
        );

        return averages;
    }

    private static Review map(ResultSet rs, int rowNum) throws SQLException {
        Timestamp deletedAt = rs.getTimestamp("deleted_at");
        Timestamp removedAt = rs.getTimestamp("removed_at");

        return Review.reconstitute(
                rs.getObject("id", UUID.class),
                rs.getObject("station_id", UUID.class),
                rs.getObject("author_id", UUID.class),
                new ReviewScores(
                        rs.getInt("service_score"),
                        rs.getInt("cleanliness_score"),
                        rs.getInt("fuel_quality_score"),
                        rs.getInt("price_score")
                ),
                rs.getString("comment"),
                ReviewStatus.valueOf(rs.getString("status")),
                rs.getTimestamp("created_at").toInstant(),
                rs.getTimestamp("updated_at").toInstant(),
                deletedAt == null ? null : deletedAt.toInstant(),
                removedAt == null
                        ? null
                        : new Review.Removal(
                                removedAt.toInstant(),
                                rs.getObject("removed_by", UUID.class),
                                ModerationReason.valueOf(rs.getString("removal_reason")),
                                rs.getString("removal_note")
                        ),
                rs.getLong("version")
        );
    }
}
