package io.github.bisak.nightdim;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

final class Timeline {
    static final long RECHECK_MS = 12 * 60 * 60 * 1000L;

    private Timeline() {}

    static final class Event {
        final long at;
        final boolean on;

        Event(long at, boolean on) {
            this.at = at;
            this.on = on;
        }
    }

    static final class Step {
        final Event due;
        final long next;

        Step(Event due, long next) {
            this.due = due;
            this.next = next;
        }
    }

    static List<Event> around(LocalDate today, double lat, double lon, long sunriseOffsetMs, long sunsetOffsetMs) {
        List<Event> events = new ArrayList<>();
        for (int d = -1; d <= 1; d++) {
            long[] sun = Sun.riseSet(today.plusDays(d), lat, lon);
            if (sun == null) continue;
            events.add(new Event(sun[0] + sunriseOffsetMs, false));
            events.add(new Event(sun[1] + sunsetOffsetMs, true));
        }
        events.sort((a, b) -> Long.compare(a.at, b.at));
        return events;
    }

    static Step step(List<Event> events, long now, long earlyMs, long appliedAt) {
        long horizon = now + earlyMs;
        long next = now + RECHECK_MS;
        Event latest = null;
        for (Event e : events) {
            if (e.at <= horizon) {
                latest = e;
            } else {
                next = e.at;
                break;
            }
        }
        return new Step(latest != null && latest.at > appliedAt ? latest : null, next);
    }
}
