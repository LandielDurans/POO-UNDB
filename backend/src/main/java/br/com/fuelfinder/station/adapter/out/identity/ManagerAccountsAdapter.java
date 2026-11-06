package br.com.fuelfinder.station.adapter.out.identity;

import br.com.fuelfinder.identity.application.exception.InvalidManagerAccountException;
import br.com.fuelfinder.identity.application.exception.ManagerAccountNotFoundException;
import br.com.fuelfinder.identity.application.port.in.StationManagerAccountsUseCase;
import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.domain.valueobject.UserId;
import br.com.fuelfinder.station.application.exception.IneligibleManagerAccountException;
import br.com.fuelfinder.station.application.exception.UnknownManagerAccountException;
import br.com.fuelfinder.station.application.port.out.ManagerAccounts;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Ponte para o modulo identity, dono das contas e dos
 * papeis. Traduz os erros dele para os do modulo de postos.
 */
public final class ManagerAccountsAdapter implements ManagerAccounts {

    private final StationManagerAccountsUseCase accounts;

    public ManagerAccountsAdapter(StationManagerAccountsUseCase accounts) {
        this.accounts = Objects.requireNonNull(accounts);
    }

    @Override
    public UUID findAssignable(String email) {
        Objects.requireNonNull(email, "E-mail nao pode ser nulo.");

        try {
            return accounts.findAssignable(Email.of(email)).value();
        } catch (ManagerAccountNotFoundException notFound) {
            throw new UnknownManagerAccountException();
        } catch (InvalidManagerAccountException invalid) {
            throw new IneligibleManagerAccountException();
        }
    }

    @Override
    public void grantRole(UUID userId) {
        try {
            accounts.grant(UserId.from(userId));
        } catch (ManagerAccountNotFoundException notFound) {
            throw new UnknownManagerAccountException();
        } catch (InvalidManagerAccountException invalid) {
            throw new IneligibleManagerAccountException();
        }
    }

    @Override
    public void revokeRole(UUID userId) {
        accounts.revoke(UserId.from(userId));
    }

    @Override
    public Optional<ManagerAccount> find(UUID userId) {
        return accounts.summary(UserId.from(userId))
                .map(summary -> new ManagerAccount(
                        summary.id().value(),
                        summary.name(),
                        summary.email().value()
                ));
    }
}
