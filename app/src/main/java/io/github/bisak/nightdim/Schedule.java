package io.github.bisak.nightdim;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.time.LocalDate;
import java.util.List;

final class Schedule {
    static final String TICK = "io.github.bisak.nightdim.TICK";
    static final long EARLY_MS = 6 * 60 * 1000L;
    private static final long FADE_MS = 4000;
    private static final long LATE_FADE_MS = 400;
    private static final long LATE_MS = 30000;
    private static final long WINDOW_MS = 5000;

    private Schedule() {}

    static boolean active(Context c) {
        return Dim.ready(c) && Prefs.auto(c) && Prefs.hasPlace(c);
    }

    static void reset(Context c) {
        Prefs.of(c).edit().remove(Prefs.APPLIED).commit();
    }

    static void sync(Context c, long earlyMs, Runnable done) {
        Dim.recover(c);
        AlarmManager alarms = c.getSystemService(AlarmManager.class);
        PendingIntent tick = PendingIntent.getBroadcast(c, 0,
                new Intent(c, EventReceiver.class).setAction(TICK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (!active(c)) {
            alarms.cancel(tick);
            if (done != null) done.run();
            return;
        }
        SharedPreferences prefs = Prefs.of(c);
        long now = System.currentTimeMillis();
        Timeline.Step step = Timeline.step(events(c), now, earlyMs, prefs.getLong(Prefs.APPLIED, 0));
        alarms.setWindow(AlarmManager.RTC_WAKEUP, step.next, WINDOW_MS, tick);
        if (step.due == null) {
            if (done != null) done.run();
            return;
        }
        prefs.edit().putLong(Prefs.APPLIED, step.due.at).commit();
        Dim.set(c, step.due.on, now - step.due.at > LATE_MS ? LATE_FADE_MS : FADE_MS, done);
    }

    static long upcoming(Context c, boolean on) {
        long now = System.currentTimeMillis();
        for (Timeline.Event e : events(c)) {
            if (e.at > now && e.on == on) return e.at;
        }
        return 0;
    }

    private static List<Timeline.Event> events(Context c) {
        SharedPreferences p = Prefs.of(c);
        return Timeline.around(LocalDate.now(), p.getFloat(Prefs.LAT, 0), p.getFloat(Prefs.LON, 0),
                p.getInt(Prefs.SUNRISE_OFFSET, 0) * 60000L, p.getInt(Prefs.SUNSET_OFFSET, 0) * 60000L);
    }
}
