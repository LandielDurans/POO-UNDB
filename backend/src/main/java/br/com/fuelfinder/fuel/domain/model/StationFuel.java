package br.com.fuelfinder.fuel.domain.model;

import br.com.fuelfinder.fuel.domain.enums.FuelType;
import br.com.fuelfinder.fuel.domain.exception.InvalidFuelStateException;
import br.com.fuelfinder.fuel.domain.valueobject.Justification;
import br.com.fuelfinder.fuel.domain.valueobject.PricePerLiter;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Um combustivel oferecido por um posto: preco atual e
 * disponibilidade. A disponibilidade e independente do
 * preco (2.18): indisponivel, o combustivel mantem o
 * ultimo preco e o historico.
 */
public final class StationFuel {

    private final UUID stationId;
    private final FuelType fuel;

    private PricePerLiter price;
    private Instant priceUpdatedAt;
    private Unavailability unavailability;
    private final long version;

    private StationFuel(
            UUID stationId,
            FuelType fuel,
            PricePerLiter price,
            Instant priceUpdatedAt,
            Unavailability unavailability,
            long version
    ) {
        this.stationId = Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");
        this.fuel = Objects.requireNonNull(fuel, "Combustivel nao pode ser nulo.");
        this.price = Objects.requireNonNull(price, "Preco nao pode ser nulo.");
        this.priceUpdatedAt = Objects.requireNonNull(
                priceUpdatedAt, "Data do preco nao pode ser nula."
        );
        this.unavailability = unavailability;
        this.version = version;
    }

    /**
     * O primeiro preco publicado passa a oferecer o
     * combustivel no posto.
     */
    public static StationFuel offer(
            UUID stationId,
            FuelType fuel,
            PricePerLiter price,
            Instant publishedAt
    ) {
        return new StationFuel(stationId, fuel, price, publishedAt, null, 0);
    }

    public static StationFuel reconstitute(
            UUID stationId,
            FuelType fuel,
            PricePerLiter price,
            Instant priceUpdatedAt,
            Unavailability unavailability,
            long version
    ) {
        return new StationFuel(stationId, fuel, price, priceUpdatedAt, unavailability, version);
    }

    /**
     * Publica um novo preco (pode ser o mesmo: confirma
     * que continua valendo) e devolve o anterior.
     */
    public PricePerLiter updatePrice(PricePerLiter newPrice, Instant publishedAt) {
        Objects.requireNonNull(newPrice, "Preco nao pode ser nulo.");
        Objects.requireNonNull(publishedAt, "Data nao pode ser nula.");

        PricePerLiter previous = price;

        this.price = newPrice;
        // Relogio um pouco atras da ultima gravacao: mantem a ordem.
        this.priceUpdatedAt = publishedAt.isBefore(priceUpdatedAt) ? priceUpdatedAt : publishedAt;

        return previous;
    }

    public void markUnavailable(Justification reason, Instant at) {
        Objects.requireNonNull(reason, "Motivo da indisponibilidade e obrigatorio.");
        Objects.requireNonNull(at, "Data nao pode ser nula.");

        if (unavailability != null) {
            throw new InvalidFuelStateException("Combustivel ja esta indisponivel.");
        }

        this.unavailability = new Unavailability(reason, at);
    }

    /**
     * Reativacao manual pelo gerente (2.18).
     */
    public void reactivate() {
        if (unavailability == null) {
            throw new InvalidFuelStateException("Combustivel ja esta disponivel.");
        }

        this.unavailability = null;
    }

    public boolean isAvailable() {
        return unavailability == null;
    }

    /**
     * Preco potencialmente desatualizado (2.24): sem
     * atualizacao ha staleAfter ou mais.
     */
    public boolean isStaleAt(Instant now, Duration staleAfter) {
        return !now.isBefore(priceUpdatedAt.plus(staleAfter));
    }

    public UUID getStationId() {
        return stationId;
    }

    public FuelType getFuel() {
        return fuel;
    }

    public PricePerLiter getPrice() {
        return price;
    }

    public Instant getPriceUpdatedAt() {
        return priceUpdatedAt;
    }

    public Optional<Unavailability> getUnavailability() {
        return Optional.ofNullable(unavailability);
    }

    public long getVersion() {
        return version;
    }

    public record Unavailability(Justification reason, Instant since) {

        public Unavailability {
            Objects.requireNonNull(reason, "Motivo nao pode ser nulo.");
            Objects.requireNonNull(since, "Data nao pode ser nula.");
        }
    }
}
