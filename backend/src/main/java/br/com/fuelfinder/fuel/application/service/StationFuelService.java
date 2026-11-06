package br.com.fuelfinder.fuel.application.service;

import br.com.fuelfinder.fuel.application.exception.FuelNotOfferedException;
import br.com.fuelfinder.fuel.application.exception.FuelStationNotFoundException;
import br.com.fuelfinder.fuel.application.exception.PriceOutOfRangeException;
import br.com.fuelfinder.fuel.application.model.FuelAuditEntry;
import br.com.fuelfinder.fuel.application.model.FuelAuditEntry.Action;
import br.com.fuelfinder.fuel.application.model.FuelStation;
import br.com.fuelfinder.fuel.application.model.FuelView;
import br.com.fuelfinder.fuel.application.model.PriceChange;
import br.com.fuelfinder.fuel.application.model.PriceUpdate;
import br.com.fuelfinder.fuel.application.plausibility.PlausibilityCheck;
import br.com.fuelfinder.fuel.application.plausibility.PlausibilityPolicy;
import br.com.fuelfinder.fuel.application.port.in.ManageStationFuelsUseCase;
import br.com.fuelfinder.fuel.application.port.in.PublishPriceCommand;
import br.com.fuelfinder.fuel.application.port.out.FuelStations;
import br.com.fuelfinder.fuel.application.port.out.StationFuelRepository;
import br.com.fuelfinder.fuel.domain.enums.FuelType;
import br.com.fuelfinder.fuel.domain.model.StationFuel;
import br.com.fuelfinder.fuel.domain.valueobject.Justification;
import br.com.fuelfinder.fuel.domain.valueobject.PricePerLiter;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class StationFuelService implements ManageStationFuelsUseCase {

    private final StationFuelRepository repository;
    private final FuelStations stations;
    private final PlausibilityPolicy plausibility;
    private final Duration staleAfter;
    private final Clock clock;

    public StationFuelService(
            StationFuelRepository repository,
            FuelStations stations,
            PlausibilityPolicy plausibility,
            Duration staleAfter,
            Clock clock
    ) {
        this.repository = Objects.requireNonNull(repository);
        this.stations = Objects.requireNonNull(stations);
        this.plausibility = Objects.requireNonNull(plausibility);
        this.staleAfter = Objects.requireNonNull(staleAfter);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public PriceUpdate publishPrice(PublishPriceCommand command) {
        Objects.requireNonNull(command, "Comando nao pode ser nulo.");

        FuelStation station = activeStation(command.stationId());
        PricePerLiter price = PricePerLiter.of(command.price());
        Justification justification = command.justification() == null
                ? null
                : Justification.of(command.justification(), command.justificationNote());

        PlausibilityCheck check = plausibility.check(station, command.fuel(), price);
        Instant now = clock.instant();

        // Fora da faixa: nada e publicado ate a confirmacao,
        // mas a ocorrencia fica na auditoria (2.23).
        if (check.outOfRange() && !command.confirmOutlier()) {
            repository.audit(new FuelAuditEntry(
                    station.id(),
                    command.fuel(),
                    Action.OUTLIER_FLAGGED,
                    command.actorId(),
                    describe(price, check),
                    now
            ));

            throw new PriceOutOfRangeException(check, plausibility.maxDeviation());
        }

        Optional<StationFuel> current = repository.find(station.id(), command.fuel());
        StationFuel fuel;
        PricePerLiter previous = null;

        if (current.isPresent()) {
            fuel = current.get();
            previous = fuel.updatePrice(price, now);
        } else {
            fuel = StationFuel.offer(station.id(), command.fuel(), price, now);
        }

        PriceChange change = new PriceChange(
                station.id(),
                command.fuel(),
                previous,
                price,
                command.actorId(),
                fuel.getPriceUpdatedAt(),
                justification,
                check.outOfRange(),
                check.reference()
        );

        FuelAuditEntry confirmation = check.outOfRange()
                ? new FuelAuditEntry(
                        station.id(),
                        command.fuel(),
                        Action.OUTLIER_CONFIRMED,
                        command.actorId(),
                        describe(price, check),
                        now
                )
                : null;

        repository.savePrice(fuel, change, confirmation);

        return new PriceUpdate(view(fuel, now), check);
    }

    @Override
    public FuelView markUnavailable(
            UUID stationId,
            FuelType fuel,
            Justification reason,
            UUID actorId
    ) {
        Objects.requireNonNull(reason, "Motivo da indisponibilidade e obrigatorio.");
        requireActor(actorId);

        StationFuel stationFuel = offered(stationId, fuel);
        Instant now = clock.instant();

        stationFuel.markUnavailable(reason, now);

        repository.saveAvailability(stationFuel, new FuelAuditEntry(
                stationId,
                fuel,
                Action.MARKED_UNAVAILABLE,
                actorId,
                reason.describe(),
                now
        ));

        return view(stationFuel, now);
    }

    @Override
    public FuelView reactivate(UUID stationId, FuelType fuel, UUID actorId) {
        requireActor(actorId);

        StationFuel stationFuel = offered(stationId, fuel);
        Instant now = clock.instant();

        stationFuel.reactivate();

        repository.saveAvailability(stationFuel, new FuelAuditEntry(
                stationId,
                fuel,
                Action.REACTIVATED,
                actorId,
                null,
                now
        ));

        return view(stationFuel, now);
    }

    private StationFuel offered(UUID stationId, FuelType fuel) {
        Objects.requireNonNull(fuel, "Combustivel nao pode ser nulo.");
        activeStation(stationId);

        return repository.find(stationId, fuel)
                .orElseThrow(FuelNotOfferedException::new);
    }

    private FuelStation activeStation(UUID stationId) {
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");

        return stations.findActive(stationId)
                .orElseThrow(FuelStationNotFoundException::new);
    }

    private FuelView view(StationFuel fuel, Instant now) {
        return new FuelView(fuel, fuel.isStaleAt(now, staleAfter));
    }

    private static String describe(PricePerLiter price, PlausibilityCheck check) {
        return "preco=" + price
                + ", referencia=" + check.reference().value().toPlainString()
                + " (" + check.reference().source() + ")"
                + ", desvio=" + check.deviationPercent().orElseThrow().toPlainString() + "%";
    }

    private static void requireActor(UUID actorId) {
        Objects.requireNonNull(actorId, "Ator da operacao nao pode ser nulo.");
    }
}
