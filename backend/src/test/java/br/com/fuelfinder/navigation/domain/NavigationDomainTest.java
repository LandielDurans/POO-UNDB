package br.com.fuelfinder.navigation.domain;

import br.com.fuelfinder.navigation.domain.enums.Maneuver;
import br.com.fuelfinder.navigation.domain.model.Route;
import br.com.fuelfinder.navigation.domain.model.RouteInstruction;
import br.com.fuelfinder.navigation.domain.valueobject.Coordinate;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NavigationDomainTest {

    private static final Coordinate A = new Coordinate(-2.5300, -44.3000);
    private static final Coordinate B = new Coordinate(-2.5240, -44.2940);

    @Test
    void shouldValidateCoordinateRangesWithoutEchoingValues() {
        IllegalArgumentException latitude = assertThrows(
                IllegalArgumentException.class,
                () -> new Coordinate(-91.123456, 0)
        );
        assertFalse(latitude.getMessage().contains("91.123456"));

        assertThrows(IllegalArgumentException.class, () -> new Coordinate(0, 180.5));
        assertThrows(IllegalArgumentException.class, () -> new Coordinate(Double.NaN, 0));
        assertDoesNotThrow(() -> new Coordinate(-90, 180));
    }

    @Test
    void shouldRedactCoordinateInToString() {
        String text = new Coordinate(-2.529877, -44.299277).toString();

        assertFalse(text.contains("2.529877"));
        assertFalse(text.contains("44.299277"));
    }

    @Test
    void shouldBuildRouteAndBoundingBox() {
        Route route = route(List.of(A, B), instruction(0, 1));

        assertEquals(List.of(-44.3000, -2.5300, -44.2940, -2.5240), route.boundingBox());
        assertEquals(2, route.geometry().size());
    }

    @Test
    void shouldDuplicateSinglePointGeometry() {
        // Origem e posto no mesmo ponto da rua.
        Route route = route(List.of(B), instruction(0, 0));

        assertEquals(List.of(B, B), route.geometry());
    }

    @Test
    void shouldCopyListsDefensively() {
        List<Coordinate> geometry = new ArrayList<>(List.of(A, B));
        Route route = route(geometry, instruction(0, 1));

        geometry.clear();

        assertEquals(2, route.geometry().size());
        assertThrows(UnsupportedOperationException.class, () -> route.geometry().add(A));
    }

    @Test
    void shouldRejectInconsistentRoutes() {
        assertThrows(IllegalArgumentException.class, () -> route(List.of(), instruction(0, 0)));
        assertThrows(IllegalArgumentException.class, () -> route(List.of(A, B), instruction(0, 2)));
        assertThrows(
                IllegalArgumentException.class,
                () -> new Route(-1, Duration.ZERO, List.of(A, B), List.of(instruction(0, 1)), null, null)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new Route(10, Duration.ofSeconds(-1), List.of(A, B), List.of(instruction(0, 1)), null, null)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new Route(10, Duration.ZERO, List.of(A, B), List.of(), null, null)
        );
    }

    @Test
    void shouldRejectInvalidInstructions() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new RouteInstruction("x", "", Maneuver.CONTINUE, 1, Duration.ZERO, 2, 1, null)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new RouteInstruction("x", "", Maneuver.CONTINUE, -1, Duration.ZERO, 0, 1, null)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new RouteInstruction("x", "", Maneuver.ENTER_ROUNDABOUT, 1, Duration.ZERO, 0, 1, 0)
        );
        assertEquals(
                "",
                new RouteInstruction("x", null, Maneuver.CONTINUE, 1, Duration.ZERO, 0, 1, null).streetName()
        );
    }

    private static Route route(List<Coordinate> geometry, RouteInstruction instruction) {
        return new Route(
                1250.4,
                Duration.ofSeconds(90),
                geometry,
                List.of(instruction),
                List.of("OpenStreetMap contributors"),
                null
        );
    }

    private static RouteInstruction instruction(int from, int to) {
        return new RouteInstruction(
                "Continue na Rua X", "Rua X", Maneuver.CONTINUE, 100, Duration.ofSeconds(10), from, to, null
        );
    }
}
