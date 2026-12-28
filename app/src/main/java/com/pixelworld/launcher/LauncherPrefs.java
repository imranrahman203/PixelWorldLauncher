package com.pixelworld.launcher;

import android.content.Context;
import android.content.SharedPreferences;

public final class LauncherPrefs {
    private static final String PREF_NAME = "pixel_world_launcher_prefs";
    private static final String KEY_WORLD = "world_idx";
    private static final String KEY_SCORE = "score";
    private static final String KEY_COINS = "coins";
    private static final String KEY_ONEUPS = "oneups";
    private static final String KEY_SFX = "sfx_enabled";
    private static final String KEY_PIXEL_ICONS = "pixel_icons";
    private static final String KEY_SLOT_PREFIX = "dock_slot_";

    private final SharedPreferences prefs;

    public LauncherPrefs(Context context) {
        this.prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public int getWorldIdx() { return prefs.getInt(KEY_WORLD, 0); }
    public void setWorldIdx(int idx) { prefs.edit().putInt(KEY_WORLD, idx).apply(); }

    public int getScore() { return prefs.getInt(KEY_SCORE, 0); }
    public void setScore(int score) { prefs.edit().putInt(KEY_SCORE, score).apply(); }

    public int getCoins() { return prefs.getInt(KEY_COINS, 0); }
    public void setCoins(int coins) { prefs.edit().putInt(KEY_COINS, coins).apply(); }

    public int getOneUps() { return prefs.getInt(KEY_ONEUPS, 0); }
    public void setOneUps(int ups) { prefs.edit().putInt(KEY_ONEUPS, ups).apply(); }

    public boolean isSfxEnabled() { return prefs.getBoolean(KEY_SFX, true); }
    public void setSfxEnabled(boolean on) { prefs.edit().putBoolean(KEY_SFX, on).apply(); }

    public boolean isPixelIcons() { return prefs.getBoolean(KEY_PIXEL_ICONS, true); }
    public void setPixelIcons(boolean on) { prefs.edit().putBoolean(KEY_PIXEL_ICONS, on).apply(); }

    public String getDockSlot(int slot) {
        return prefs.getString(KEY_SLOT_PREFIX + slot, null);
    }

    public void setDockSlot(int slot, String packageAndActivity) {
        prefs.edit().putString(KEY_SLOT_PREFIX + slot, packageAndActivity).apply();
    }

    public void resetStats() {
        prefs.edit()
                .putInt(KEY_SCORE, 0)
                .putInt(KEY_COINS, 0)
                .putInt(KEY_ONEUPS, 0)
                .apply();
    }
}
