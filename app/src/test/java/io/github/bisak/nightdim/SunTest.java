package io.github.bisak.nightdim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

public class SunTest {
    private static final ZoneId LONDON = ZoneId.of("Europe/London");
    private static final double LAT = 51.5074;
    private static final double LON = -0.1278;
    private static final long FIVE_MINUTES = 5 * 60000L;

    @Test
    public void winterSolsticeInLondon() {
        LocalDate day = LocalDate.of(2026, 12, 21);
        long[] sun = Sun.riseSet(day, LAT, LON);
        assertEquals(at(day, 8, 4), sun[0], FIVE_MINUTES);
        assertEquals(at(day, 15, 53), sun[1], FIVE_MINUTES);
    }

    @Test
    public void summerSolsticeInLondon() {
        LocalDate day = LocalDate.of(2026, 6, 21);
        long[] sun = Sun.riseSet(day, LAT, LON);
        assertEquals(at(day, 4, 43), sun[0], FIVE_MINUTES);
        assertEquals(at(day, 21, 21), sun[1], FIVE_MINUTES);
    }

    @Test
    public void equinoxDayIsAboutTwelveHours() {
        long[] sun = Sun.riseSet(LocalDate.of(2026, 3, 20), LAT, LON);
        assertEquals(12 * 60 + 10, (sun[1] - sun[0]) / 60000.0, 6);
    }

    @Test
    public void southernHemisphereSummerIsInDecember() {
        long[] december = Sun.riseSet(LocalDate.of(2026, 12, 21), -33.87, 151.21);
        long[] june = Sun.riseSet(LocalDate.of(2026, 6, 21), -33.87, 151.21);
        assertEquals(14 * 60 + 25, (december[1] - december[0]) / 60000.0, 10);
        assertEquals(9 * 60 + 54, (june[1] - june[0]) / 60000.0, 10);
    }

    @Test
    public void polarNightHasNoSunrise() {
        assertNull(Sun.riseSet(LocalDate.of(2026, 12, 21), 78.22, 15.65));
    }

    @Test
    public void midnightSunHasNoSunset() {
        assertNull(Sun.riseSet(LocalDate.of(2026, 6, 21), 78.22, 15.65));
    }

    private static long at(LocalDate day, int hour, int minute) {
        return ZonedDateTime.of(day, LocalTime.of(hour, minute), LONDON).toInstant().toEpochMilli();
    }
}
