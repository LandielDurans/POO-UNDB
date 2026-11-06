package br.com.fuelfinder.station.application.service;

import br.com.fuelfinder.station.application.exception.NotAStationManagerException;
import br.com.fuelfinder.station.application.exception.StationHasNoManagerException;
import br.com.fuelfinder.station.application.exception.StationNotFoundException;
import br.com.fuelfinder.station.application.exception.UserAlreadyManagesStationException;
import br.com.fuelfinder.station.application.model.StationAuditEntry;
import br.com.fuelfinder.station.application.model.StationAuditEntry.Action;
import br.com.fuelfinder.station.application.model.StationManagerView;
import br.com.fuelfinder.station.application.port.in.FindManagedStationUseCase;
import br.com.fuelfinder.station.application.port.in.ManageStationManagerUseCase;
import br.com.fuelfinder.station.application.port.out.ManagerAccounts;
import br.com.fuelfinder.station.application.port.out.ManagerAssignmentRepository;
import br.com.fuelfinder.station.application.port.out.StationRepository;
import br.com.fuelfinder.station.domain.enums.ManagerEndReason;
import br.com.fuelfinder.station.domain.exception.InvalidStationStateException;
import br.com.fuelfinder.station.domain.model.ManagerAssignment;
import br.com.fuelfinder.station.domain.model.Station;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Vinculo entre gerente e posto. Precisa rodar dentro
 * de uma transacao (ver StationConfiguration): papel,
 * vinculo, sessoes e auditoria mudam juntos ou nada muda.
 */
public final class StationManagerService
        implements ManageStationManagerUseCase, FindManagedStationUseCase, ManagerOffboarding {

    private final StationRepository stations;
    private final ManagerAssignmentRepository assignments;
    private final ManagerAccounts accounts;
    private final Clock clock;

    public StationManagerService(
            StationRepository stations,
            ManagerAssignmentRepository assignments,
            ManagerAccounts accounts,
            Clock clock
    ) {
        this.stations = Objects.requireNonNull(stations);
        this.assignments = Objects.requireNonNull(assignments);
        this.accounts = Objects.requireNonNull(accounts);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public void assign(
            StationId stationId,
            String email,
            ManagerEndReason reason,
            String note,
            UUID actorId
    ) {
        requireActor(actorId);
        Station station = load(stationId);

        if (!station.isActive()) {
            throw new InvalidStationStateException("Operacao permitida apenas para posto ativo.");
        }

        UUID userId = accounts.findAssignable(email);

        if (assignments.findActiveByUser(userId).isPresent()) {
            throw new UserAlreadyManagesStationException();
        }

        Optional<ManagerAssignment> current = assignments.findActiveByStation(stationId);

        if (current.isPresent()) {
            requireManualReason(reason);
        }

        Instant now = clock.instant();
        String details = "gerente=" + userId;

        // Substituicao: o posto nao fica sem responsavel no
        // meio da troca, porque tudo acontece de uma vez.
        if (current.isPresent()) {
            ManagerAssignment previous = current.get();
            end(previous, reason, note, actorId, now);

            details = "anterior=" + previous.getUserId() + ", novo=" + userId
                    + ", " + describe(previous);
        }

        assignments.insert(ManagerAssignment.assign(stationId, userId, actorId, now));
        accounts.grantRole(userId);

        assignments.audit(new StationAuditEntry(
                stationId,
                current.isPresent() ? Action.MANAGER_REPLACED : Action.MANAGER_ASSIGNED,
                actorId,
                details,
                now
        ));
    }

    @Override
    public void remove(
            StationId stationId,
            ManagerEndReason reason,
            String note,
            UUID actorId
    ) {
        requireActor(actorId);
        load(stationId);
        requireManualReason(reason);

        if (reason == ManagerEndReason.REPLACED) {
            throw new IllegalArgumentException(
                    "Para substituir, vincule o novo gerente."
            );
        }

        ManagerAssignment current = assignments.findActiveByStation(stationId)
                .orElseThrow(StationHasNoManagerException::new);

        Instant now = clock.instant();
        end(current, reason, note, actorId, now);

        assignments.audit(new StationAuditEntry(
                stationId,
                Action.MANAGER_REMOVED,
                actorId,
                "gerente=" + current.getUserId() + ", " + describe(current),
                now
        ));
    }

    @Override
    public Optional<StationManagerView> currentManager(StationId stationId) {
        load(stationId);

        return assignments.findActiveByStation(stationId)
                .flatMap(assignment -> accounts.find(assignment.getUserId())
                        .map(account -> new StationManagerView(
                                account.id(),
                                account.name(),
                                account.email(),
                                assignment.getAssignedAt()
                        )));
    }

    @Override
    public StationId stationOf(UUID managerId) {
        Objects.requireNonNull(managerId, "Gerente nao pode ser nulo.");

        return assignments.findActiveByUser(managerId)
                .map(ManagerAssignment::getStationId)
                .orElseThrow(NotAStationManagerException::new);
    }

    @Override
    public void stationInactivated(StationId stationId, UUID actorId, Instant at) {
        assignments.findActiveByStation(stationId).ifPresent(current -> {
            end(current, ManagerEndReason.STATION_INACTIVATED, null, actorId, at);

            assignments.audit(new StationAuditEntry(
                    stationId,
                    Action.MANAGER_REMOVED,
                    actorId,
                    "gerente=" + current.getUserId() + ", " + describe(current),
                    at
            ));
        });
    }

    private void end(
            ManagerAssignment assignment,
            ManagerEndReason reason,
            String note,
            UUID actorId,
            Instant at
    ) {
        assignment.end(reason, note, actorId, at);
        assignments.end(assignment);
        accounts.revokeRole(assignment.getUserId());
    }

    private Station load(StationId id) {
        Objects.requireNonNull(id, "Id do posto nao pode ser nulo.");

        return stations.findById(id)
                .orElseThrow(() -> new StationNotFoundException(id));
    }

    // STATION_INACTIVATED so e usado pela inativacao.
    private static void requireManualReason(ManagerEndReason reason) {
        if (reason == null) {
            throw new IllegalArgumentException("Informe o motivo da saida do gerente atual.");
        }

        if (reason == ManagerEndReason.STATION_INACTIVATED) {
            throw new IllegalArgumentException("Motivo reservado para a inativacao do posto.");
        }
    }

    private static String describe(ManagerAssignment ended) {
        ManagerAssignment.Ending ending = ended.getEnding().orElseThrow();

        return ending.note() == null
                ? "motivo=" + ending.reason()
                : "motivo=" + ending.reason() + ": " + ending.note();
    }

    private static void requireActor(UUID actorId) {
        Objects.requireNonNull(actorId, "Ator da operacao nao pode ser nulo.");
    }
}
