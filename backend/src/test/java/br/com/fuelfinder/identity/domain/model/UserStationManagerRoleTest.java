package br.com.fuelfinder.identity.domain.model;

import br.com.fuelfinder.identity.domain.enums.UserRole;
import br.com.fuelfinder.identity.domain.enums.UserStatus;
import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class UserStationManagerRoleTest {

    private static final Instant CREATED = Instant.parse("2026-11-01T10:00:00Z");
    private static final Instant NOW = Instant.parse("2026-11-05T10:00:00Z");

    @Test
    void shouldGrantAndRevokeTheManagerRole() {
        User user = user(UserStatus.ACTIVE, Set.of(UserRole.USER));

        assertTrue(user.canBecomeStationManager());
        user.grantStationManagerRole(NOW);

        assertEquals(Set.of(UserRole.USER, UserRole.STATION_MANAGER), user.getRoles());
        assertEquals(NOW, user.getUpdatedAt());
        assertThrows(IllegalStateException.class, () -> user.grantStationManagerRole(NOW));

        user.revokeStationManagerRole(NOW);
        assertEquals(Set.of(UserRole.USER), user.getRoles());

        // Revogar de novo nao falha: a saida do gerente nao
        // pode travar por isso.
        user.revokeStationManagerRole(NOW);
        assertEquals(Set.of(UserRole.USER), user.getRoles());
    }

    @Test
    void shouldKeepAdministrativeAndInactiveAccountsOut() {
        User admin = user(UserStatus.ACTIVE, Set.of(UserRole.USER, UserRole.ADMIN));
        User pending = user(UserStatus.PENDING_VERIFICATION, Set.of(UserRole.USER));
        User blocked = user(UserStatus.BLOCKED, Set.of(UserRole.USER));

        assertFalse(admin.canBecomeStationManager());
        assertFalse(pending.canBecomeStationManager());
        assertFalse(blocked.canBecomeStationManager());

        assertThrows(IllegalStateException.class, () -> admin.grantStationManagerRole(NOW));
        assertThrows(IllegalStateException.class, () -> pending.grantStationManagerRole(NOW));
        assertThrows(IllegalArgumentException.class,
                () -> user(UserStatus.ACTIVE, Set.of(UserRole.USER)).grantStationManagerRole(CREATED.minusSeconds(1)));
    }

    @Test
    void shouldLetBlockedManagerLoseTheRole() {
        User blocked = user(UserStatus.BLOCKED, Set.of(UserRole.USER, UserRole.STATION_MANAGER));

        blocked.revokeStationManagerRole(NOW);

        assertEquals(Set.of(UserRole.USER), blocked.getRoles());
    }

    private static User user(UserStatus status, Set<UserRole> roles) {
        return User.reconstitute(
                UserId.newId(),
                "Maria Silva",
                Email.of("maria@example.com"),
                roles,
                status,
                CREATED,
                CREATED
        );
    }
}
