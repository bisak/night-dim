package io.github.bisak.nightdim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class TimelineTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 21);
    private static final double LAT = 51.5074;
    private static final double LON = -0.1278;
    private static final long MIN = 60000L;
    private static final long EARLY = 6 * MIN;

    private final List<Timeline.Event> events = Timeline.around(DAY, LAT, LON, 0, 0);
    private final Timeline.Event sunrise = events.get(2);
    private final Timeline.Event sunset = events.get(3);
    private final Timeline.Event nextSunrise = events.get(4);

    @Test
    public void eventsAlternateInOrder() {
        assertEquals(6, events.size());
        assertFalse(events.get(0).on);
        for (int i = 1; i < events.size(); i++) {
            assertTrue(events.get(i).at > events.get(i - 1).at);
            assertNotEquals(events.get(i - 1).on, events.get(i).on);
        }
    }

    @Test
    public void offsetsShiftSunriseAndSunset() {
        List<Timeline.Event> shifted = Timeline.around(DAY, LAT, LON, 10 * MIN, -20 * MIN);
        assertEquals(sunrise.at + 10 * MIN, shifted.get(2).at);
        assertEquals(sunset.at - 20 * MIN, shifted.get(3).at);
    }

    @Test
    public void polarNightHasNoEvents() {
        assertTrue(Timeline.around(DAY, 78.22, 15.65, 0, 0).isEmpty());
    }

    @Test
    public void alarmOnTimeAppliesEvent() {
        Timeline.Step step = Timeline.step(events, sunset.at, EARLY, sunrise.at);
        assertSame(sunset, step.due);
        assertEquals(nextSunrise.at, step.next);
    }

    @Test
    public void alarmEarlyWithinSlackAppliesEvent() {
        Timeline.Step step = Timeline.step(events, sunset.at - 5 * MIN, EARLY, sunrise.at);
        assertSame(sunset, step.due);
        assertEquals(nextSunrise.at, step.next);
    }

    @Test
    public void callerWithoutSlackWaitsForEvent() {
        Timeline.Step step = Timeline.step(events, sunset.at - 5 * MIN, 0, sunrise.at);
        assertNull(step.due);
        assertEquals(sunset.at, step.next);
    }

    @Test
    public void lateCallerAppliesOverdueEventOnce() {
        Timeline.Step late = Timeline.step(events, sunset.at + 3 * MIN, 0, sunrise.at);
        assertSame(sunset, late.due);
        Timeline.Step again = Timeline.step(events, sunset.at + 4 * MIN, 0, sunset.at);
        assertNull(again.due);
        assertEquals(nextSunrise.at, again.next);
    }

    @Test
    public void earlyAppliedEventIsNotUndoneOrRepeated() {
        Timeline.Step before = Timeline.step(events, sunset.at - 2 * MIN, 0, sunset.at);
        assertNull(before.due);
        assertEquals(sunset.at, before.next);
        Timeline.Step at = Timeline.step(events, sunset.at, EARLY, sunset.at);
        assertNull(at.due);
    }

    @Test
    public void firstRunAppliesCurrentState() {
        Timeline.Step step = Timeline.step(events, sunset.at + 60 * MIN, 0, 0);
        assertSame(sunset, step.due);
    }

    @Test
    public void noEventsMeansRecheckOnly() {
        Timeline.Step step = Timeline.step(new ArrayList<>(), 1000, EARLY, 0);
        assertNull(step.due);
        assertEquals(1000 + Timeline.RECHECK_MS, step.next);
    }
}
