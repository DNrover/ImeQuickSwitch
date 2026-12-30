package com.imequickswitch.app;

import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

import java.util.List;

public class ImeSwitchTileService extends TileService {

    @Override
    public void onTileAdded() {
        super.onTileAdded();
        refreshTile(null);
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        refreshTile(null);
    }

    @Override
    public void onClick() {
        super.onClick();
        if (!ImeManagerHelper.hasWriteSecureSettings(this)) {
            Toast.makeText(this, "请先授予 WRITE_SECURE_SETTINGS 权限", Toast.LENGTH_SHORT).show();
            openMainActivity();
            return;
        }

        ImeManagerHelper.SwitchResult result = ImeManagerHelper.switchToNextIme(this);
        if (result.success) {
            refreshTile(result.newImeLabel);
            Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show();
        } else {
            refreshTile(null);
            Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show();
        }
    }

    private void openMainActivity() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34) {
            PendingIntent pi = PendingIntent.getActivity(
                    this, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            startActivityAndCollapse(pi);
        } else {
            startActivityAndCollapse(intent);
        }
    }

    private void refreshTile(String overrideSubtitle) {
        Tile tile = getQsTile();
        if (tile == null) return;

        boolean hasPerm = ImeManagerHelper.hasWriteSecureSettings(this);
        List<String> selected = ImeManagerHelper.getSelectedImeIds(this);

        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_qs_ime));
        tile.setLabel(getString(R.string.tile_label));

        if (!hasPerm) {
            tile.setState(Tile.STATE_INACTIVE);
            tile.setSubtitle(getString(R.string.tile_need_permission));
        } else if (selected.size() < 2) {
            tile.setState(Tile.STATE_INACTIVE);
            tile.setSubtitle(getString(R.string.tile_need_two));
        } else {
            tile.setState(Tile.STATE_ACTIVE);
            String currentLabel = overrideSubtitle != null
                    ? overrideSubtitle
                    : ImeManagerHelper.getImeDisplayName(this, ImeManagerHelper.getCurrentImeId(this));
            tile.setSubtitle(currentLabel);
        }
        tile.updateTile();
    }
}
