package io.github.bisak.nightdim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

public class TimelineTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 21);
    private static final ZoneId ZONE = ZoneId.of("Europe/London");
    private static final Timeline.Place LONDON = new Timeline.Place(51.5074, -0.1278);
    private static final Timeline.Place SVALBARD = new Timeline.Place(78.22, 15.65);
    private static final Timeline.Rule AT_SUN = Timeline.Rule.sun(0);
    private static final long MIN = 60000L;
    private static final long EARLY = 6 * MIN;

    private final List<Timeline.Event> events = Timeline.around(DAY, ZONE, LONDON, AT_SUN, AT_SUN);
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
        List<Timeline.Event> shifted = Timeline.around(DAY, ZONE, LONDON,
                Timeline.Rule.sun(10 * MIN), Timeline.Rule.sun(-20 * MIN));
        assertEquals(sunrise.at + 10 * MIN, shifted.get(2).at);
        assertEquals(sunset.at - 20 * MIN, shifted.get(3).at);
    }

    @Test
    public void polarNightHasNoEvents() {
        assertTrue(Timeline.around(DAY, ZONE, SVALBARD, AT_SUN, AT_SUN).isEmpty());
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

    @Test
    public void fixedTimesNeedNoPlace() {
        List<Timeline.Event> fixed = Timeline.around(DAY, ZONE, null,
                Timeline.Rule.fixed(7 * 60), Timeline.Rule.fixed(22 * 60 + 30));
        assertEquals(6, fixed.size());
        assertEquals(at(DAY, 7, 0), fixed.get(2).at);
        assertFalse(fixed.get(2).on);
        assertEquals(at(DAY, 22, 30), fixed.get(3).at);
        assertTrue(fixed.get(3).on);
    }

    @Test
    public void fixedAndSunTimesMix() {
        List<Timeline.Event> mixed = Timeline.around(DAY, ZONE, LONDON, Timeline.Rule.fixed(7 * 60), AT_SUN);
        assertEquals(6, mixed.size());
        assertEquals(at(DAY, 7, 0), mixed.get(2).at);
        assertEquals(sunset.at, mixed.get(3).at);
    }

    @Test
    public void sunSideIsLeftOutWithoutPlaceOrSun() {
        Timeline.Rule on = Timeline.Rule.fixed(23 * 60);
        for (Timeline.Place place : new Timeline.Place[] {null, SVALBARD}) {
            List<Timeline.Event> only = Timeline.around(DAY, ZONE, place, AT_SUN, on);
            assertEquals(3, only.size());
            for (Timeline.Event e : only) assertTrue(e.on);
        }
    }

    @Test
    public void fixedTimeInClockChangeGapMovesForward() {
        LocalDate spring = LocalDate.of(2027, 3, 28);
        List<Timeline.Event> fixed = Timeline.around(spring, ZONE, null,
                Timeline.Rule.fixed(90), Timeline.Rule.fixed(22 * 60));
        assertEquals(at(spring, 2, 30), fixed.get(2).at);
        assertEquals(at(spring, 22, 0) - at(spring.minusDays(1), 22, 0), 23 * 60 * MIN);
    }

    @Test
    public void equalFixedTimesEndOn() {
        List<Timeline.Event> same = Timeline.around(DAY, ZONE, null,
                Timeline.Rule.fixed(22 * 60), Timeline.Rule.fixed(22 * 60));
        Timeline.Step step = Timeline.step(same, at(DAY, 22, 0), EARLY, 0);
        assertTrue(step.due.on);
        assertEquals(at(DAY.plusDays(1), 22, 0), step.next);
    }

    @Test
    public void eventsCloserThanSlackEndInLaterState() {
        List<Timeline.Event> close = Timeline.around(DAY, ZONE, null,
                Timeline.Rule.fixed(22 * 60 + 3), Timeline.Rule.fixed(22 * 60));
        Timeline.Step early = Timeline.step(close, at(DAY, 21, 55), EARLY, 0);
        assertTrue(early.due.on);
        assertEquals(at(DAY, 22, 3), early.next);
        Timeline.Step second = Timeline.step(close, at(DAY, 22, 3), EARLY, early.due.at);
        assertFalse(second.due.on);
    }

    private static long at(LocalDate date, int hour, int minute) {
        return ZonedDateTime.of(date, java.time.LocalTime.of(hour, minute), ZONE).toInstant().toEpochMilli();
    }
}
