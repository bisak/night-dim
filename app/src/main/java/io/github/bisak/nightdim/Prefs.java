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
    static final String CONFIRMED = "confirmed";
    static final String TESTING = "testing";
    static final String REFUSED = "refused";
    static final String TILE = "tile_added";

    static final int MAX_LEVEL = 100;
    static final int MAX_OFFSET_MIN = 120;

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

    static boolean validPlace(float lat, float lon) {
        return lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180;
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
