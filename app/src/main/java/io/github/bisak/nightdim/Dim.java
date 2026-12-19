package io.github.bisak.nightdim;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

final class Dim {
    static final long TEST_MS = 5000;

    private static final String TAG = "NightDim";
    private static final String ACTIVE = "reduce_bright_colors_activated";
    private static final String LEVEL = "reduce_bright_colors_level";
    private static final String PERSIST = "reduce_bright_colors_persist_across_reboots";
    private static final long STEP_MS = 50;
    private static final long TEST_SETTLE_MS = 600;
    private static final int TEST_LEVEL = 50;

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final AtomicInteger LATEST = new AtomicInteger();
    private static volatile boolean testing;

    private Dim() {}

    @SuppressLint("DiscouragedApi")
    static boolean supported() {
        Resources system = Resources.getSystem();
        int id = system.getIdentifier("config_reduceBrightColorsAvailable", "bool", "android");
        return id != 0 && system.getBoolean(id);
    }

    static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED;
    }

    static boolean confirmed(Context c) {
        return Prefs.of(c).getBoolean(Prefs.CONFIRMED, false);
    }

    static boolean ready(Context c) {
        return supported() && allowed(c) && confirmed(c);
    }

    static boolean isOn(Context c) {
        return Prefs.of(c).getBoolean(Prefs.ON, false);
    }

    static boolean refused(Context c) {
        return Prefs.of(c).getBoolean(Prefs.REFUSED, false);
    }

    static boolean testing() {
        return testing;
    }

    static void confirm(Context c) {
        Prefs.of(c).edit().putBoolean(Prefs.CONFIRMED, true).apply();
    }

    static void setLevel(Context context, int level) {
        Context c = context.getApplicationContext();
        Prefs.of(c).edit().putInt(Prefs.LEVEL, level).apply();
        if (!ready(c) || !isOn(c)) return;
        WORKER.execute(() -> guarded(c, () -> Settings.Secure.putInt(c.getContentResolver(), LEVEL, Prefs.level(c))));
    }

    static void set(Context context, boolean on, long fadeMs, Runnable done) {
        Context c = context.getApplicationContext();
        if (!ready(c)) {
            if (done != null) done.run();
            return;
        }
        boolean was = isOn(c);
        Prefs.of(c).edit().putBoolean(Prefs.ON, on).apply();
        int ticket = LATEST.incrementAndGet();
        WORKER.execute(() -> {
            ContentResolver cr = c.getContentResolver();
            if (!guarded(c, () -> apply(cr, on, on != was, Prefs.level(c), fadeMs, ticket))) {
                Prefs.of(c).edit().putBoolean(Prefs.ON, was).remove(Prefs.APPLIED).apply();
            }
            if (done != null) done.run();
        });
    }

    static void test(Context context, Runnable done) {
        Context c = context.getApplicationContext();
        if (testing || !supported() || !allowed(c)) {
            done.run();
            return;
        }
        testing = true;
        Prefs.of(c).edit().putBoolean(Prefs.ON, false).putBoolean(Prefs.TESTING, true).commit();
        LATEST.incrementAndGet();
        WORKER.execute(() -> {
            ContentResolver cr = c.getContentResolver();
            guarded(c, () -> {
                Settings.Secure.putInt(cr, ACTIVE, 0);
                Settings.Secure.putInt(cr, PERSIST, 0);
                Settings.Secure.putInt(cr, LEVEL, TEST_LEVEL);
                SystemClock.sleep(TEST_SETTLE_MS);
                Settings.Secure.putInt(cr, ACTIVE, 1);
                SystemClock.sleep(TEST_MS);
            });
            guarded(c, () -> {
                Settings.Secure.putInt(cr, ACTIVE, 0);
                Settings.Secure.putInt(cr, LEVEL, Prefs.level(c));
            });
            Prefs.of(c).edit().remove(Prefs.TESTING).commit();
            testing = false;
            done.run();
        });
    }

    static void recover(Context context) {
        Context c = context.getApplicationContext();
        if (testing || !Prefs.of(c).getBoolean(Prefs.TESTING, false)) return;
        WORKER.execute(() -> {
            if (supported() && allowed(c)) {
                guarded(c, () -> Settings.Secure.putInt(c.getContentResolver(), ACTIVE, 0));
            }
            Prefs.of(c).edit().remove(Prefs.TESTING).commit();
        });
    }

    private static boolean guarded(Context c, Runnable writes) {
        SharedPreferences prefs = Prefs.of(c);
        try {
            writes.run();
            if (prefs.contains(Prefs.REFUSED)) prefs.edit().remove(Prefs.REFUSED).apply();
            return true;
        } catch (RuntimeException e) {
            Log.w(TAG, "The phone refused an Extra dim setting", e);
            prefs.edit().putBoolean(Prefs.REFUSED, true).apply();
            return false;
        }
    }

    private static void apply(ContentResolver cr, boolean on, boolean changed, int target, long fadeMs, int ticket) {
        if (on) {
            if (changed) Settings.Secure.putInt(cr, LEVEL, 0);
            Settings.Secure.putInt(cr, PERSIST, 1);
            Settings.Secure.putInt(cr, ACTIVE, 1);
            if (changed) ramp(cr, 0, target, fadeMs, ticket);
        } else {
            if (changed) ramp(cr, target, 0, fadeMs, ticket);
            Settings.Secure.putInt(cr, ACTIVE, 0);
        }
        Settings.Secure.putInt(cr, LEVEL, target);
    }

    private static void ramp(ContentResolver cr, int from, int to, long fadeMs, int ticket) {
        long start = SystemClock.elapsedRealtime();
        while (LATEST.get() == ticket) {
            long elapsed = SystemClock.elapsedRealtime() - start;
            if (elapsed >= fadeMs) return;
            Settings.Secure.putInt(cr, LEVEL, (int) (from + (to - from) * elapsed / fadeMs));
            SystemClock.sleep(STEP_MS);
        }
    }
}
