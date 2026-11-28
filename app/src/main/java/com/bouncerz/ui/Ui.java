package com.bouncerz.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;

/** Tiny drawing helpers so the UI can be themed at runtime without XML colour resources. */
public final class Ui {

    private Ui() {
    }

    public static int dp(Context context, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(Math.max(0f, radiusPx));
        return d;
    }

    public static GradientDrawable roundStroke(int color, float radiusPx, int strokeWidth, int strokeColor) {
        GradientDrawable d = round(color, radiusPx);
        if (strokeWidth > 0) {
            d.setStroke(strokeWidth, strokeColor);
        }
        return d;
    }

    public static GradientDrawable gradient(int top, int bottom, float radiusPx) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        d.setCornerRadius(Math.max(0f, radiusPx));
        return d;
    }

    public static Drawable ripple(int fill, float radiusPx, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), round(fill, radiusPx), null);
    }

    /** Corner radius for an icon tile of the requested size. */
    public static float tileRadius(Context context, int shape, int sizeDp) {
        switch (shape) {
            case 1:
                return dp(context, sizeDp) / 2f;
            case 2:
                return dp(context, 13);
            default:
                return dp(context, Math.max(13, sizeDp / 3));
        }
    }
}
