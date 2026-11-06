package br.com.fuelfinder.station.application.service;

import br.com.fuelfinder.station.application.exception.CnpjAlreadyRegisteredException;
import br.com.fuelfinder.station.application.exception.StationNotFoundException;
import br.com.fuelfinder.station.application.model.StationAuditEntry;
import br.com.fuelfinder.station.application.model.StationAuditEntry.Action;
import br.com.fuelfinder.station.application.port.in.ManageStationsUseCase;
import br.com.fuelfinder.station.application.port.in.StationDetailsCommand;
import br.com.fuelfinder.station.application.port.out.StationRepository;
import br.com.fuelfinder.station.domain.enums.InactivationReason;
import br.com.fuelfinder.station.domain.model.Station;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class StationAdministrationService implements ManageStationsUseCase {

    private final StationRepository repository;
    private final ManagerOffboarding offboarding;
    private final Clock clock;

    public StationAdministrationService(StationRepository repository, Clock clock) {
        this(repository, ManagerOffboarding.NONE, clock);
    }

    public StationAdministrationService(
            StationRepository repository,
            ManagerOffboarding offboarding,
            Clock clock
    ) {
        this.repository = Objects.requireNonNull(repository);
        this.offboarding = Objects.requireNonNull(offboarding);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public StationId register(StationDetailsCommand details, UUID actorId) {
        Objects.requireNonNull(details, "Dados do posto nao podem ser nulos.");
        requireActor(actorId);

        // Checagem antecipada para uma mensagem clara; o
        // indice unico do banco cobre a corrida.
        if (repository.existsActiveWithCnpj(details.cnpj(), null)) {
            throw new CnpjAlreadyRegisteredException();
        }

        Instant now = clock.instant();

        Station station = Station.register(
                StationId.newId(),
                details.name(),
                details.cnpj(),
                details.brand(),
                details.address(),
                details.location(),
                details.openingHours(),
                now
        );

        repository.insert(
                station,
                audit(station, Action.CREATED, actorId, null, now)
        );

        return station.getId();
    }

    @Override
    public void update(StationId id, StationDetailsCommand details, UUID actorId) {
        Objects.requireNonNull(details, "Dados do posto nao podem ser nulos.");
        requireActor(actorId);

        Station station = load(id);

        if (repository.existsActiveWithCnpj(details.cnpj(), id)) {
            throw new CnpjAlreadyRegisteredException();
        }

        Instant now = clock.instant();

        station.updateDetails(
                details.name(),
                details.cnpj(),
                details.brand(),
                details.address(),
                details.location(),
                details.openingHours(),
                now
        );

        repository.update(
                station,
                audit(station, Action.UPDATED, actorId, null, now)
        );
    }

    @Override
    public void closeTemporarily(StationId id, String reason, UUID actorId) {
        requireActor(actorId);

        Station station = load(id);
        Instant now = clock.instant();

        station.closeTemporarily(reason, now);

        repository.update(
                station,
                audit(
                        station,
                        Action.TEMPORARILY_CLOSED,
                        actorId,
                        station.getTemporaryClosure().orElseThrow().reason(),
                        now
                )
        );
    }

    @Override
    public void reopen(StationId id, UUID actorId) {
        requireActor(actorId);

        Station station = load(id);
        Instant now = clock.instant();

        station.reopen(now);

        repository.update(
                station,
                audit(station, Action.REOPENED, actorId, null, now)
        );
    }

    @Override
    public void inactivate(
            StationId id,
            InactivationReason reason,
            String note,
            UUID actorId
    ) {
        requireActor(actorId);

        Station station = load(id);
        Instant now = clock.instant();

        station.inactivate(reason, note, now);

        Station.Inactivation inactivation = station.getInactivation().orElseThrow();
        String details = inactivation.note() == null
                ? inactivation.reason().name()
                : inactivation.reason().name() + ": " + inactivation.note();

        repository.update(
                station,
                audit(station, Action.INACTIVATED, actorId, details, now)
        );

        // Posto inativo nao tem gerente: perde o papel e as sessoes.
        offboarding.stationInactivated(id, actorId, now);
    }

    private Station load(StationId id) {
        Objects.requireNonNull(id, "Id do posto nao pode ser nulo.");

        return repository.findById(id)
                .orElseThrow(() -> new StationNotFoundException(id));
    }

    private static StationAuditEntry audit(
            Station station,
            Action action,
            UUID actorId,
            String details,
            Instant at
    ) {
        return new StationAuditEntry(station.getId(), action, actorId, details, at);
    }

    private static void requireActor(UUID actorId) {
        Objects.requireNonNull(actorId, "Ator da operacao nao pode ser nulo.");
    }
}
