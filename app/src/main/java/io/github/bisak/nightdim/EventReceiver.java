package io.github.bisak.nightdim;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;

public class EventReceiver extends BroadcastReceiver {
    private static final String ON_TIME = "on_time";
    private static final String OFF_TIME = "off_time";
    private static final String SUN = "sun";

    @SuppressLint("UnsafeProtectedBroadcastReceiver")
    @Override
    public void onReceive(Context c, Intent intent) {
        Bundle extras = intent.getExtras();
        boolean configured = extras != null && configure(Prefs.of(c).edit(), extras);
        if (configured || Intent.ACTION_TIMEZONE_CHANGED.equals(intent.getAction())) Schedule.reset(c);
        PendingResult result = goAsync();
        Schedule.sync(c, Schedule.EARLY_MS, result::finish);
    }

    private static boolean configure(SharedPreferences.Editor edit, Bundle extras) {
        boolean changed = false;
        if (extras.containsKey(Prefs.LAT) && extras.containsKey(Prefs.LON)
                && Prefs.validPlace(extras.getFloat(Prefs.LAT), extras.getFloat(Prefs.LON))) {
            edit.putFloat(Prefs.LAT, extras.getFloat(Prefs.LAT)).putFloat(Prefs.LON, extras.getFloat(Prefs.LON));
            changed = true;
        }
        if (extras.containsKey(Prefs.LEVEL)) {
            edit.putInt(Prefs.LEVEL, Prefs.clamp(extras.getInt(Prefs.LEVEL), 0, Prefs.MAX_LEVEL));
            changed = true;
        }
        for (String key : new String[] {Prefs.SUNSET_OFFSET, Prefs.SUNRISE_OFFSET}) {
            if (extras.containsKey(key)) {
                edit.putInt(key, Prefs.clamp(extras.getInt(key), -Prefs.MAX_OFFSET_MIN, Prefs.MAX_OFFSET_MIN));
                changed = true;
            }
        }
        changed |= time(edit, extras, ON_TIME, Prefs.ON_TIME);
        changed |= time(edit, extras, OFF_TIME, Prefs.OFF_TIME);
        if (extras.containsKey(Prefs.AUTO)) {
            edit.putBoolean(Prefs.AUTO, extras.getBoolean(Prefs.AUTO));
            changed = true;
        }
        if (changed) edit.commit();
        return changed;
    }

    private static boolean time(SharedPreferences.Editor edit, Bundle extras, String extra, String key) {
        String text = extras.getString(extra);
        if (text == null) return false;
        if (SUN.equals(text.trim())) {
            edit.remove(key);
            return true;
        }
        int minuteOfDay = Prefs.parseTime(text);
        if (minuteOfDay == Timeline.NO_TIME) return false;
        edit.putInt(key, minuteOfDay);
        return true;
    }
}
