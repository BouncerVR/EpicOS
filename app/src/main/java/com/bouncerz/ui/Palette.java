package com.bouncerz.ui;

import android.graphics.Color;

/** A resolved set of colours for the current accent + light/dark choice. */
final class Palette {

    boolean light;
    int accent;
    int onAccent;
    int text;
    int textDim;
    int textFaint;
    int bgTop;
    int bgBottom;
    int sheet;
    int card;
    int cardStrong;
    int stroke;
    int tileBg;
    int ripple;
    int scrim;

    static Palette of(int accentColor, boolean light) {
        Palette p = new Palette();
        p.light = light;
        p.accent = 0xFF000000 | (accentColor & 0xFFFFFF);
        p.onAccent = Theme.isLight(p.accent) ? 0xFF08090C : 0xFFFFFFFF;

        if (light) {
            p.bgTop = Theme.blend(0xFFFDFDFF, p.accent, 0.06f);
            p.bgBottom = Theme.blend(0xFFE6EAF2, p.accent, 0.14f);
            p.text = 0xFF0B0E13;
            p.textDim = 0xB30B0E13;
            p.textFaint = 0x800B0E13;
            p.sheet = 0xFFFBFBFD;
            p.card = 0x14000000;
            p.cardStrong = 0x1F000000;
            p.stroke = 0x1A000000;
            p.tileBg = 0x12000000;
            p.ripple = 0x33000000;
            p.scrim = 0xB8F2F4F9;
        } else {
            // A near-black accent used to flatten the whole canvas to pure black, so a page
            // turn looked like a hole in the screen. Lift the backdrop to a charcoal gradient
            // that still carries a trace of the accent.
            double accentLight = (0.299 * Color.red(p.accent) + 0.587 * Color.green(p.accent)
                    + 0.114 * Color.blue(p.accent)) / 255.0;
            boolean veryDark = accentLight < 0.14;
            int deep = veryDark ? 0xFF1A1F27 : 0xFF07090C;
            int shallow = veryDark ? 0xFF262D37 : 0xFF11151B;
            p.bgTop = Theme.blend(deep, p.accent, veryDark ? 0.14f : 0.05f);
            p.bgBottom = Theme.blend(shallow, p.accent, veryDark ? 0.22f : 0.13f);
            p.text = 0xFFF5F7FB;
            p.textDim = 0xB3F5F7FB;
            p.textFaint = 0x80F5F7FB;
            p.sheet = 0xFF12161D;
            p.card = 0x1AFFFFFF;
            p.cardStrong = 0x26FFFFFF;
            p.stroke = 0x26FFFFFF;
            p.tileBg = 0x1AFFFFFF;
            p.ripple = 0x40FFFFFF;
            p.scrim = 0xB3070A0E;
        }
        return p;
    }
}
