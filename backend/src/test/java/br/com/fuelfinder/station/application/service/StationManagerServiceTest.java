package br.com.fuelfinder.station.application.service;

import br.com.fuelfinder.station.application.exception.NotAStationManagerException;
import br.com.fuelfinder.station.application.exception.StationHasNoManagerException;
import br.com.fuelfinder.station.application.exception.UserAlreadyManagesStationException;
import br.com.fuelfinder.station.application.model.StationAuditEntry;
import br.com.fuelfinder.station.application.port.out.ManagerAccounts;
import br.com.fuelfinder.station.application.port.out.ManagerAssignmentRepository;
import br.com.fuelfinder.station.application.port.out.StationRepository;
import br.com.fuelfinder.station.domain.enums.InactivationReason;
import br.com.fuelfinder.station.domain.enums.ManagerEndReason;
import br.com.fuelfinder.station.domain.exception.InvalidStationStateException;
import br.com.fuelfinder.station.domain.model.ManagerAssignment;
import br.com.fuelfinder.station.domain.model.Station;
import br.com.fuelfinder.station.domain.valueobject.Cnpj;
import br.com.fuelfinder.station.domain.valueobject.GeoPoint;
import br.com.fuelfinder.station.domain.valueobject.OpeningHours;
import br.com.fuelfinder.station.domain.valueobject.StationAddress;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class StationManagerServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-05T12:00:00Z");
    private static final UUID ADMIN = UUID.randomUUID();
    private static final UUID MANAGER = UUID.randomUUID();
    private static final UUID PREVIOUS = UUID.randomUUID();
    private static final String EMAIL = "gerente@example.com";

    private StationRepository stations;
    private ManagerAssignmentRepository assignments;
    private ManagerAccounts accounts;
    private StationManagerService service;
    private Station station;

    @BeforeEach
    void setUp() {
        stations = mock(StationRepository.class);
        assignments = mock(ManagerAssignmentRepository.class);
        accounts = mock(ManagerAccounts.class);
        service = new StationManagerService(stations, assignments, accounts, Clock.fixed(NOW, ZoneOffset.UTC));

        station = Station.register(
                StationId.newId(), "Posto Litoraneo", Cnpj.of("11222333000181"), null,
                new StationAddress("Av. Litoranea, 1000", "Sao Luis", "MA"),
                new GeoPoint(-2.4945, -44.247), OpeningHours.twentyFourHours(), NOW.minusSeconds(60)
        );

        when(stations.findById(station.getId())).thenReturn(Optional.of(station));
        when(accounts.findAssignable(EMAIL)).thenReturn(MANAGER);
        when(assignments.findActiveByUser(MANAGER)).thenReturn(Optional.empty());
        when(assignments.findActiveByStation(station.getId())).thenReturn(Optional.empty());
    }

    @Test
    void shouldAssignFirstManager() {
        service.assign(station.getId(), EMAIL, null, null, ADMIN);

        ArgumentCaptor<ManagerAssignment> created = ArgumentCaptor.forClass(ManagerAssignment.class);
        verify(assignments).insert(created.capture());
        assertEquals(MANAGER, created.getValue().getUserId());
        assertEquals(ADMIN, created.getValue().getAssignedBy());
        assertTrue(created.getValue().isActive());

        verify(accounts).grantRole(MANAGER);
        verify(accounts, never()).revokeRole(any());
        assertEquals(StationAuditEntry.Action.MANAGER_ASSIGNED, audited().action());
    }

    @Test
    void shouldReplaceManagerEndingThePreviousLinkFirst() {
        ManagerAssignment previous = ManagerAssignment.assign(station.getId(), PREVIOUS, ADMIN, NOW.minusSeconds(30));
        when(assignments.findActiveByStation(station.getId())).thenReturn(Optional.of(previous));

        // Sem motivo, nada muda.
        assertThrows(IllegalArgumentException.class,
                () -> service.assign(station.getId(), EMAIL, null, null, ADMIN));
        assertThrows(IllegalArgumentException.class,
                () -> service.assign(station.getId(), EMAIL, ManagerEndReason.STATION_INACTIVATED, null, ADMIN));
        verify(assignments, never()).insert(any());

        service.assign(station.getId(), EMAIL, ManagerEndReason.ROLE_CHANGE, null, ADMIN);

        assertFalse(previous.isActive());
        assertEquals(ManagerEndReason.ROLE_CHANGE, previous.getEnding().orElseThrow().reason());

        InOrder order = inOrder(assignments, accounts);
        order.verify(assignments).end(previous);
        order.verify(accounts).revokeRole(PREVIOUS);
        order.verify(assignments).insert(any());
        order.verify(accounts).grantRole(MANAGER);

        StationAuditEntry audit = audited();
        assertEquals(StationAuditEntry.Action.MANAGER_REPLACED, audit.action());
        assertTrue(audit.details().contains("anterior=" + PREVIOUS));
        assertTrue(audit.details().contains("motivo=ROLE_CHANGE"));
    }

    @Test
    void shouldRefuseAccountThatAlreadyManagesAStationOrInactiveStation() {
        when(assignments.findActiveByUser(MANAGER)).thenReturn(Optional.of(
                ManagerAssignment.assign(StationId.newId(), MANAGER, ADMIN, NOW)
        ));

        assertThrows(UserAlreadyManagesStationException.class,
                () -> service.assign(station.getId(), EMAIL, null, null, ADMIN));

        station.inactivate(InactivationReason.PERMANENTLY_CLOSED, null, NOW);

        assertThrows(InvalidStationStateException.class,
                () -> service.assign(station.getId(), EMAIL, null, null, ADMIN));
        verify(accounts, never()).grantRole(any());
    }

    @Test
    void shouldRemoveManagerWithAManualReason() {
        assertThrows(StationHasNoManagerException.class,
                () -> service.remove(station.getId(), ManagerEndReason.FIRED, null, ADMIN));

        ManagerAssignment current = ManagerAssignment.assign(station.getId(), MANAGER, ADMIN, NOW.minusSeconds(30));
        when(assignments.findActiveByStation(station.getId())).thenReturn(Optional.of(current));

        assertThrows(IllegalArgumentException.class,
                () -> service.remove(station.getId(), ManagerEndReason.REPLACED, null, ADMIN));
        assertThrows(IllegalArgumentException.class,
                () -> service.remove(station.getId(), ManagerEndReason.OTHER, " ", ADMIN));

        service.remove(station.getId(), ManagerEndReason.FIRED, null, ADMIN);

        verify(accounts).revokeRole(MANAGER);
        assertEquals(StationAuditEntry.Action.MANAGER_REMOVED, audited().action());
    }

    @Test
    void shouldEndLinkWhenStationIsInactivated() {
        service.stationInactivated(station.getId(), ADMIN, NOW);
        verifyNoInteractions(accounts);

        ManagerAssignment current = ManagerAssignment.assign(station.getId(), MANAGER, ADMIN, NOW.minusSeconds(30));
        when(assignments.findActiveByStation(station.getId())).thenReturn(Optional.of(current));

        service.stationInactivated(station.getId(), ADMIN, NOW);

        assertEquals(ManagerEndReason.STATION_INACTIVATED, current.getEnding().orElseThrow().reason());
        verify(accounts).revokeRole(MANAGER);
    }

    @Test
    void shouldResolveOnlyTheManagersOwnStation() {
        assertThrows(NotAStationManagerException.class, () -> service.stationOf(MANAGER));

        when(assignments.findActiveByUser(MANAGER)).thenReturn(Optional.of(
                ManagerAssignment.assign(station.getId(), MANAGER, ADMIN, NOW)
        ));

        assertEquals(station.getId(), service.stationOf(MANAGER));
    }

    private StationAuditEntry audited() {
        ArgumentCaptor<StationAuditEntry> audit = ArgumentCaptor.forClass(StationAuditEntry.class);
        verify(assignments).audit(audit.capture());
        return audit.getValue();
    }
}
