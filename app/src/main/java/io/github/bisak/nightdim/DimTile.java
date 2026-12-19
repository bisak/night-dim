package io.github.bisak.nightdim;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class DimTile extends TileService {
    @Override
    public void onTileAdded() {
        Prefs.of(this).edit().putBoolean(Prefs.TILE, true).apply();
    }

    @Override
    public void onTileRemoved() {
        Prefs.of(this).edit().putBoolean(Prefs.TILE, false).apply();
    }

    @Override
    public void onStartListening() {
        if (!Prefs.of(this).getBoolean(Prefs.TILE, false)) onTileAdded();
        Schedule.sync(this, 0, null);
        show(Dim.isOn(this));
    }

    @Override
    public void onClick() {
        if (!Dim.ready(this)) return;
        boolean on = !Dim.isOn(this);
        show(on);
        Dim.set(this, on, 400, null);
    }

    private void show(boolean on) {
        Tile tile = getQsTile();
        if (tile == null) return;
        tile.setState(!Dim.ready(this) ? Tile.STATE_UNAVAILABLE : on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.updateTile();
    }
}
