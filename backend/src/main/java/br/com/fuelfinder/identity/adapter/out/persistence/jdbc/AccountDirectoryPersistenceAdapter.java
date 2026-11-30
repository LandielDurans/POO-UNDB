package br.com.fuelfinder.identity.adapter.out.persistence.jdbc;

import br.com.fuelfinder.identity.application.model.AccountEvent;
import br.com.fuelfinder.identity.application.model.AccountPage;
import br.com.fuelfinder.identity.application.model.AccountQuery;
import br.com.fuelfinder.identity.application.model.AccountView;
import br.com.fuelfinder.identity.application.port.out.AccountDirectory;
import br.com.fuelfinder.identity.domain.enums.BlockReason;
import br.com.fuelfinder.identity.domain.enums.UserRole;
import br.com.fuelfinder.identity.domain.enums.UserStatus;
import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Busca de contas e auditoria em JDBC. A trava e as
 * gravacoes rodam na transacao aberta pelo caso de uso.
 */
@Repository
public class AccountDirectoryPersistenceAdapter implements AccountDirectory {

    private final JdbcTemplate jdbc;

    public AccountDirectoryPersistenceAdapter(JdbcTemplate jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public AccountPage search(AccountQuery query) {
        Objects.requireNonNull(query, "Consulta nao pode ser nula.");

        StringBuilder where = new StringBuilder("u.status <> 'DELETED'");
        List<Object> args = new ArrayList<>();

        if (query.text() != null) {
            String pattern = "%" + escapeLike(query.text()) + "%";
            where.append(" AND (u.name ILIKE ? ESCAPE '\\' OR u.email ILIKE ? ESCAPE '\\')");
            args.add(pattern);
            args.add(pattern);
        }

        if (query.status() != null) {
            where.append(" AND u.status = ?");
            args.add(query.status().name());
        }

        if (query.role() != null) {
            where.append("""
                     AND EXISTS (
                        SELECT 1 FROM identity_user_roles f
                        WHERE f.user_id = u.id AND f.role = ?
                    )""");
            args.add(query.role().name());
        }

        Long total = jdbc.queryForObject(
                "SELECT count(*) FROM identity_users u WHERE " + where,
                Long.class,
                args.toArray()
        );

        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(query.size());
        pageArgs.add((long) query.page() * query.size());

        List<AccountView> items = jdbc.query(
                """
                SELECT u.id, u.name, u.email, u.status, u.created_at,
                       array_agg(r.role) AS roles
                FROM identity_users u
                JOIN identity_user_roles r ON r.user_id = u.id
                WHERE %s
                GROUP BY u.id
                ORDER BY u.created_at DESC, u.id
                LIMIT ? OFFSET ?
                """.formatted(where),
                (rs, rowNum) -> new AccountView(
                        UserId.from(rs.getObject("id", UUID.class)),
                        rs.getString("name"),
                        Email.of(rs.getString("email")),
                        roles(rs.getArray("roles")),
                        UserStatus.valueOf(rs.getString("status")),
                        rs.getTimestamp("created_at").toInstant()
                ),
                pageArgs.toArray()
        );

        return new AccountPage(items, query.page(), query.size(), total == null ? 0 : total);
    }

    @Override
    public boolean lock(UserId id) {
        Objects.requireNonNull(id, "UserId nao pode ser nulo.");

        return !jdbc.query(
                "SELECT id FROM identity_users WHERE id = ? FOR UPDATE",
                (rs, rowNum) -> rs.getObject("id", UUID.class),
                id.value()
        ).isEmpty();
    }

    @Override
    public void record(AccountEvent event) {
        Objects.requireNonNull(event, "Evento nao pode ser nulo.");

        jdbc.update(
                """
                INSERT INTO identity_account_events
                    (id, user_id, actor_id, action, reason, note,
                     previous_value, new_value, occurred_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                event.id(),
                event.userId().value(),
                event.actorId().value(),
                event.action().name(),
                event.reason() == null ? null : event.reason().name(),
                event.note(),
                event.previousValue(),
                event.newValue(),
                Timestamp.from(event.occurredAt())
        );
    }

    @Override
    public List<AccountEvent> events(UserId userId, int offset, int limit) {
        Objects.requireNonNull(userId, "UserId nao pode ser nulo.");

        return jdbc.query(
                """
                SELECT id, user_id, actor_id, action, reason, note,
                       previous_value, new_value, occurred_at
                FROM identity_account_events
                WHERE user_id = ?
                ORDER BY occurred_at DESC, id
                LIMIT ? OFFSET ?
                """,
                (rs, rowNum) -> event(rs),
                userId.value(),
                limit,
                offset
        );
    }

    private static AccountEvent event(ResultSet rs) throws SQLException {
        String reason = rs.getString("reason");

        return new AccountEvent(
                rs.getObject("id", UUID.class),
                UserId.from(rs.getObject("user_id", UUID.class)),
                UserId.from(rs.getObject("actor_id", UUID.class)),
                AccountEvent.Action.valueOf(rs.getString("action")),
                reason == null ? null : BlockReason.valueOf(reason),
                rs.getString("note"),
                rs.getString("previous_value"),
                rs.getString("new_value"),
                rs.getTimestamp("occurred_at").toInstant()
        );
    }

    private static Set<UserRole> roles(Array array) throws SQLException {
        return Arrays.stream((Object[]) array.getArray())
                .map(value -> UserRole.valueOf(value.toString()))
                .collect(Collectors.toUnmodifiableSet());
    }

    // O texto do usuario vira literal: % e _ nao sao curingas.
    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
