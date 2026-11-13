package br.com.fuelfinder.fuel.application.service;

import br.com.fuelfinder.fuel.application.exception.FuelNotOfferedException;
import br.com.fuelfinder.fuel.application.exception.FuelStationNotFoundException;
import br.com.fuelfinder.fuel.application.exception.FuelUnavailableException;
import br.com.fuelfinder.fuel.application.model.FuelAuditEntry;
import br.com.fuelfinder.fuel.application.model.FuelEstimate;
import br.com.fuelfinder.fuel.application.model.FuelView;
import br.com.fuelfinder.fuel.application.model.PriceChange;
import br.com.fuelfinder.fuel.application.port.in.QueryStationFuelsUseCase;
import br.com.fuelfinder.fuel.application.port.out.FuelStations;
import br.com.fuelfinder.fuel.application.port.out.StationFuelRepository;
import br.com.fuelfinder.fuel.domain.enums.FuelType;
import br.com.fuelfinder.fuel.domain.model.StationFuel;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

public final class StationFuelQueryService implements QueryStationFuelsUseCase {

    private static final BigDecimal MIN_AMOUNT = BigDecimal.ONE;
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("10000");

    private final StationFuelRepository repository;
    private final FuelStations stations;
    private final Duration staleAfter;
    private final Clock clock;

    public StationFuelQueryService(
            StationFuelRepository repository,
            FuelStations stations,
            Duration staleAfter,
            Clock clock
    ) {
        this.repository = Objects.requireNonNull(repository);
        this.stations = Objects.requireNonNull(stations);
        this.staleAfter = Objects.requireNonNull(staleAfter);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public List<FuelView> menu(UUID stationId) {
        requireActiveStation(stationId);
        Instant now = clock.instant();

        return repository.findAll(stationId).stream()
                .sorted(Comparator.comparing(StationFuel::getFuel))
                .map(fuel -> view(fuel, now))
                .toList();
    }

    @Override
    public Map<UUID, List<FuelView>> currentFuels(Collection<UUID> stationIds) {
        Objects.requireNonNull(stationIds, "Postos nao podem ser nulos.");

        if (stationIds.isEmpty()) {
            return Map.of();
        }

        Instant now = clock.instant();

        return repository.findAllByStations(stationIds).stream()
                .sorted(Comparator.comparing(StationFuel::getFuel))
                .collect(Collectors.groupingBy(
                        StationFuel::getStationId,
                        Collectors.mapping(fuel -> view(fuel, now), Collectors.toList())
                ));
    }

    @Override
    public List<PriceChange> history(UUID stationId, FuelType fuel, int days) {
        Objects.requireNonNull(fuel, "Combustivel nao pode ser nulo.");

        if (days < 1 || days > MAX_HISTORY_DAYS) {
            throw new IllegalArgumentException(
                    "Periodo deve ser de 1 a " + MAX_HISTORY_DAYS + " dias."
            );
        }

        requireActiveStation(stationId);

        return repository.history(stationId, fuel, clock.instant().minus(Duration.ofDays(days)));
    }

    @Override
    public FuelEstimate estimate(UUID stationId, FuelType fuel, BigDecimal amount) {
        Objects.requireNonNull(fuel, "Combustivel nao pode ser nulo.");
        Objects.requireNonNull(amount, "Valor nao pode ser nulo.");

        if (amount.compareTo(MIN_AMOUNT) < 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Valor deve estar entre R$ 1 e R$ 10.000.");
        }

        if (amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Valor deve ter no maximo 2 casas decimais.");
        }

        requireActiveStation(stationId);

        StationFuel stationFuel = repository.find(stationId, fuel)
                .orElseThrow(FuelNotOfferedException::new);

        // Indisponivel nao entra no calculo como se estivesse
        // disponivel (2.18).
        if (!stationFuel.isAvailable()) {
            throw new FuelUnavailableException();
        }

        // Para baixo: o resultado e "aproximadamente" e nao
        // promete mais litros do que o valor paga.
        BigDecimal liters = amount.divide(stationFuel.getPrice().value(), 2, RoundingMode.DOWN);

        return new FuelEstimate(
                view(stationFuel, clock.instant()),
                amount.setScale(2, RoundingMode.UNNECESSARY),
                liters
        );
    }

    @Override
    public List<FuelAuditEntry> audit(UUID stationId, int page, int size) {
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");

        if (page < 0) {
            throw new IllegalArgumentException("Pagina nao pode ser negativa.");
        }

        if (size < 1 || size > MAX_AUDIT_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "Tamanho da pagina deve estar entre 1 e " + MAX_AUDIT_PAGE_SIZE + "."
            );
        }

        return repository.findAudit(stationId, page * size, size);
    }

    private void requireActiveStation(UUID stationId) {
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");

        if (stations.findActive(stationId).isEmpty()) {
            throw new FuelStationNotFoundException();
        }
    }

    private FuelView view(StationFuel fuel, Instant now) {
        return new FuelView(fuel, fuel.isStaleAt(now, staleAfter));
    }
}
