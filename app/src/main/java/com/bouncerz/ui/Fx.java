package com.bouncerz.ui;

import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * Shared motion for the launcher. Every transition uses the same decelerate curve and the
 * same short durations, so taps, page turns and the drawer feel like one system instead of
 * a pile of separate effects.
 */
public final class Fx {

    public static final long FAST = 90L;
    public static final long NORMAL = 240L;

    /**
     * One instance per curve. Animating a list of forty tiles used to build a fresh
     * interpolator for each of them; these are stateless, so they are shared instead.
     */
    private static final DecelerateInterpolator EASE = new DecelerateInterpolator(1.7f);
    private static final DecelerateInterpolator EASE_OUT = new DecelerateInterpolator();
    private static final OvershootInterpolator SPRING = new OvershootInterpolator(2.6f);

    private Fx() {
    }

    /** The one curve the whole launcher eases on. */
    public static DecelerateInterpolator ease() {
        return EASE;
    }

    /** Tap feedback: the tile dips under the finger, then springs back to its resting size. */
    public static void pop(final View view) {
        if (view == null) {
            return;
        }
        view.animate().cancel();
        view.animate().scaleX(0.9f).scaleY(0.9f).setDuration(FAST)
                .setInterpolator(EASE_OUT)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        view.animate().scaleX(1f).scaleY(1f).setDuration(220)
                                .setInterpolator(SPRING).start();
                    }
                }).start();
    }

    /** Pick a tile up: it shrinks and fades while it is being dragged somewhere else. */
    public static void lift(View view) {
        if (view == null) {
            return;
        }
        view.animate().cancel();
        view.animate().alpha(0.35f).scaleX(0.94f).scaleY(0.94f).setDuration(FAST)
                .setInterpolator(EASE_OUT).start();
    }

    /** Put a lifted tile back the way it was, easing instead of snapping. */
    public static void drop(View view) {
        if (view == null) {
            return;
        }
        view.animate().cancel();
        view.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160)
                .setInterpolator(EASE).start();
    }

    /** The tile that just landed in its new place swells once and settles. */
    public static void settle(View view) {
        if (view == null) {
            return;
        }
        view.animate().cancel();
        view.setScaleX(0.88f);
        view.setScaleY(0.88f);
        view.setAlpha(0.55f);
        view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(280)
                .setInterpolator(new OvershootInterpolator(2.2f)).start();
    }

    /**
     * Used after a grid is rebuilt in place: the fresh tiles ease up from a hair smaller
     * instead of the whole block blinking at the new layout.
     */
    public static void reform(View view) {
        if (view == null) {
            return;
        }
        view.animate().cancel();
        view.setScaleX(0.985f);
        view.setScaleY(0.985f);
        view.animate().scaleX(1f).scaleY(1f).setDuration(NORMAL)
                .setInterpolator(EASE).start();
    }

    /** A drop target leans towards the dragged tile, then lets go. */
    public static void mark(View view, boolean active) {
        if (view == null) {
            return;
        }
        view.animate().cancel();
        float scale = active ? 1.07f : 1f;
        view.animate().scaleX(scale).scaleY(scale).setDuration(active ? 110L : 150L)
                .setInterpolator(EASE).start();
    }

    /** Fade a view up from slightly below its resting place, optionally after a delay. */
    public static void rise(View view, long delay, int distanceDp) {
        if (view == null) {
            return;
        }
        view.animate().cancel();
        view.setAlpha(0f);
        view.setTranslationY(Ui.dp(view.getContext(), distanceDp));
        view.animate().alpha(1f).translationY(0f).setDuration(NORMAL)
                .setStartDelay(delay).setInterpolator(EASE).start();
    }

    /**
     * Slide the page contents in from the direction the user swiped towards. The page keeps
     * full opacity: fading it up from nothing turned every page turn into a black band where
     * the tiles were still arriving.
     */
    public static void slideIn(View view, int direction) {
        if (view == null) {
            return;
        }
        int travel = Ui.dp(view.getContext(), 22) * (direction < 0 ? -1 : 1);
        view.animate().cancel();
        view.setAlpha(1f);
        view.setTranslationX(travel);
        view.animate().translationX(0f).setDuration(NORMAL)
                .setInterpolator(EASE).start();
    }

    /** Show a view that was hidden, easing it in. Does nothing when it is already visible. */
    public static void reveal(View view) {
        if (view == null || view.getVisibility() == View.VISIBLE) {
            return;
        }
        view.animate().cancel();
        view.setAlpha(0f);
        view.setTranslationY(-Ui.dp(view.getContext(), 10));
        view.setVisibility(View.VISIBLE);
        view.animate().alpha(1f).translationY(0f).setDuration(NORMAL)
                .setInterpolator(EASE).start();
    }

    /** A short sideways shake, used when a typed password does not match. */
    public static void shake(final View view) {
        if (view == null) {
            return;
        }
        final int step = Ui.dp(view.getContext(), 6);
        view.animate().cancel();
        view.setTranslationX(0f);
        view.animate().translationX(-step).setDuration(50)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        view.animate().translationX(step).setDuration(60)
                                .withEndAction(new Runnable() {
                                    @Override
                                    public void run() {
                                        view.animate().translationX(0f).setDuration(60).start();
                                    }
                                }).start();
                    }
                }).start();
    }

    /** Small settle used when the clock or the date rolls over to a new value. */
    public static void tick(View view) {
        if (view == null) {
            return;
        }
        view.animate().cancel();
        view.setAlpha(0.45f);
        view.setTranslationY(Ui.dp(view.getContext(), 5));
        view.animate().alpha(1f).translationY(0f).setDuration(300)
                .setInterpolator(EASE).start();
    }

    /** Grow the newly selected page dot instead of swapping it in silently. */
    public static void pulseDot(View dot) {
        if (dot == null) {
            return;
        }
        dot.setScaleX(0.45f);
        dot.setScaleY(0.45f);
        dot.animate().scaleX(1f).scaleY(1f).setDuration(220)
                .setInterpolator(new OvershootInterpolator(3f)).start();
    }

    /**
     * Put every tile back at its resting scale. A tap animation can still be running when
     * another app comes to the front, and the tile must not come back shrunk.
     */
    /**
     * Put a subtree back at rest. An animation cut short by another app taking the screen used
     * to leave home parts faded out, which reads as a black hole in the launcher.
     */
    public static void restore(View view) {
        if (view == null) {
            return;
        }
        view.animate().cancel();
        view.setAlpha(1f);
        view.setTranslationX(0f);
        view.setTranslationY(0f);
        view.setScaleX(1f);
        view.setScaleY(1f);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                restore(group.getChildAt(i));
            }
        }
    }

    public static void clearScales(View view) {
        if (view == null) {
            return;
        }
        view.setScaleX(1f);
        view.setScaleY(1f);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                clearScales(group.getChildAt(i));
            }
        }
    }
}
