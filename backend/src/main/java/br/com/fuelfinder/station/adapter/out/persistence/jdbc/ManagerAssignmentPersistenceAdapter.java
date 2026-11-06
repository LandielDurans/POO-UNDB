package br.com.fuelfinder.station.adapter.out.persistence.jdbc;

import br.com.fuelfinder.station.application.exception.StationConcurrentModificationException;
import br.com.fuelfinder.station.application.exception.UserAlreadyManagesStationException;
import br.com.fuelfinder.station.application.model.StationAuditEntry;
import br.com.fuelfinder.station.application.port.out.ManagerAssignmentRepository;
import br.com.fuelfinder.station.domain.enums.ManagerEndReason;
import br.com.fuelfinder.station.domain.model.ManagerAssignment;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ManagerAssignmentPersistenceAdapter implements ManagerAssignmentRepository {

    private static final String COLUMNS = """
            id, station_id, user_id, assigned_at, assigned_by,
            ended_at, ended_by, end_reason, end_note
            """;

    private static final String ACTIVE_USER_INDEX = "uk_station_managers_active_user";

    private static final RowMapper<ManagerAssignment> ASSIGNMENT =
            ManagerAssignmentPersistenceAdapter::map;

    private final JdbcTemplate jdbc;

    public ManagerAssignmentPersistenceAdapter(JdbcTemplate jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public Optional<ManagerAssignment> findActiveByStation(StationId stationId) {
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");

        return jdbc.query(
                "SELECT " + COLUMNS + " FROM station_managers"
                        + " WHERE station_id = ? AND ended_at IS NULL",
                ASSIGNMENT,
                stationId.value()
        ).stream().findFirst();
    }

    @Override
    public Optional<ManagerAssignment> findActiveByUser(UUID userId) {
        Objects.requireNonNull(userId, "Gerente nao pode ser nulo.");

        return jdbc.query(
                "SELECT " + COLUMNS + " FROM station_managers"
                        + " WHERE user_id = ? AND ended_at IS NULL",
                ASSIGNMENT,
                userId
        ).stream().findFirst();
    }

    @Override
    public void insert(ManagerAssignment assignment) {
        Objects.requireNonNull(assignment, "Vinculo nao pode ser nulo.");

        try {
            jdbc.update(
                    """
                    INSERT INTO station_managers
                        (id, station_id, user_id, assigned_at, assigned_by)
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    assignment.getId(),
                    assignment.getStationId().value(),
                    assignment.getUserId(),
                    Timestamp.from(assignment.getAssignedAt()),
                    assignment.getAssignedBy()
            );
        } catch (DuplicateKeyException duplicate) {
            // Os indices unicos parciais seguram a corrida
            // entre dois vinculos ao mesmo tempo.
            if (String.valueOf(duplicate.getMessage()).contains(ACTIVE_USER_INDEX)) {
                throw new UserAlreadyManagesStationException();
            }

            throw new StationConcurrentModificationException();
        }
    }

    @Override
    public void end(ManagerAssignment assignment) {
        Objects.requireNonNull(assignment, "Vinculo nao pode ser nulo.");

        ManagerAssignment.Ending ending = assignment.getEnding()
                .orElseThrow(() -> new IllegalArgumentException("Vinculo ainda ativo."));

        int updated = jdbc.update(
                """
                UPDATE station_managers
                SET ended_at = ?, ended_by = ?, end_reason = ?, end_note = ?
                WHERE id = ?
                  AND ended_at IS NULL
                """,
                Timestamp.from(ending.at()),
                ending.by(),
                ending.reason().name(),
                ending.note(),
                assignment.getId()
        );

        if (updated != 1) {
            throw new StationConcurrentModificationException();
        }
    }

    @Override
    public void audit(StationAuditEntry entry) {
        Objects.requireNonNull(entry, "Auditoria nao pode ser nula.");

        jdbc.update(
                """
                INSERT INTO station_audit_events
                    (id, station_id, action, actor_id, details, occurred_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                entry.stationId().value(),
                entry.action().name(),
                entry.actorId(),
                entry.details(),
                Timestamp.from(entry.occurredAt())
        );
    }

    private static ManagerAssignment map(ResultSet rs, int rowNum) throws SQLException {
        Timestamp endedAt = rs.getTimestamp("ended_at");

        return ManagerAssignment.reconstitute(
                rs.getObject("id", UUID.class),
                StationId.from(rs.getObject("station_id", UUID.class)),
                rs.getObject("user_id", UUID.class),
                rs.getTimestamp("assigned_at").toInstant(),
                rs.getObject("assigned_by", UUID.class),
                endedAt == null
                        ? null
                        : new ManagerAssignment.Ending(
                                endedAt.toInstant(),
                                rs.getObject("ended_by", UUID.class),
                                ManagerEndReason.valueOf(rs.getString("end_reason")),
                                rs.getString("end_note")
                        )
        );
    }
}
