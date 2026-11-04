package br.com.fuelfinder.station.domain.valueobject;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class OpeningHoursTest {

    private static LocalTime at(String time) {
        return LocalTime.parse(time);
    }

    @Test
    void shouldBeOpenWithinDaytimeRange() {
        OpeningHours hours = OpeningHours.between(at("06:00"), at("22:00"));

        assertFalse(hours.isOpenAt(at("05:59")));
        assertTrue(hours.isOpenAt(at("06:00")));
        assertTrue(hours.isOpenAt(at("21:59")));
        assertFalse(hours.isOpenAt(at("22:00")));
    }

    @Test
    void shouldHandleRangePastMidnight() {
        OpeningHours hours = OpeningHours.between(at("18:00"), at("02:00"));

        assertTrue(hours.isOpenAt(at("23:30")));
        assertTrue(hours.isOpenAt(at("00:00")));
        assertTrue(hours.isOpenAt(at("01:59")));
        assertFalse(hours.isOpenAt(at("02:00")));
        assertFalse(hours.isOpenAt(at("12:00")));
        assertTrue(hours.isOpenAt(at("18:00")));
    }

    @Test
    void shouldAlwaysBeOpenFor24Hours() {
        OpeningHours hours = OpeningHours.twentyFourHours();

        assertTrue(hours.isOpenAt(at("03:00")));
        assertTrue(hours.isOpenAt(at("15:00")));
    }

    @Test
    void shouldRejectInconsistentHours() {
        assertThrows(
                IllegalArgumentException.class,
                () -> OpeningHours.between(at("08:00"), at("08:00"))
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new OpeningHours(false, at("08:00"), null)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new OpeningHours(true, at("08:00"), at("18:00"))
        );
    }
}
