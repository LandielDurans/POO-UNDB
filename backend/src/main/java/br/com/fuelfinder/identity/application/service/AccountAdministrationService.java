package br.com.fuelfinder.identity.application.service;

import br.com.fuelfinder.identity.application.exception.AccountActionNotAllowedException;
import br.com.fuelfinder.identity.application.exception.AccountNotFoundException;
import br.com.fuelfinder.identity.application.exception.InvalidAccountStateException;
import br.com.fuelfinder.identity.application.model.AccountEvent;
import br.com.fuelfinder.identity.application.model.AccountPage;
import br.com.fuelfinder.identity.application.model.AccountQuery;
import br.com.fuelfinder.identity.application.model.AccountView;
import br.com.fuelfinder.identity.application.port.in.AdministerAccountsUseCase;
import br.com.fuelfinder.identity.application.port.out.AccountDirectory;
import br.com.fuelfinder.identity.application.port.out.SessionRepository;
import br.com.fuelfinder.identity.application.port.out.UserRepository;
import br.com.fuelfinder.identity.domain.enums.BlockReason;
import br.com.fuelfinder.identity.domain.enums.UserRole;
import br.com.fuelfinder.identity.domain.enums.UserStatus;
import br.com.fuelfinder.identity.domain.model.User;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Regras de quem pode o que ficam no dominio (User);
 * aqui elas viram erros HTTP claros antes de chegar
 * la, e cada alteracao gera sua linha de auditoria.
 */
public final class AccountAdministrationService implements AdministerAccountsUseCase {

    static final int MAX_NOTE_LENGTH = 300;

    private final UserRepository users;
    private final AccountDirectory directory;
    private final SessionRepository sessions;
    private final Clock clock;

    public AccountAdministrationService(
            UserRepository users,
            AccountDirectory directory,
            SessionRepository sessions,
            Clock clock
    ) {
        this.users = Objects.requireNonNull(users);
        this.directory = Objects.requireNonNull(directory);
        this.sessions = Objects.requireNonNull(sessions);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public AccountPage search(AccountQuery query) {
        Objects.requireNonNull(query, "Consulta nao pode ser nula.");
        validatePaging(query.page(), query.size());

        return directory.search(query);
    }

    @Override
    public AccountView find(UserId id) {
        Objects.requireNonNull(id, "UserId nao pode ser nulo.");

        return users.findById(id)
                .filter(user -> user.getStatus() != UserStatus.DELETED)
                .map(AccountView::of)
                .orElseThrow(AccountNotFoundException::new);
    }

    @Override
    public AccountView grantAdmin(UserId targetId, UserId actorId) {
        User actor = superAdmin(actorId);
        User target = lockAndLoad(targetId);
        requireNotSuperAdmin(target);

        // Idempotente: repetir a promocao nao gera auditoria.
        if (target.getRoles().contains(UserRole.ADMIN)) {
            return AccountView.of(target);
        }

        if (target.getStatus() != UserStatus.ACTIVE) {
            throw new InvalidAccountStateException(
                    "Somente conta ativa pode ser promovida a ADMIN."
            );
        }

        if (target.getRoles().contains(UserRole.STATION_MANAGER)) {
            throw new InvalidAccountStateException(
                    "Remova o vinculo de gerente de posto antes de promover a conta."
            );
        }

        Instant now = now(target);
        target.grantAdminRole(actor, now);
        users.save(target);
        directory.record(AccountEvent.of(targetId, actorId, AccountEvent.Action.ADMIN_GRANTED, now));

        return AccountView.of(target);
    }

    @Override
    public AccountView revokeAdmin(UserId targetId, UserId actorId) {
        User actor = superAdmin(actorId);
        User target = lockAndLoad(targetId);
        requireNotSuperAdmin(target);

        if (!target.getRoles().contains(UserRole.ADMIN)) {
            return AccountView.of(target);
        }

        Instant now = now(target);
        target.revokeAdminRole(actor, now);
        users.save(target);
        directory.record(AccountEvent.of(targetId, actorId, AccountEvent.Action.ADMIN_REVOKED, now));

        // O token atual ainda traz ADMIN: as sessoes caem na hora.
        sessions.revokeAllForUser(targetId, now);

        return AccountView.of(target);
    }

    @Override
    public AccountView block(UserId targetId, UserId actorId, BlockReason reason, String note) {
        Objects.requireNonNull(reason, "Motivo nao pode ser nulo.");
        String normalizedNote = normalizeNote(note);

        if (reason == BlockReason.OTHER && normalizedNote == null) {
            throw new IllegalArgumentException("O motivo OTHER exige uma observacao.");
        }

        User actor = loadActor(actorId);
        User target = lockAndLoad(targetId);
        requireModeratedBy(target, actor);

        if (target.getStatus() == UserStatus.BLOCKED) {
            throw new InvalidAccountStateException("A conta ja esta bloqueada.");
        }

        if (target.getStatus() != UserStatus.ACTIVE) {
            throw new InvalidAccountStateException("Somente conta ativa pode ser bloqueada.");
        }

        Instant now = now(target);
        target.block(actor, now);
        users.save(target);
        directory.record(AccountEvent.blocked(targetId, actorId, reason, normalizedNote, now));
        sessions.revokeAllForUser(targetId, now);

        return AccountView.of(target);
    }

    @Override
    public AccountView unblock(UserId targetId, UserId actorId) {
        User actor = loadActor(actorId);
        User target = lockAndLoad(targetId);
        requireModeratedBy(target, actor);

        if (target.getStatus() != UserStatus.BLOCKED) {
            throw new InvalidAccountStateException("A conta nao esta bloqueada.");
        }

        Instant now = now(target);
        target.unblock(actor, now);
        users.save(target);
        directory.record(AccountEvent.of(targetId, actorId, AccountEvent.Action.UNBLOCKED, now));

        return AccountView.of(target);
    }

    @Override
    public List<AccountEvent> events(UserId targetId, int page, int size) {
        Objects.requireNonNull(targetId, "UserId nao pode ser nulo.");
        validatePaging(page, size);

        // Conta excluida mantem a auditoria (2.53).
        if (users.findById(targetId).isEmpty()) {
            throw new AccountNotFoundException();
        }

        return directory.events(targetId, page * size, size);
    }

    private User superAdmin(UserId actorId) {
        User actor = loadActor(actorId);

        if (actor.getStatus() != UserStatus.ACTIVE
                || !actor.getRoles().contains(UserRole.SUPER_ADMIN)) {
            throw new AccountActionNotAllowedException();
        }

        return actor;
    }

    private User loadActor(UserId actorId) {
        Objects.requireNonNull(actorId, "Ator nao pode ser nulo.");

        return users.findById(actorId).orElseThrow(AccountActionNotAllowedException::new);
    }

    private User lockAndLoad(UserId targetId) {
        Objects.requireNonNull(targetId, "UserId nao pode ser nulo.");

        if (!directory.lock(targetId)) {
            throw new AccountNotFoundException();
        }

        return users.findById(targetId)
                .filter(user -> user.getStatus() != UserStatus.DELETED)
                .orElseThrow(AccountNotFoundException::new);
    }

    private static void requireNotSuperAdmin(User target) {
        if (target.getRoles().contains(UserRole.SUPER_ADMIN)) {
            throw new AccountActionNotAllowedException();
        }
    }

    private static void requireModeratedBy(User target, User actor) {
        if (!target.canBeModeratedBy(actor)) {
            throw new AccountActionNotAllowedException();
        }
    }

    private static String normalizeNote(String note) {
        if (note == null || note.isBlank()) {
            return null;
        }

        String trimmed = note.trim();

        if (trimmed.length() > MAX_NOTE_LENGTH) {
            throw new IllegalArgumentException(
                    "A observacao deve ter no maximo " + MAX_NOTE_LENGTH + " caracteres."
            );
        }

        return trimmed;
    }

    static void validatePaging(int page, int size) {
        if (page < 0) {
            throw new IllegalArgumentException("Pagina nao pode ser negativa.");
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "Tamanho da pagina deve estar entre 1 e " + MAX_PAGE_SIZE + "."
            );
        }
    }

    // O relogio pode estar um pouco atras da ultima
    // gravacao da conta (outra instancia, ajuste NTP).
    private Instant now(User user) {
        Instant now = clock.instant();

        return now.isBefore(user.getUpdatedAt()) ? user.getUpdatedAt() : now;
    }
}
