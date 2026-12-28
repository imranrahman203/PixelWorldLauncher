package com.pixelworld.launcher;

import android.content.ComponentName;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;

public final class AppEntry {
    public final String label;
    public final String shortLabel;
    public final String packageName;
    public final String activityName;
    public final String key;
    public final Bitmap iconFull;
    public final Bitmap iconPixel;

    public AppEntry(String label, String packageName, String activityName, Drawable drawable) {
        this.label = label != null ? label : packageName;
        this.shortLabel = makeShortLabel(this.label);
        this.packageName = packageName;
        this.activityName = activityName;
        this.key = packageName + "/" + activityName;
        this.iconFull = renderFull(drawable, 96);
        this.iconPixel = renderPixelated(this.iconFull, 18);
    }

    public ComponentName toComponentName() {
        return new ComponentName(packageName, activityName);
    }

    private static String makeShortLabel(String s) {
        String clean = s.replaceAll("[^A-Za-z0-9 ]", "").trim().toUpperCase();
        if (clean.isEmpty()) clean = "APP";
        return clean.length() > 7 ? clean.substring(0, 7) : clean;
    }

    private static Bitmap renderFull(Drawable d, int size) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        d.setBounds(0, 0, size, size);
        d.draw(c);
        return bmp;
    }

    private static Bitmap renderPixelated(Bitmap src, int gridSize) {
        return Bitmap.createScaledBitmap(src, gridSize, gridSize, true);
    }
}
