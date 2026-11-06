package br.com.fuelfinder.station.adapter.config;

import br.com.fuelfinder.station.application.port.in.ManageStationsUseCase;
import br.com.fuelfinder.station.application.port.in.StationDetailsCommand;
import br.com.fuelfinder.station.domain.enums.InactivationReason;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import org.springframework.transaction.support.TransactionTemplate;

import java.util.Objects;
import java.util.UUID;

/**
 * Uma transacao por operacao: a inativacao tambem
 * encerra o vinculo do gerente (papel e sessoes).
 */
final class TransactionalManageStationsUseCase implements ManageStationsUseCase {

    private final ManageStationsUseCase delegate;
    private final TransactionTemplate transaction;

    TransactionalManageStationsUseCase(ManageStationsUseCase delegate, TransactionTemplate transaction) {
        this.delegate = Objects.requireNonNull(delegate);
        this.transaction = Objects.requireNonNull(transaction);
    }

    @Override
    public StationId register(StationDetailsCommand details, UUID actorId) {
        return transaction.execute(status -> delegate.register(details, actorId));
    }

    @Override
    public void update(StationId id, StationDetailsCommand details, UUID actorId) {
        transaction.executeWithoutResult(status -> delegate.update(id, details, actorId));
    }

    @Override
    public void closeTemporarily(StationId id, String reason, UUID actorId) {
        transaction.executeWithoutResult(status -> delegate.closeTemporarily(id, reason, actorId));
    }

    @Override
    public void reopen(StationId id, UUID actorId) {
        transaction.executeWithoutResult(status -> delegate.reopen(id, actorId));
    }

    @Override
    public void inactivate(StationId id, InactivationReason reason, String note, UUID actorId) {
        transaction.executeWithoutResult(status -> delegate.inactivate(id, reason, note, actorId));
    }
}
