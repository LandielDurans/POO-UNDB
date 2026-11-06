package br.com.fuelfinder.fuel.domain;

import br.com.fuelfinder.fuel.domain.enums.FuelType;
import br.com.fuelfinder.fuel.domain.enums.OperationalReason;
import br.com.fuelfinder.fuel.domain.exception.InvalidFuelStateException;
import br.com.fuelfinder.fuel.domain.model.StationFuel;
import br.com.fuelfinder.fuel.domain.valueobject.Justification;
import br.com.fuelfinder.fuel.domain.valueobject.PricePerLiter;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FuelDomainTest {

    private static final Instant NOW = Instant.parse("2026-11-05T12:00:00Z");
    private static final Duration FIFTEEN_DAYS = Duration.ofDays(15);

    @Test
    void shouldAcceptPricesWithUpToThreeDecimals() {
        assertEquals(new BigDecimal("5.899"), PricePerLiter.of("5.899").value());
        assertEquals(new BigDecimal("5.800"), PricePerLiter.of("5.8").value());
        assertEquals(new BigDecimal("99.999"), PricePerLiter.of("99.999").value());
        assertEquals(PricePerLiter.of("5.8"), PricePerLiter.of("5.800"));

        assertThrows(IllegalArgumentException.class, () -> PricePerLiter.of("0"));
        assertThrows(IllegalArgumentException.class, () -> PricePerLiter.of("-1"));
        assertThrows(IllegalArgumentException.class, () -> PricePerLiter.of("5.8999"));
        assertThrows(IllegalArgumentException.class, () -> PricePerLiter.of("100"));
    }

    @Test
    void shouldRequireDescriptionForOtherReason() {
        assertThrows(IllegalArgumentException.class, () -> Justification.of(OperationalReason.OTHER, " "));
        assertThrows(IllegalArgumentException.class,
                () -> Justification.of(OperationalReason.MAINTENANCE, "x".repeat(301)));

        assertEquals("OTHER: Bomba trocada", Justification.of(OperationalReason.OTHER, "  Bomba   trocada ").describe());
        assertEquals("MAINTENANCE", Justification.of(OperationalReason.MAINTENANCE, null).describe());
    }

    @Test
    void shouldKeepPriceWhileUnavailableAndReactivateManually() {
        StationFuel fuel = offered();
        Justification shortage = Justification.of(OperationalReason.TEMPORARY_SHORTAGE, null);

        fuel.markUnavailable(shortage, NOW);

        assertFalse(fuel.isAvailable());
        assertEquals(PricePerLiter.of("5.80"), fuel.getPrice());
        assertEquals(shortage, fuel.getUnavailability().orElseThrow().reason());
        assertThrows(InvalidFuelStateException.class, () -> fuel.markUnavailable(shortage, NOW));

        // O preco pode ser atualizado mesmo indisponivel (2.18).
        fuel.updatePrice(PricePerLiter.of("5.90"), NOW.plusSeconds(60));
        assertFalse(fuel.isAvailable());

        fuel.reactivate();

        assertTrue(fuel.isAvailable());
        assertThrows(InvalidFuelStateException.class, fuel::reactivate);
    }

    @Test
    void shouldReturnPreviousPriceAndKeepTimestampsInOrder() {
        StationFuel fuel = offered();

        assertEquals(PricePerLiter.of("5.80"), fuel.updatePrice(PricePerLiter.of("5.99"), NOW.plusSeconds(10)));
        assertEquals(PricePerLiter.of("5.99"), fuel.getPrice());

        // Relogio atrasado nao volta a data do preco.
        fuel.updatePrice(PricePerLiter.of("6.09"), NOW);
        assertEquals(NOW.plusSeconds(10), fuel.getPriceUpdatedAt());
    }

    @Test
    void shouldBecomeStaleAfterFifteenDaysWithoutUpdate() {
        StationFuel fuel = offered();

        assertFalse(fuel.isStaleAt(NOW.plus(FIFTEEN_DAYS).minusSeconds(1), FIFTEEN_DAYS));
        assertTrue(fuel.isStaleAt(NOW.plus(FIFTEEN_DAYS), FIFTEEN_DAYS));

        fuel.updatePrice(PricePerLiter.of("5.80"), NOW.plus(FIFTEEN_DAYS));
        assertFalse(fuel.isStaleAt(NOW.plus(FIFTEEN_DAYS), FIFTEEN_DAYS));
    }

    private static StationFuel offered() {
        return StationFuel.offer(UUID.randomUUID(), FuelType.ETHANOL, PricePerLiter.of("5.80"), NOW);
    }
}
