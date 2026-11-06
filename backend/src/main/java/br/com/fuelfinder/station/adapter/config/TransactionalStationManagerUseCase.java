package br.com.fuelfinder.station.adapter.config;

import br.com.fuelfinder.station.application.model.StationManagerView;
import br.com.fuelfinder.station.application.port.in.ManageStationManagerUseCase;
import br.com.fuelfinder.station.domain.enums.ManagerEndReason;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import org.springframework.transaction.support.TransactionTemplate;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Papel (identity, JPA), vinculo, sessoes e auditoria
 * (JDBC) na mesma transacao: na troca de gerente, ou
 * tudo muda ou nada muda.
 */
final class TransactionalStationManagerUseCase implements ManageStationManagerUseCase {

    private final ManageStationManagerUseCase delegate;
    private final TransactionTemplate transaction;

    TransactionalStationManagerUseCase(
            ManageStationManagerUseCase delegate,
            TransactionTemplate transaction
    ) {
        this.delegate = Objects.requireNonNull(delegate);
        this.transaction = Objects.requireNonNull(transaction);
    }

    @Override
    public void assign(
            StationId stationId,
            String email,
            ManagerEndReason reason,
            String note,
            UUID actorId
    ) {
        transaction.executeWithoutResult(
                status -> delegate.assign(stationId, email, reason, note, actorId)
        );
    }

    @Override
    public void remove(StationId stationId, ManagerEndReason reason, String note, UUID actorId) {
        transaction.executeWithoutResult(
                status -> delegate.remove(stationId, reason, note, actorId)
        );
    }

    @Override
    public Optional<StationManagerView> currentManager(StationId stationId) {
        return delegate.currentManager(stationId);
    }
}
