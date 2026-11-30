package br.com.fuelfinder.identity.adapter.config;

import br.com.fuelfinder.identity.application.model.SessionView;
import br.com.fuelfinder.identity.application.model.UserProfile;
import br.com.fuelfinder.identity.application.port.in.ManageOwnAccountUseCase;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * A troca de nome e sua auditoria na mesma transacao.
 * Sessoes sao uma unica instrucao e dispensam a trava.
 */
final class TransactionalManageOwnAccountUseCase implements ManageOwnAccountUseCase {

    private final ManageOwnAccountUseCase delegate;
    private final TransactionTemplate transaction;

    TransactionalManageOwnAccountUseCase(ManageOwnAccountUseCase delegate, TransactionTemplate transaction) {
        this.delegate = Objects.requireNonNull(delegate);
        this.transaction = Objects.requireNonNull(transaction);
    }

    @Override
    public UserProfile rename(UserId userId, String name) {
        return transaction.execute(status -> delegate.rename(userId, name));
    }

    @Override
    public List<SessionView> sessions(UserId userId) {
        return delegate.sessions(userId);
    }

    @Override
    public void revokeSession(UserId userId, UUID sessionId) {
        delegate.revokeSession(userId, sessionId);
    }
}
