package br.com.fuelfinder.identity.application.model;

import br.com.fuelfinder.identity.domain.enums.UserRole;
import br.com.fuelfinder.identity.domain.enums.UserStatus;
import br.com.fuelfinder.identity.domain.model.User;
import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;

/**
 * Conta vista pela administracao. Contas excluidas
 * nao aparecem: nao tem mais e-mail nem nome real.
 */
public record AccountView(
        UserId id,
        String name,
        Email email,
        Set<UserRole> roles,
        UserStatus status,
        Instant createdAt
) {

    public AccountView {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        Objects.requireNonNull(email);
        roles = Set.copyOf(Objects.requireNonNull(roles));
        Objects.requireNonNull(status);
        Objects.requireNonNull(createdAt);
    }

    public static AccountView of(User user) {
        return new AccountView(
                user.getId(),
                user.getName(),
                user.getEmail().orElseThrow(),
                user.getRoles(),
                user.getStatus(),
                user.getCreatedAt()
        );
    }
}
