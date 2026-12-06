package com.kozuo.shader;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import androidx.annotation.RequiresApi;

/**
 * Quick Settings tile — pull down the notification shade and toggle
 * Kozuo Shader ON/OFF with one tap. No need to open the app.
 */
@RequiresApi(api = Build.VERSION_CODES.N)
public class ShaderTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileState();
    }

    @Override
    public void onClick() {
        super.onClick();
        SharedPreferences prefs = getSharedPreferences(Constants.PREFS_NAME, MODE_PRIVATE);
        boolean isOn = prefs.getBoolean(Constants.KEY_SHADER_ON, false);

        if (isOn) {
            // Turn OFF
            prefs.edit().putBoolean(Constants.KEY_SHADER_ON, false).apply();
            stopService(new Intent(this, OverlayService.class));
        } else {
            // Turn ON
            prefs.edit().putBoolean(Constants.KEY_SHADER_ON, true).apply();
            Intent i = new Intent(this, OverlayService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(i);
            } else {
                startService(i);
            }
        }
        updateTileState();
    }

    private void updateTileState() {
        Tile tile = getQsTile();
        if (tile == null) return;
        SharedPreferences prefs = getSharedPreferences(Constants.PREFS_NAME, MODE_PRIVATE);
        boolean isOn = prefs.getBoolean(Constants.KEY_SHADER_ON, false);
        tile.setState(isOn ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel("Kozuo Shader");
        tile.setSubtitle(isOn ? "ON" : "OFF");
        tile.updateTile();
    }
}
