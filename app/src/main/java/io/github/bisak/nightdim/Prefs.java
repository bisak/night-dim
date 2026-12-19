package io.github.bisak.nightdim;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    static final String ON = "on";
    static final String APPLIED = "applied_event_at";
    static final String AUTO = "auto";
    static final String LAT = "lat";
    static final String LON = "lon";
    static final String LEVEL = "level";
    static final String SUNSET_OFFSET = "sunset_offset_min";
    static final String SUNRISE_OFFSET = "sunrise_offset_min";
    static final String ON_TIME = "on_time_min";
    static final String OFF_TIME = "off_time_min";
    static final String CONFIRMED = "confirmed";
    static final String TESTING = "testing";
    static final String REFUSED = "refused";
    static final String TILE = "tile_added";

    static final int MAX_LEVEL = 100;
    static final int MAX_OFFSET_MIN = 180;

    private Prefs() {}

    static SharedPreferences of(Context c) {
        return c.createDeviceProtectedStorageContext().getSharedPreferences("nightdim", Context.MODE_PRIVATE);
    }

    static boolean auto(Context c) {
        return of(c).getBoolean(AUTO, true);
    }

    static int level(Context c) {
        return of(c).getInt(LEVEL, MAX_LEVEL);
    }

    static boolean hasPlace(Context c) {
        SharedPreferences p = of(c);
        return p.contains(LAT) && p.contains(LON);
    }

    static Timeline.Rule onRule(Context c) {
        return rule(of(c), ON_TIME, SUNSET_OFFSET);
    }

    static Timeline.Rule offRule(Context c) {
        return rule(of(c), OFF_TIME, SUNRISE_OFFSET);
    }

    private static Timeline.Rule rule(SharedPreferences p, String timeKey, String offsetKey) {
        int time = p.getInt(timeKey, Timeline.NO_TIME);
        if (time >= 0 && time < Timeline.DAY_MIN) return Timeline.Rule.fixed(time);
        return Timeline.Rule.sun(p.getInt(offsetKey, 0) * 60000L);
    }

    static boolean needsPlace(Context c) {
        return onRule(c).followsSun() || offRule(c).followsSun();
    }

    static Timeline.Place place(Context c) {
        SharedPreferences p = of(c);
        return hasPlace(c) ? new Timeline.Place(p.getFloat(LAT, 0), p.getFloat(LON, 0)) : null;
    }

    static int parseTime(String text) {
        String[] parts = text.trim().split(":");
        if (parts.length != 2) return Timeline.NO_TIME;
        try {
            int hour = Integer.parseInt(parts[0]);
            int minute = Integer.parseInt(parts[1]);
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return Timeline.NO_TIME;
            return hour * 60 + minute;
        } catch (NumberFormatException e) {
            return Timeline.NO_TIME;
        }
    }

    static boolean validPlace(float lat, float lon) {
        return lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180;
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
