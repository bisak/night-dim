package io.github.bisak.nightdim;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.app.StatusBarManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.graphics.drawable.Icon;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.NumberPicker;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.Calendar;
import java.util.Date;
import java.util.List;

public class MainActivity extends Activity {
    private static final String PHASE = "phase";
    private static final String EDITING = "editing";
    private static final int OFFSET_STEP_MIN = 5;
    private static final int CONTENT_WIDTH_DP = 640;
    private static final int GUTTER_DP = 16;
    private static final long TOGGLE_FADE_MS = 400;
    private static final long POLL_MS = 1000;
    private static final long COPIED_MS = 2000;

    private static final int DEFAULT_ON_MIN = 22 * 60;
    private static final int DEFAULT_OFF_MIN = 7 * 60;

    private enum Phase { INTRO, RUNNING, ASK, NO_EFFECT }

    private static final class Side {
        final boolean on;
        final String timeKey;
        final String offsetKey;
        final int defaultTime;
        final int title;
        final int at;
        final int before;
        final int after;
        final int modeAt;
        final int modeOffset;

        Side(boolean on, String timeKey, String offsetKey, int defaultTime, int title, int at, int before,
                int after, int modeAt, int modeOffset) {
            this.on = on;
            this.timeKey = timeKey;
            this.offsetKey = offsetKey;
            this.defaultTime = defaultTime;
            this.title = title;
            this.at = at;
            this.before = before;
            this.after = after;
            this.modeAt = modeAt;
            this.modeOffset = modeOffset;
        }
    }

    private static final Side ON_SIDE = new Side(true, Prefs.ON_TIME, Prefs.SUNSET_OFFSET, DEFAULT_ON_MIN,
            R.string.on_title, R.string.at_sunset, R.string.before_sunset, R.string.after_sunset,
            R.string.mode_sunset, R.string.mode_sunset_offset);
    private static final Side OFF_SIDE = new Side(false, Prefs.OFF_TIME, Prefs.SUNRISE_OFFSET, DEFAULT_OFF_MIN,
            R.string.off_title, R.string.at_sunrise, R.string.before_sunrise, R.string.after_sunrise,
            R.string.mode_sunrise, R.string.mode_sunrise_offset);

    private final Handler main = new Handler(Looper.getMainLooper());
    private final SharedPreferences.OnSharedPreferenceChangeListener watcher = (p, key) -> render();
    private final Runnable poll = this::render;

    private SharedPreferences prefs;
    private Phase phase = Phase.INTRO;
    private boolean editing;
    private boolean locating;
    private boolean rendering;
    private int pending;
    private int placeError;
    private Dialog dialog;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = Prefs.of(this);
        if (state != null) {
            phase = Phase.valueOf(state.getString(PHASE, Phase.INTRO.name()));
            editing = state.getBoolean(EDITING);
        }
        drawBehindSystemBars();
        setContentView(R.layout.main);
        View content = findViewById(R.id.content);
        findViewById(R.id.scroll).setOnApplyWindowInsetsListener((scroll, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            int width = getResources().getConfiguration().screenWidthDp;
            int side = dp(Math.max(GUTTER_DP, (width - CONTENT_WIDTH_DP) / 2));
            scroll.setPadding(0, bars.top, 0, 0);
            content.setPadding(side + bars.left, 0, side + bars.right, dp(GUTTER_DP) + bars.bottom);
            return insets;
        });
        this.<TextView>findViewById(R.id.version).setText(getString(R.string.version, BuildConfig.VERSION_NAME));

        click(R.id.unsupported_link, v -> open(R.string.url_phones));
        click(R.id.permission_link, v -> open(R.string.url_setup));
        click(R.id.about_link, v -> open(R.string.url_home));
        click(R.id.permission_copy, this::copyCommand);
        click(R.id.test_primary, v -> onTestPrimary());
        click(R.id.test_secondary, v -> onTestSecondary());
        this.<Switch>findViewById(R.id.dim).setOnCheckedChangeListener((v, checked) -> {
            if (!rendering) Dim.set(this, checked, TOGGLE_FADE_MS, null);
        });
        click(R.id.battery_allow, v -> requestBatteryExemption());
        click(R.id.tile_add, v -> requestTile());
        this.<Switch>findViewById(R.id.auto).setOnCheckedChangeListener((v, checked) -> {
            if (rendering) return;
            prefs.edit().putBoolean(Prefs.AUTO, checked).commit();
            reschedule();
        });
        click(R.id.place_locate, v -> locate());
        click(R.id.place_edit, v -> onPlaceEdit());
        click(R.id.on_row, v -> chooseMode(ON_SIDE));
        click(R.id.off_row, v -> chooseMode(OFF_SIDE));
        this.<SeekBar>findViewById(R.id.level).setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) Dim.setLevel(MainActivity.this, progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {}

            @Override
            public void onStopTrackingTouch(SeekBar bar) {}
        });
    }

    @SuppressWarnings("deprecation")
    private void drawBehindSystemBars() {
        getWindow().setDecorFitsSystemWindows(false);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(PHASE, phase.name());
        state.putBoolean(EDITING, editing);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (phase == Phase.RUNNING && !Dim.testing()) phase = Phase.ASK;
        prefs.registerOnSharedPreferenceChangeListener(watcher);
        Schedule.sync(this, 0, null);
        render();
    }

    @Override
    protected void onPause() {
        super.onPause();
        prefs.unregisterOnSharedPreferenceChangeListener(watcher);
        main.removeCallbacks(poll);
    }

    @Override
    protected void onDestroy() {
        if (dialog != null) dialog.dismiss();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            locate();
        } else {
            placeError = R.string.place_error_denied;
            render();
        }
    }

    private void render() {
        boolean supported = Dim.supported();
        boolean allowed = Dim.allowed(this);
        boolean confirmed = Dim.confirmed(this);
        show(R.id.refused, Dim.refused(this));
        show(R.id.state_unsupported, !supported);
        show(R.id.state_permission, supported && !allowed);
        show(R.id.state_test, supported && allowed && !confirmed);
        show(R.id.ready, supported && allowed && confirmed);
        main.removeCallbacks(poll);
        if (!supported) return;
        if (!allowed) {
            main.postDelayed(poll, POLL_MS);
        } else if (!confirmed) {
            renderTest();
        } else {
            renderReady();
        }
    }

    private void renderTest() {
        int title = R.string.test_title;
        int body = R.string.test_body;
        int primary = R.string.test_run;
        int secondary = 0;
        if (phase == Phase.RUNNING) {
            title = R.string.test_running_title;
            body = R.string.test_running_body;
        } else if (phase == Phase.ASK) {
            title = R.string.test_ask_title;
            body = R.string.test_ask_body;
            primary = R.string.test_yes;
            secondary = R.string.test_no;
        } else if (phase == Phase.NO_EFFECT) {
            title = R.string.test_failed_title;
            body = R.string.test_failed_body;
            primary = R.string.test_again;
            secondary = R.string.test_help;
        }
        text(R.id.test_title, getString(title));
        text(R.id.test_body, getString(body));
        text(R.id.test_primary, getString(primary));
        findViewById(R.id.test_primary).setEnabled(phase != Phase.RUNNING);
        show(R.id.test_secondary, secondary != 0);
        if (secondary != 0) text(R.id.test_secondary, getString(secondary));
    }

    private void onTestPrimary() {
        if (phase == Phase.ASK) {
            Dim.confirm(this);
            reschedule();
            return;
        }
        phase = Phase.RUNNING;
        render();
        Dim.test(this, () -> main.post(() -> {
            phase = Phase.ASK;
            render();
        }));
    }

    private void onTestSecondary() {
        if (phase == Phase.ASK) {
            phase = Phase.NO_EFFECT;
            render();
        } else {
            open(R.string.url_help);
        }
    }

    private void renderReady() {
        boolean on = Dim.isOn(this);
        boolean auto = Prefs.auto(this);
        boolean hasPlace = Prefs.hasPlace(this);
        boolean needsPlace = Prefs.needsPlace(this);
        float lat = prefs.getFloat(Prefs.LAT, 0);
        float lon = prefs.getFloat(Prefs.LON, 0);

        check(R.id.dim, on);
        findViewById(R.id.hero).setActivated(on);
        text(R.id.status, status(on, auto, hasPlace || !needsPlace));

        show(R.id.notice_battery, auto
                && !getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()));
        show(R.id.notice_tile, !prefs.getBoolean(Prefs.TILE, false));
        boolean canRequestTile = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU;
        show(R.id.tile_add, canRequestTile);
        text(R.id.tile_body, getString(canRequestTile ? R.string.tile_body : R.string.tile_body_manual));

        int level = Prefs.level(this);
        this.<SeekBar>findViewById(R.id.level).setProgress(level);
        text(R.id.level_value, getString(R.string.level_value, level));

        check(R.id.auto, auto);
        show(R.id.schedule_details, auto);
        show(R.id.place_block, needsPlace);
        text(R.id.place_value, hasPlace
                ? getString(R.string.place_value, Math.abs(lat), getString(lat < 0 ? R.string.south : R.string.north),
                        Math.abs(lon), getString(lon < 0 ? R.string.west : R.string.east))
                : getString(R.string.place_none));
        show(R.id.place_form, editing);
        show(R.id.place_error, placeError != 0);
        if (placeError != 0) text(R.id.place_error, getString(placeError));
        text(R.id.place_locate, getString(locating ? R.string.place_locating : R.string.place_locate));
        findViewById(R.id.place_locate).setEnabled(!locating);
        text(R.id.place_edit, getString(editing ? R.string.place_save : R.string.place_edit));

        text(R.id.on_value, describe(ON_SIDE, hasPlace));
        text(R.id.off_value, describe(OFF_SIDE, hasPlace));
    }

    private String status(boolean on, boolean auto, boolean placed) {
        if (!auto) return getString(R.string.status_manual);
        if (!placed) return getString(R.string.status_no_place);
        long next = Schedule.upcoming(this, !on);
        if (next == 0) return getString(R.string.status_no_sun);
        return getString(on ? R.string.status_on_until : R.string.status_off_until, time(next));
    }

    private String describe(Side side, boolean hasPlace) {
        int fixed = prefs.getInt(side.timeKey, Timeline.NO_TIME);
        if (fixed != Timeline.NO_TIME) {
            return getString(R.string.time_and_offset, time(clock(fixed).getTimeInMillis()),
                    getString(R.string.fixed_time));
        }
        String relative = relative(side, prefs.getInt(side.offsetKey, 0));
        long next = hasPlace ? Schedule.upcoming(this, side.on) : 0;
        return next == 0 ? relative : getString(R.string.time_and_offset, time(next), relative);
    }

    private String relative(Side side, int minutes) {
        if (minutes == 0) return getString(side.at);
        return getString(minutes < 0 ? side.before : side.after, Math.abs(minutes));
    }

    private String time(long at) {
        return DateFormat.getTimeFormat(this).format(new Date(at));
    }

    private static Calendar clock(int minuteOfDay) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, minuteOfDay / 60);
        calendar.set(Calendar.MINUTE, minuteOfDay % 60);
        return calendar;
    }

    private void chooseMode(Side side) {
        CharSequence[] modes = {getString(side.modeAt), getString(side.modeOffset), getString(R.string.mode_fixed)};
        present(new AlertDialog.Builder(this).setTitle(side.title).setItems(modes, (d, which) -> {
            if (which == 0) {
                save(prefs.edit().remove(side.timeKey).putInt(side.offsetKey, 0));
            } else if (which == 1) {
                chooseOffset(side);
            } else {
                chooseTime(side);
            }
        }).create());
    }

    private void chooseOffset(Side side) {
        int steps = Prefs.MAX_OFFSET_MIN / OFFSET_STEP_MIN;
        String[] labels = new String[2 * steps + 1];
        for (int i = 0; i < labels.length; i++) labels[i] = relative(side, (i - steps) * OFFSET_STEP_MIN);
        NumberPicker picker = new NumberPicker(this);
        picker.setMinValue(0);
        picker.setMaxValue(labels.length - 1);
        picker.setDisplayedValues(labels);
        picker.setWrapSelectorWheel(false);
        picker.setDescendantFocusability(NumberPicker.FOCUS_BLOCK_DESCENDANTS);
        picker.setValue(steps + Math.round(prefs.getInt(side.offsetKey, 0) / (float) OFFSET_STEP_MIN));
        present(new AlertDialog.Builder(this).setTitle(side.title).setView(picker)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.offset_set, (d, which) -> save(prefs.edit().remove(side.timeKey)
                        .putInt(side.offsetKey, (picker.getValue() - steps) * OFFSET_STEP_MIN)))
                .create());
    }

    private void chooseTime(Side side) {
        int current = prefs.getInt(side.timeKey, side.defaultTime);
        present(new TimePickerDialog(this,
                (view, hour, minute) -> save(prefs.edit().putInt(side.timeKey, hour * 60 + minute)),
                current / 60, current % 60, DateFormat.is24HourFormat(this)));
    }

    private void present(Dialog next) {
        if (dialog != null) dialog.dismiss();
        dialog = next;
        dialog.show();
    }

    private void save(SharedPreferences.Editor edit) {
        edit.commit();
        reschedule();
    }

    private void reschedule() {
        Schedule.reset(this);
        Schedule.sync(this, 0, null);
        render();
    }

    private void onPlaceEdit() {
        EditText latitude = findViewById(R.id.latitude);
        EditText longitude = findViewById(R.id.longitude);
        if (!editing) {
            editing = true;
            placeError = 0;
            if (Prefs.hasPlace(this)) {
                latitude.setText(String.valueOf(prefs.getFloat(Prefs.LAT, 0)));
                longitude.setText(String.valueOf(prefs.getFloat(Prefs.LON, 0)));
            }
            render();
            latitude.requestFocus();
            return;
        }
        float lat = number(latitude);
        float lon = number(longitude);
        if (!Prefs.validPlace(lat, lon)) {
            placeError = R.string.place_error_range;
            render();
            return;
        }
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(latitude.getWindowToken(), 0);
        savePlace(lat, lon);
    }

    private static float number(EditText field) {
        try {
            return Float.parseFloat(field.getText().toString().trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return Float.NaN;
        }
    }

    private void savePlace(float lat, float lon) {
        editing = false;
        placeError = 0;
        prefs.edit().putFloat(Prefs.LAT, lat).putFloat(Prefs.LON, lon).commit();
        reschedule();
    }

    private void locate() {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {Manifest.permission.ACCESS_COARSE_LOCATION}, 0);
            return;
        }
        LocationManager locations = getSystemService(LocationManager.class);
        List<String> providers = locations.getProviders(true);
        providers.remove(LocationManager.PASSIVE_PROVIDER);
        if (providers.isEmpty()) {
            placeError = R.string.place_error_off;
            render();
            return;
        }
        locating = true;
        pending = providers.size();
        placeError = 0;
        render();
        for (String provider : providers) {
            locations.getCurrentLocation(provider, null, getMainExecutor(), this::onLocation);
        }
    }

    private void onLocation(Location location) {
        if (!locating) return;
        pending--;
        if (location == null && pending > 0) return;
        locating = false;
        if (location == null) {
            placeError = R.string.place_error_none;
            render();
            return;
        }
        savePlace(Math.round(location.getLatitude() * 100) / 100f, Math.round(location.getLongitude() * 100) / 100f);
    }

    private void requestBatteryExemption() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (ActivityNotFoundException e) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    private void requestTile() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return;
        getSystemService(StatusBarManager.class).requestAddTileService(
                new ComponentName(this, DimTile.class), getString(R.string.tile_label),
                Icon.createWithResource(this, R.drawable.ic_dim), getMainExecutor(), result -> {
                    if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED
                            || result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                        prefs.edit().putBoolean(Prefs.TILE, true).apply();
                    }
                });
    }

    private void copyCommand(View button) {
        getSystemService(ClipboardManager.class).setPrimaryClip(
                ClipData.newPlainText(getString(R.string.app_name), getString(R.string.grant_command)));
        ((Button) button).setText(R.string.permission_copied);
        main.postDelayed(() -> ((Button) button).setText(R.string.permission_copy), COPIED_MS);
    }

    private void open(int url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(getString(url))));
        } catch (ActivityNotFoundException e) {
            getSystemService(ClipboardManager.class).setPrimaryClip(
                    ClipData.newPlainText(getString(R.string.app_name), getString(url)));
        }
    }

    private void click(int id, View.OnClickListener listener) {
        findViewById(id).setOnClickListener(listener);
    }

    private void show(int id, boolean visible) {
        findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void check(int id, boolean checked) {
        rendering = true;
        this.<Switch>findViewById(id).setChecked(checked);
        rendering = false;
    }

    private void text(int id, CharSequence value) {
        TextView view = findViewById(id);
        if (!value.toString().contentEquals(view.getText())) view.setText(value);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
