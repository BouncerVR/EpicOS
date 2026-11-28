package com.bouncerz.ui;

import android.graphics.Color;

/** Accent presets and small colour math helpers. */
public final class Theme {

    public static final String[] ACCENT_NAMES = {"Yellow", "Cyan", "Violet", "Coral", "Gold", "Frost"};
    public static final int[] ACCENTS = {
            0xFFFFDD58,
            0xFF3DDDF0,
            0xFFA88BFF,
            0xFFFF6B5E,
            0xFFFFC44D,
            0xFFE9EDF5
    };

    private Theme() {
    }

    public static int accent(int index) {
        if (index < 0 || index >= ACCENTS.length) {
            return ACCENTS[0];
        }
        return ACCENTS[index];
    }

    /** True when text drawn on top of this colour should be dark. */
    public static boolean isLight(int color) {
        double luminance = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0;
        return luminance > 0.62;
    }

    public static int blend(int base, int over, float amount) {
        float t = Math.max(0f, Math.min(1f, amount));
        int r = Math.round(Color.red(base) * (1f - t) + Color.red(over) * t);
        int g = Math.round(Color.green(base) * (1f - t) + Color.green(over) * t);
        int b = Math.round(Color.blue(base) * (1f - t) + Color.blue(over) * t);
        return Color.rgb(r, g, b);
    }

    public static int alpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }
}
