package br.com.fuelfinder.station.adapter.out.persistence.jdbc;

import br.com.fuelfinder.station.application.exception.CnpjAlreadyRegisteredException;
import br.com.fuelfinder.station.application.exception.StationConcurrentModificationException;
import br.com.fuelfinder.station.application.model.StationAuditEntry;
import br.com.fuelfinder.station.application.port.out.StationRepository;
import br.com.fuelfinder.station.domain.enums.InactivationReason;
import br.com.fuelfinder.station.domain.enums.StationStatus;
import br.com.fuelfinder.station.domain.model.Station;
import br.com.fuelfinder.station.domain.valueobject.Cnpj;
import br.com.fuelfinder.station.domain.valueobject.GeoPoint;
import br.com.fuelfinder.station.domain.valueobject.OpeningHours;
import br.com.fuelfinder.station.domain.valueobject.StationAddress;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
public class StationPersistenceAdapter implements StationRepository {

    private static final String COLUMNS = """
            id, name, cnpj, brand, street, city, state,
            ST_Y(location::geometry) AS latitude,
            ST_X(location::geometry) AS longitude,
            always_open, opens_at, closes_at,
            status, closed_since, closure_reason,
            inactivated_at, inactivation_reason, inactivation_note,
            created_at, updated_at, version
            """;

    // Nome, endereco ou cidade, sem acentos nem caixa.
    private static final String TEXT_FILTER = """
            (unaccent(lower(name)) LIKE unaccent(lower(?)) ESCAPE '\\'
             OR unaccent(lower(street)) LIKE unaccent(lower(?)) ESCAPE '\\'
             OR unaccent(lower(city)) LIKE unaccent(lower(?)) ESCAPE '\\')
            """;

    private static final RowMapper<Station> STATION = StationPersistenceAdapter::map;

    private final JdbcTemplate jdbc;

    public StationPersistenceAdapter(JdbcTemplate jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    @Transactional
    public void insert(Station station, StationAuditEntry audit) {
        Objects.requireNonNull(station, "Posto nao pode ser nulo.");

        try {
            jdbc.update(
                    """
                    INSERT INTO station_stations
                        (id, name, cnpj, brand, street, city, state, location,
                         always_open, opens_at, closes_at,
                         status, closed_since, closure_reason,
                         inactivated_at, inactivation_reason, inactivation_note,
                         created_at, updated_at, version)
                    VALUES (?, ?, ?, ?, ?, ?, ?,
                            ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography,
                            ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)
                    """,
                    station.getId().value(),
                    station.getName(),
                    station.getCnpj().value(),
                    station.getBrand().orElse(null),
                    station.getAddress().street(),
                    station.getAddress().city(),
                    station.getAddress().state(),
                    station.getLocation().longitude(),
                    station.getLocation().latitude(),
                    station.getOpeningHours().alwaysOpen(),
                    station.getOpeningHours().opensAt(),
                    station.getOpeningHours().closesAt(),
                    station.getStatus().name(),
                    closedSince(station),
                    closureReason(station),
                    inactivatedAt(station),
                    inactivationReason(station),
                    inactivationNote(station),
                    Timestamp.from(station.getCreatedAt()),
                    Timestamp.from(station.getUpdatedAt())
            );
        } catch (DuplicateKeyException duplicate) {
            throw new CnpjAlreadyRegisteredException();
        }

        record(audit);
    }

    @Override
    @Transactional
    public void update(Station station, StationAuditEntry audit) {
        Objects.requireNonNull(station, "Posto nao pode ser nulo.");

        int updated;

        try {
            updated = jdbc.update(
                    """
                    UPDATE station_stations
                    SET name = ?, cnpj = ?, brand = ?,
                        street = ?, city = ?, state = ?,
                        location = ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography,
                        always_open = ?, opens_at = ?, closes_at = ?,
                        status = ?, closed_since = ?, closure_reason = ?,
                        inactivated_at = ?, inactivation_reason = ?,
                        inactivation_note = ?,
                        updated_at = ?,
                        version = version + 1
                    WHERE id = ?
                      AND version = ?
                    """,
                    station.getName(),
                    station.getCnpj().value(),
                    station.getBrand().orElse(null),
                    station.getAddress().street(),
                    station.getAddress().city(),
                    station.getAddress().state(),
                    station.getLocation().longitude(),
                    station.getLocation().latitude(),
                    station.getOpeningHours().alwaysOpen(),
                    station.getOpeningHours().opensAt(),
                    station.getOpeningHours().closesAt(),
                    station.getStatus().name(),
                    closedSince(station),
                    closureReason(station),
                    inactivatedAt(station),
                    inactivationReason(station),
                    inactivationNote(station),
                    Timestamp.from(station.getUpdatedAt()),
                    station.getId().value(),
                    station.getVersion()
            );
        } catch (DuplicateKeyException duplicate) {
            throw new CnpjAlreadyRegisteredException();
        }

        // Versao diferente: outra operacao alterou o posto
        // entre a leitura e esta gravacao.
        if (updated != 1) {
            throw new StationConcurrentModificationException();
        }

        record(audit);
    }

    @Override
    public Optional<Station> findById(StationId id) {
        Objects.requireNonNull(id, "Id nao pode ser nulo.");

        return jdbc.query(
                "SELECT " + COLUMNS + " FROM station_stations WHERE id = ?",
                STATION,
                id.value()
        ).stream().findFirst();
    }

    @Override
    public boolean existsActiveWithCnpj(Cnpj cnpj, StationId excluding) {
        Objects.requireNonNull(cnpj, "CNPJ nao pode ser nulo.");

        UUID excludedId = excluding == null
                ? new UUID(0, 0)
                : excluding.value();

        return Boolean.TRUE.equals(jdbc.queryForObject(
                """
                SELECT EXISTS (
                    SELECT 1 FROM station_stations
                    WHERE cnpj = ? AND status = 'ACTIVE' AND id <> ?
                )
                """,
                Boolean.class,
                cnpj.value(),
                excludedId
        ));
    }

    @Override
    public List<Station> search(
            String text,
            boolean includeInactive,
            int offset,
            int limit
    ) {
        List<Object> args = new ArrayList<>();
        String where = where(text, includeInactive, args);

        args.add(limit);
        args.add(offset);

        return jdbc.query(
                "SELECT " + COLUMNS + " FROM station_stations" + where
                        + " ORDER BY lower(name), id LIMIT ? OFFSET ?",
                STATION,
                args.toArray()
        );
    }

    @Override
    public long count(String text, boolean includeInactive) {
        List<Object> args = new ArrayList<>();
        String where = where(text, includeInactive, args);

        Long total = jdbc.queryForObject(
                "SELECT COUNT(*) FROM station_stations" + where,
                Long.class,
                args.toArray()
        );

        return total == null ? 0 : total;
    }

    @Override
    public List<StationDistance> findNearby(
            GeoPoint origin,
            double radiusMeters,
            int limit
    ) {
        Objects.requireNonNull(origin, "Origem nao pode ser nula.");

        // ST_DWithin usa o indice GIST; a distancia e
        // geodesica, em metros.
        return jdbc.query(
                "SELECT " + COLUMNS + """
                        , ST_Distance(location, origin.point) AS distance_meters
                        FROM station_stations,
                             (SELECT ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography
                                     AS point) AS origin
                        WHERE status = 'ACTIVE'
                          AND ST_DWithin(location, origin.point, ?)
                        ORDER BY distance_meters, id
                        LIMIT ?
                        """,
                (rs, rowNum) -> new StationDistance(
                        map(rs, rowNum),
                        rs.getDouble("distance_meters")
                ),
                origin.longitude(),
                origin.latitude(),
                radiusMeters,
                limit
        );
    }

    @Override
    public List<StationId> findActiveIdsInCity(String city, String state) {
        return jdbc.query(
                """
                SELECT id FROM station_stations
                WHERE status = 'ACTIVE'
                  AND state = ?
                  AND unaccent(lower(city)) = unaccent(lower(?))
                """,
                (rs, rowNum) -> StationId.from(rs.getObject("id", UUID.class)),
                state,
                city
        );
    }

    @Override
    public List<StationAuditEntry> findAudit(StationId id, int offset, int limit) {
        Objects.requireNonNull(id, "Id nao pode ser nulo.");

        return jdbc.query(
                """
                SELECT station_id, action, actor_id, details, occurred_at
                FROM station_audit_events
                WHERE station_id = ?
                ORDER BY occurred_at DESC, id
                LIMIT ? OFFSET ?
                """,
                (rs, rowNum) -> new StationAuditEntry(
                        StationId.from(rs.getObject("station_id", UUID.class)),
                        StationAuditEntry.Action.valueOf(rs.getString("action")),
                        rs.getObject("actor_id", UUID.class),
                        rs.getString("details"),
                        rs.getTimestamp("occurred_at").toInstant()
                ),
                id.value(),
                limit,
                offset
        );
    }

    private void record(StationAuditEntry audit) {
        Objects.requireNonNull(audit, "Auditoria nao pode ser nula.");

        jdbc.update(
                """
                INSERT INTO station_audit_events
                    (id, station_id, action, actor_id, details, occurred_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                audit.stationId().value(),
                audit.action().name(),
                audit.actorId(),
                audit.details(),
                Timestamp.from(audit.occurredAt())
        );
    }

    private static String where(
            String text,
            boolean includeInactive,
            List<Object> args
    ) {
        List<String> conditions = new ArrayList<>();

        if (!includeInactive) {
            conditions.add("status = 'ACTIVE'");
        }

        if (text != null) {
            String pattern = "%" + escapeLike(text) + "%";
            conditions.add(TEXT_FILTER);
            args.add(pattern);
            args.add(pattern);
            args.add(pattern);
        }

        return conditions.isEmpty()
                ? ""
                : " WHERE " + String.join(" AND ", conditions);
    }

    // O texto do usuario e literal: % e _ nao sao curingas.
    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private static Station map(ResultSet rs, int rowNum) throws SQLException {
        OpeningHours hours = rs.getBoolean("always_open")
                ? OpeningHours.twentyFourHours()
                : OpeningHours.between(
                        rs.getObject("opens_at", LocalTime.class),
                        rs.getObject("closes_at", LocalTime.class)
                );

        Timestamp closedSince = rs.getTimestamp("closed_since");
        Timestamp inactivatedAt = rs.getTimestamp("inactivated_at");

        return Station.reconstitute(
                StationId.from(rs.getObject("id", UUID.class)),
                rs.getString("name"),
                Cnpj.of(rs.getString("cnpj")),
                rs.getString("brand"),
                new StationAddress(
                        rs.getString("street"),
                        rs.getString("city"),
                        rs.getString("state")
                ),
                new GeoPoint(rs.getDouble("latitude"), rs.getDouble("longitude")),
                hours,
                StationStatus.valueOf(rs.getString("status")),
                closedSince == null
                        ? null
                        : new Station.TemporaryClosure(
                                closedSince.toInstant(),
                                rs.getString("closure_reason")
                        ),
                inactivatedAt == null
                        ? null
                        : new Station.Inactivation(
                                inactivatedAt.toInstant(),
                                InactivationReason.valueOf(
                                        rs.getString("inactivation_reason")
                                ),
                                rs.getString("inactivation_note")
                        ),
                rs.getTimestamp("created_at").toInstant(),
                rs.getTimestamp("updated_at").toInstant(),
                rs.getLong("version")
        );
    }

    private static Timestamp closedSince(Station station) {
        return station.getTemporaryClosure()
                .map(closure -> Timestamp.from(closure.since()))
                .orElse(null);
    }

    private static String closureReason(Station station) {
        return station.getTemporaryClosure()
                .map(Station.TemporaryClosure::reason)
                .orElse(null);
    }

    private static Timestamp inactivatedAt(Station station) {
        return station.getInactivation()
                .map(inactivation -> Timestamp.from(inactivation.at()))
                .orElse(null);
    }

    private static String inactivationReason(Station station) {
        return station.getInactivation()
                .map(inactivation -> inactivation.reason().name())
                .orElse(null);
    }

    private static String inactivationNote(Station station) {
        return station.getInactivation()
                .map(Station.Inactivation::note)
                .orElse(null);
    }
}
