package io.github.bisak.nightdim;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

final class Timeline {
    static final long RECHECK_MS = 12 * 60 * 60 * 1000L;
    static final int NO_TIME = -1;
    static final int DAY_MIN = 24 * 60;

    private Timeline() {}

    static final class Place {
        final double lat;
        final double lon;

        Place(double lat, double lon) {
            this.lat = lat;
            this.lon = lon;
        }
    }

    static final class Rule {
        final int minuteOfDay;
        final long offsetMs;

        private Rule(int minuteOfDay, long offsetMs) {
            this.minuteOfDay = minuteOfDay;
            this.offsetMs = offsetMs;
        }

        static Rule sun(long offsetMs) {
            return new Rule(NO_TIME, offsetMs);
        }

        static Rule fixed(int minuteOfDay) {
            return new Rule(minuteOfDay, 0);
        }

        boolean followsSun() {
            return minuteOfDay == NO_TIME;
        }
    }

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

    static List<Event> around(LocalDate today, ZoneId zone, Place place, Rule off, Rule on) {
        List<Event> events = new ArrayList<>();
        for (int d = -1; d <= 1; d++) {
            LocalDate date = today.plusDays(d);
            long[] sun = place == null ? null : Sun.riseSet(date, place.lat, place.lon);
            add(events, date, zone, off, sun == null ? null : sun[0], false);
            add(events, date, zone, on, sun == null ? null : sun[1], true);
        }
        events.sort((a, b) -> a.at != b.at ? Long.compare(a.at, b.at) : Boolean.compare(a.on, b.on));
        return events;
    }

    private static void add(List<Event> events, LocalDate date, ZoneId zone, Rule rule, Long sun, boolean on) {
        if (!rule.followsSun()) {
            long at = date.atTime(rule.minuteOfDay / 60, rule.minuteOfDay % 60).atZone(zone).toInstant().toEpochMilli();
            events.add(new Event(at, on));
        } else if (sun != null) {
            events.add(new Event(sun + rule.offsetMs, on));
        }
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
