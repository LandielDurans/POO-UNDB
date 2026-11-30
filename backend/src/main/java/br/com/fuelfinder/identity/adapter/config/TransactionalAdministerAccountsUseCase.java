package br.com.fuelfinder.identity.adapter.config;

import br.com.fuelfinder.identity.application.model.AccountEvent;
import br.com.fuelfinder.identity.application.model.AccountPage;
import br.com.fuelfinder.identity.application.model.AccountQuery;
import br.com.fuelfinder.identity.application.model.AccountView;
import br.com.fuelfinder.identity.application.port.in.AdministerAccountsUseCase;
import br.com.fuelfinder.identity.domain.enums.BlockReason;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Objects;

/**
 * Uma transacao por operacao: a trava da conta, o
 * papel ou status (JPA), a auditoria e a revogacao das
 * sessoes (JDBC) valem juntos ou nao valem.
 */
final class TransactionalAdministerAccountsUseCase implements AdministerAccountsUseCase {

    private final AdministerAccountsUseCase delegate;
    private final TransactionTemplate transaction;
    private final TransactionTemplate readOnly;

    TransactionalAdministerAccountsUseCase(
            AdministerAccountsUseCase delegate,
            TransactionTemplate transaction,
            TransactionTemplate readOnly
    ) {
        this.delegate = Objects.requireNonNull(delegate);
        this.transaction = Objects.requireNonNull(transaction);
        this.readOnly = Objects.requireNonNull(readOnly);
    }

    @Override
    public AccountPage search(AccountQuery query) {
        return readOnly.execute(status -> delegate.search(query));
    }

    @Override
    public AccountView find(UserId id) {
        return readOnly.execute(status -> delegate.find(id));
    }

    @Override
    public AccountView grantAdmin(UserId targetId, UserId actorId) {
        return transaction.execute(status -> delegate.grantAdmin(targetId, actorId));
    }

    @Override
    public AccountView revokeAdmin(UserId targetId, UserId actorId) {
        return transaction.execute(status -> delegate.revokeAdmin(targetId, actorId));
    }

    @Override
    public AccountView block(UserId targetId, UserId actorId, BlockReason reason, String note) {
        return transaction.execute(status -> delegate.block(targetId, actorId, reason, note));
    }

    @Override
    public AccountView unblock(UserId targetId, UserId actorId) {
        return transaction.execute(status -> delegate.unblock(targetId, actorId));
    }

    @Override
    public List<AccountEvent> events(UserId targetId, int page, int size) {
        return readOnly.execute(status -> delegate.events(targetId, page, size));
    }
}
