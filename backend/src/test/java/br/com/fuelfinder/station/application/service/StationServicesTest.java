package br.com.fuelfinder.station.application.service;

import br.com.fuelfinder.station.application.exception.CnpjAlreadyRegisteredException;
import br.com.fuelfinder.station.application.exception.StationNotFoundException;
import br.com.fuelfinder.station.application.model.StationAuditEntry;
import br.com.fuelfinder.station.application.model.StationView;
import br.com.fuelfinder.station.application.port.in.StationDetailsCommand;
import br.com.fuelfinder.station.application.port.out.StationRepository;
import br.com.fuelfinder.station.domain.enums.InactivationReason;
import br.com.fuelfinder.station.domain.enums.OperatingStatus;
import br.com.fuelfinder.station.domain.enums.StationStatus;
import br.com.fuelfinder.station.domain.model.Station;
import br.com.fuelfinder.station.domain.valueobject.Cnpj;
import br.com.fuelfinder.station.domain.valueobject.GeoPoint;
import br.com.fuelfinder.station.domain.valueobject.OpeningHours;
import br.com.fuelfinder.station.domain.valueobject.StationAddress;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class StationServicesTest {

    // 12:30 UTC = 09:30 em Sao Luis (UTC-3).
    private static final Instant NOW = Instant.parse("2026-11-03T12:30:00Z");
    private static final ZoneId SAO_LUIS = ZoneId.of("America/Fortaleza");
    private static final UUID ADMIN = UUID.randomUUID();

    private final StationRepository repository = mock(StationRepository.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private final StationAdministrationService admin =
            new StationAdministrationService(repository, clock);

    private final StationQueryService query =
            new StationQueryService(repository, clock, SAO_LUIS);

    @Test
    void shouldRegisterStationAndAuditCreation() {
        StationId id = admin.register(details(), ADMIN);

        ArgumentCaptor<Station> station = ArgumentCaptor.forClass(Station.class);
        ArgumentCaptor<StationAuditEntry> audit =
                ArgumentCaptor.forClass(StationAuditEntry.class);
        verify(repository).insert(station.capture(), audit.capture());

        assertEquals(id, station.getValue().getId());
        assertEquals(NOW, station.getValue().getCreatedAt());
        assertEquals(StationAuditEntry.Action.CREATED, audit.getValue().action());
        assertEquals(ADMIN, audit.getValue().actorId());
        assertEquals(id, audit.getValue().stationId());
    }

    @Test
    void shouldRejectCnpjOfAnotherActiveStation() {
        when(repository.existsActiveWithCnpj(any(), eq(null))).thenReturn(true);

        assertThrows(
                CnpjAlreadyRegisteredException.class,
                () -> admin.register(details(), ADMIN)
        );
        verify(repository, never()).insert(any(), any());
    }

    @Test
    void shouldAllowKeepingOwnCnpjOnUpdate() {
        Station existing = existing();
        when(repository.findById(existing.getId())).thenReturn(Optional.of(existing));

        admin.update(existing.getId(), details(), ADMIN);

        // O proprio posto e excluido da checagem de duplicidade.
        verify(repository).existsActiveWithCnpj(existing.getCnpj(), existing.getId());
        verify(repository).update(eq(existing), any());
    }

    @Test
    void shouldAuditClosureReasonAndInactivationNote() {
        Station existing = existing();
        when(repository.findById(existing.getId())).thenReturn(Optional.of(existing));

        admin.closeTemporarily(existing.getId(), "Falta de energia", ADMIN);
        admin.inactivate(existing.getId(), InactivationReason.OTHER, "Mudou de endereco", ADMIN);

        ArgumentCaptor<StationAuditEntry> audits =
                ArgumentCaptor.forClass(StationAuditEntry.class);
        verify(repository, times(2)).update(eq(existing), audits.capture());

        List<StationAuditEntry> entries = audits.getAllValues();
        assertEquals(StationAuditEntry.Action.TEMPORARILY_CLOSED, entries.get(0).action());
        assertEquals("Falta de energia", entries.get(0).details());
        assertEquals(StationAuditEntry.Action.INACTIVATED, entries.get(1).action());
        assertEquals("OTHER: Mudou de endereco", entries.get(1).details());
        assertEquals(StationStatus.INACTIVE, existing.getStatus());
    }

    @Test
    void shouldReportUnknownStation() {
        StationId unknown = StationId.newId();
        when(repository.findById(unknown)).thenReturn(Optional.empty());

        assertThrows(
                StationNotFoundException.class,
                () -> admin.reopen(unknown, ADMIN)
        );
    }

    @Test
    void shouldComputeOperatingStatusInStationTimezone() {
        // Abre as 10h locais: as 09:30 de Sao Luis ainda esta fechado,
        // embora em UTC ja sejam 12:30.
        Station opensAtTen = Station.register(
                StationId.newId(), "Posto Centro", Cnpj.of("11222333000181"), null,
                new StationAddress("Rua Grande, 1", "Sao Luis", "MA"),
                new GeoPoint(-2.53, -44.30),
                OpeningHours.between(LocalTime.of(10, 0), LocalTime.of(20, 0)),
                NOW.minusSeconds(3600)
        );
        when(repository.findById(opensAtTen.getId())).thenReturn(Optional.of(opensAtTen));

        StationView view = query.findById(opensAtTen.getId(), false).orElseThrow();

        assertEquals(OperatingStatus.CLOSED, view.operatingStatus());
    }

    @Test
    void shouldHideInactiveStationFromPublicLookup() {
        Station inactive = existing();
        inactive.inactivate(InactivationReason.DUPLICATE_REGISTRATION, null, NOW);
        when(repository.findById(inactive.getId())).thenReturn(Optional.of(inactive));

        assertTrue(query.findById(inactive.getId(), false).isEmpty());
        assertTrue(query.findById(inactive.getId(), true).isPresent());
    }

    @Test
    void shouldValidateQueryLimits() {
        GeoPoint origin = new GeoPoint(-2.53, -44.30);

        assertThrows(IllegalArgumentException.class, () -> query.search(null, -1, 20, false));
        assertThrows(IllegalArgumentException.class, () -> query.search(null, 0, 51, false));
        assertThrows(IllegalArgumentException.class, () -> query.search("x".repeat(101), 0, 20, false));
        assertThrows(IllegalArgumentException.class, () -> query.nearby(origin, 0, 20));
        assertThrows(IllegalArgumentException.class, () -> query.nearby(origin, 50_001, 20));
        assertThrows(IllegalArgumentException.class, () -> query.nearby(origin, 1000, 51));
        verifyNoInteractions(repository);
    }

    @Test
    void shouldTreatBlankSearchAsListAll() {
        when(repository.search(null, false, 20, 10)).thenReturn(List.of());
        when(repository.count(null, false)).thenReturn(25L);

        var page = query.search("   ", 2, 10, false);

        assertEquals(25, page.total());
        verify(repository).search(null, false, 20, 10);
    }

    private static StationDetailsCommand details() {
        return new StationDetailsCommand(
                "Posto Litoraneo",
                Cnpj.of("11222333000181"),
                "Ipiranga",
                new StationAddress("Av. Litoranea, 1000", "Sao Luis", "MA"),
                new GeoPoint(-2.4945, -44.2470),
                OpeningHours.twentyFourHours()
        );
    }

    private static Station existing() {
        return Station.register(
                StationId.newId(), "Posto Antigo", Cnpj.of("11222333000181"), null,
                new StationAddress("Rua Antiga, 1", "Sao Luis", "MA"),
                new GeoPoint(-2.53, -44.30),
                OpeningHours.twentyFourHours(),
                NOW.minusSeconds(3600)
        );
    }
}
