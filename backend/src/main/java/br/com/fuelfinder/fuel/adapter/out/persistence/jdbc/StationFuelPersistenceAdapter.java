package br.com.fuelfinder.fuel.adapter.out.persistence.jdbc;

import br.com.fuelfinder.fuel.application.exception.StationFuelModifiedException;
import br.com.fuelfinder.fuel.application.model.FuelAuditEntry;
import br.com.fuelfinder.fuel.application.model.PriceChange;
import br.com.fuelfinder.fuel.application.plausibility.ReferencePrice;
import br.com.fuelfinder.fuel.application.plausibility.ReferenceSource;
import br.com.fuelfinder.fuel.application.port.out.PriceStatistics;
import br.com.fuelfinder.fuel.application.port.out.StationFuelRepository;
import br.com.fuelfinder.fuel.domain.enums.FuelType;
import br.com.fuelfinder.fuel.domain.enums.OperationalReason;
import br.com.fuelfinder.fuel.domain.model.StationFuel;
import br.com.fuelfinder.fuel.domain.valueobject.Justification;
import br.com.fuelfinder.fuel.domain.valueobject.PricePerLiter;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Repository
public class StationFuelPersistenceAdapter implements StationFuelRepository, PriceStatistics {

    private static final String FUEL_COLUMNS = """
            station_id, fuel, price, price_updated_at, available,
            unavailable_since, unavailable_reason, unavailable_note, version
            """;

    private static final String HISTORY_COLUMNS = """
            station_id, fuel, previous_price, new_price, changed_by, changed_at,
            justification, justification_note, outlier_confirmed,
            reference_price, reference_source
            """;

    private static final RowMapper<StationFuel> FUEL = StationFuelPersistenceAdapter::mapFuel;
    private static final RowMapper<PriceChange> CHANGE = StationFuelPersistenceAdapter::mapChange;

    private final JdbcTemplate jdbc;

    public StationFuelPersistenceAdapter(JdbcTemplate jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public Optional<StationFuel> find(UUID stationId, FuelType fuel) {
        return jdbc.query(
                "SELECT " + FUEL_COLUMNS + " FROM fuel_station_fuels"
                        + " WHERE station_id = ? AND fuel = ?",
                FUEL,
                stationId,
                fuel.name()
        ).stream().findFirst();
    }

    @Override
    public List<StationFuel> findAll(UUID stationId) {
        return jdbc.query(
                "SELECT " + FUEL_COLUMNS + " FROM fuel_station_fuels WHERE station_id = ?",
                FUEL,
                stationId
        );
    }

    @Override
    public List<StationFuel> findAllByStations(Collection<UUID> stationIds) {
        if (stationIds.isEmpty()) {
            return List.of();
        }

        String placeholders = String.join(", ", Collections.nCopies(stationIds.size(), "?"));

        return jdbc.query(
                "SELECT " + FUEL_COLUMNS + " FROM fuel_station_fuels"
                        + " WHERE station_id IN (" + placeholders + ")",
                FUEL,
                stationIds.toArray()
        );
    }

    @Override
    @Transactional
    public void savePrice(StationFuel fuel, PriceChange change, FuelAuditEntry audit) {
        Objects.requireNonNull(fuel, "Combustivel nao pode ser nulo.");
        Objects.requireNonNull(change, "Alteracao nao pode ser nula.");

        // Sem preco anterior: o combustivel passa a ser oferecido agora.
        if (change.previousPrice() == null) {
            try {
                jdbc.update(
                        """
                        INSERT INTO fuel_station_fuels
                            (station_id, fuel, price, price_updated_at, available, version)
                        VALUES (?, ?, ?, ?, TRUE, 0)
                        """,
                        fuel.getStationId(),
                        fuel.getFuel().name(),
                        fuel.getPrice().value(),
                        Timestamp.from(fuel.getPriceUpdatedAt())
                );
            } catch (DuplicateKeyException concurrentFirstPrice) {
                throw new StationFuelModifiedException();
            }
        } else {
            requireUpdated(jdbc.update(
                    """
                    UPDATE fuel_station_fuels
                    SET price = ?, price_updated_at = ?, version = version + 1
                    WHERE station_id = ? AND fuel = ? AND version = ?
                    """,
                    fuel.getPrice().value(),
                    Timestamp.from(fuel.getPriceUpdatedAt()),
                    fuel.getStationId(),
                    fuel.getFuel().name(),
                    fuel.getVersion()
            ));
        }

        Justification justification = change.justification();
        ReferencePrice reference = change.reference();

        jdbc.update(
                """
                INSERT INTO fuel_price_history
                    (id, station_id, fuel, previous_price, new_price, changed_by, changed_at,
                     justification, justification_note, outlier_confirmed,
                     reference_price, reference_source)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                change.stationId(),
                change.fuel().name(),
                change.previousPrice() == null ? null : change.previousPrice().value(),
                change.newPrice().value(),
                change.changedBy(),
                Timestamp.from(change.changedAt()),
                justification == null ? null : justification.reason().name(),
                justification == null ? null : justification.note(),
                change.outlierConfirmed(),
                reference == null ? null : reference.value(),
                reference == null ? null : reference.source().name()
        );

        if (audit != null) {
            audit(audit);
        }
    }

    @Override
    @Transactional
    public void saveAvailability(StationFuel fuel, FuelAuditEntry audit) {
        Objects.requireNonNull(fuel, "Combustivel nao pode ser nulo.");

        Optional<StationFuel.Unavailability> unavailability = fuel.getUnavailability();

        requireUpdated(jdbc.update(
                """
                UPDATE fuel_station_fuels
                SET available = ?, unavailable_since = ?,
                    unavailable_reason = ?, unavailable_note = ?,
                    version = version + 1
                WHERE station_id = ? AND fuel = ? AND version = ?
                """,
                unavailability.isEmpty(),
                unavailability.map(value -> Timestamp.from(value.since())).orElse(null),
                unavailability.map(value -> value.reason().reason().name()).orElse(null),
                unavailability.map(value -> value.reason().note()).orElse(null),
                fuel.getStationId(),
                fuel.getFuel().name(),
                fuel.getVersion()
        ));

        audit(audit);
    }

    @Override
    public void audit(FuelAuditEntry entry) {
        Objects.requireNonNull(entry, "Auditoria nao pode ser nula.");

        jdbc.update(
                """
                INSERT INTO fuel_audit_events
                    (id, station_id, fuel, action, actor_id, details, occurred_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                entry.stationId(),
                entry.fuel().name(),
                entry.action().name(),
                entry.actorId(),
                entry.details(),
                Timestamp.from(entry.occurredAt())
        );
    }

    @Override
    public List<FuelAuditEntry> findAudit(UUID stationId, int offset, int limit) {
        return jdbc.query(
                """
                SELECT station_id, fuel, action, actor_id, details, occurred_at
                FROM fuel_audit_events
                WHERE station_id = ?
                ORDER BY occurred_at DESC, id
                LIMIT ? OFFSET ?
                """,
                (rs, rowNum) -> new FuelAuditEntry(
                        rs.getObject("station_id", UUID.class),
                        FuelType.valueOf(rs.getString("fuel")),
                        FuelAuditEntry.Action.valueOf(rs.getString("action")),
                        rs.getObject("actor_id", UUID.class),
                        rs.getString("details"),
                        rs.getTimestamp("occurred_at").toInstant()
                ),
                stationId,
                limit,
                offset
        );
    }

    @Override
    public List<PriceChange> history(UUID stationId, FuelType fuel, Instant since) {
        return jdbc.query(
                "SELECT " + HISTORY_COLUMNS + " FROM fuel_price_history"
                        + " WHERE station_id = ? AND fuel = ? AND changed_at >= ?"
                        + " ORDER BY changed_at, id",
                CHANGE,
                stationId,
                fuel.name(),
                Timestamp.from(since)
        );
    }

    @Override
    public Optional<BigDecimal> stationAverage(UUID stationId, FuelType fuel, Instant since) {
        // Os precos publicados no periodo e o que estava em
        // vigor quando ele comecou.
        return Optional.ofNullable(jdbc.queryForObject(
                """
                SELECT AVG(new_price) FROM fuel_price_history
                WHERE station_id = ? AND fuel = ?
                  AND (
                      changed_at >= ?
                      OR id = (
                          SELECT id FROM fuel_price_history
                          WHERE station_id = ? AND fuel = ? AND changed_at < ?
                          ORDER BY changed_at DESC, id DESC
                          LIMIT 1
                      )
                  )
                """,
                BigDecimal.class,
                stationId,
                fuel.name(),
                Timestamp.from(since),
                stationId,
                fuel.name(),
                Timestamp.from(since)
        ));
    }

    @Override
    public Optional<BigDecimal> currentAverage(
            Collection<UUID> stationIds,
            FuelType fuel,
            Instant since
    ) {
        if (stationIds.isEmpty()) {
            return Optional.empty();
        }

        List<Object> args = new ArrayList<>();
        args.add(fuel.name());
        args.add(Timestamp.from(since));
        args.addAll(stationIds);

        String placeholders = String.join(", ", Collections.nCopies(stationIds.size(), "?"));

        return Optional.ofNullable(jdbc.queryForObject(
                "SELECT AVG(price) FROM fuel_station_fuels"
                        + " WHERE fuel = ? AND price_updated_at >= ?"
                        + " AND station_id IN (" + placeholders + ")",
                BigDecimal.class,
                args.toArray()
        ));
    }

    private static void requireUpdated(int rows) {
        // Versao diferente: outra operacao alterou o
        // combustivel entre a leitura e esta gravacao.
        if (rows != 1) {
            throw new StationFuelModifiedException();
        }
    }

    private static StationFuel mapFuel(ResultSet rs, int rowNum) throws SQLException {
        StationFuel.Unavailability unavailability = rs.getBoolean("available")
                ? null
                : new StationFuel.Unavailability(
                        Justification.of(
                                OperationalReason.valueOf(rs.getString("unavailable_reason")),
                                rs.getString("unavailable_note")
                        ),
                        rs.getTimestamp("unavailable_since").toInstant()
                );

        return StationFuel.reconstitute(
                rs.getObject("station_id", UUID.class),
                FuelType.valueOf(rs.getString("fuel")),
                PricePerLiter.of(rs.getBigDecimal("price")),
                rs.getTimestamp("price_updated_at").toInstant(),
                unavailability,
                rs.getLong("version")
        );
    }

    private static PriceChange mapChange(ResultSet rs, int rowNum) throws SQLException {
        BigDecimal previous = rs.getBigDecimal("previous_price");
        String justification = rs.getString("justification");
        BigDecimal reference = rs.getBigDecimal("reference_price");

        return new PriceChange(
                rs.getObject("station_id", UUID.class),
                FuelType.valueOf(rs.getString("fuel")),
                previous == null ? null : PricePerLiter.of(previous),
                PricePerLiter.of(rs.getBigDecimal("new_price")),
                rs.getObject("changed_by", UUID.class),
                rs.getTimestamp("changed_at").toInstant(),
                justification == null
                        ? null
                        : Justification.of(
                                OperationalReason.valueOf(justification),
                                rs.getString("justification_note")
                        ),
                rs.getBoolean("outlier_confirmed"),
                reference == null
                        ? null
                        : new ReferencePrice(
                                reference,
                                ReferenceSource.valueOf(rs.getString("reference_source"))
                        )
        );
    }
}
