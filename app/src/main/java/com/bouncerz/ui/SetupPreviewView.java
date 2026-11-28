package com.bouncerz.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * A miniature of the real home screen, drawn from the same palette, icon shape and layout
 * settings the launcher itself reads. Every option on the setup screens repaints it through
 * a short colour/size tween, so personalising feels like watching the launcher change.
 */
final class SetupPreviewView extends View {

    private static final float DESIGN_W = 360f;
    private static final float DESIGN_H = 640f;
    private static final float[] TILE = {36f, 42f, 48f};
    private static final float[] ROW = {58f, 66f, 74f};
    private static final String[] GLYPHS = {
            "M", "C", "P", "S", "T", "G", "N", "W", "B", "L", "K", "R", "D", "A", "F", "H",
            "V", "J", "E", "O"
    };
    private static final float GRID_TOP = 190f;
    private static final float DOTS_Y = 512f;
    private static final float DOCK_TOP = 536f;
    private static final float SEARCH_TOP = 594f;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glyph = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path card = new Path();
    private final RectF box = new RectF();

    private Palette curPal = Palette.of(Theme.ACCENTS[0], false);
    private Palette prevPal = curPal;
    private float curTile = TILE[1];
    private float prevTile = TILE[1];
    private float curRow = ROW[1];
    private float prevRow = ROW[1];
    private float curShape = 0.33f;
    private float prevShape = 0.33f;
    private float morph = 1f;

    private boolean clock24 = true;
    private boolean showBattery = true;
    private int page = 0;
    private float slide = 0f;
    private int slideDir = 1;
    private float press = 0f;
    private int pressIndex = -1;
    private float glowX = 0.78f;
    private float glowY = 0.14f;

    private ValueAnimator tween;
    private boolean primed = false;

    SetupPreviewView(Context context) {
        super(context);
        setClickable(true);
        setContentDescription(context.getString(R.string.setup_preview_desc));
    }

    /** Point the preview at the current choices; the first call snaps, later ones tween. */
    void apply(Palette pal, int shape, int density, boolean use24h, boolean batteryChip) {
        float shapeFactor = shape == 1 ? 0.5f : shape == 2 ? 0.27f : 0.33f;
        int level = Math.max(0, Math.min(2, density));
        float tile = TILE[level];
        float row = ROW[level];
        clock24 = use24h;
        showBattery = batteryChip;

        if (!primed) {
            primed = true;
            curPal = pal;
            prevPal = pal;
            curTile = prevTile = tile;
            curRow = prevRow = row;
            curShape = prevShape = shapeFactor;
            invalidate();
            return;
        }

        if (curPal.bgTop == pal.bgTop && curPal.accent == pal.accent
                && curTile == tile && curRow == row && curShape == shapeFactor) {
            invalidate();
            return;
        }

        // Settle whatever was running, then tween from where the preview actually is now.
        prevPal = mix(prevPal, curPal, morph);
        prevTile = prevTile + (curTile - prevTile) * morph;
        prevRow = prevRow + (curRow - prevRow) * morph;
        prevShape = prevShape + (curShape - prevShape) * morph;
        curPal = pal;
        curTile = tile;
        curRow = row;
        curShape = shapeFactor;
        morph = 0f;

        if (tween != null) {
            tween.cancel();
        }
        tween = ValueAnimator.ofFloat(0f, 1f);
        tween.setDuration(360L);
        tween.setInterpolator(new DecelerateInterpolator(1.6f));
        tween.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                morph = (Float) animation.getAnimatedValue();
                invalidate();
            }
        });
        tween.start();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        if (width <= 0) {
            width = Ui.dp(getContext(), DESIGN_W);
        }
        setMeasuredDimension(width, Math.round(width * DESIGN_H / DESIGN_W));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float s = getWidth() / DESIGN_W;
        float w = getWidth();
        float h = getHeight();
        Palette pal = mix(prevPal, curPal, morph);
        float tile = prevTile + (curTile - prevTile) * morph;
        float rowH = prevRow + (curRow - prevRow) * morph;
        float shape = prevShape + (curShape - prevShape) * morph;

        float radius = 34f * s;
        box.set(0f, 0f, w, h);
        card.reset();
        card.addRoundRect(box, radius, radius, Path.Direction.CW);

        canvas.save();
        canvas.clipPath(card);

        fill.setShader(new LinearGradient(0f, 0f, 0f, h, pal.bgTop, pal.bgBottom,
                Shader.TileMode.CLAMP));
        canvas.drawRect(box, fill);

        // A soft accent glow that follows the last touch, like the real backdrop does.
        fill.setShader(new RadialGradient(Math.max(0.05f, Math.min(0.95f, glowX)) * w,
                Math.max(0.03f, Math.min(0.97f, glowY)) * h, w * 0.9f,
                new int[]{Theme.alpha(pal.accent, 58), Theme.alpha(pal.accent, 0)},
                null, Shader.TileMode.CLAMP));
        canvas.drawRect(box, fill);

        drawTop(canvas, pal, s);
        drawGrid(canvas, pal, s, tile, rowH, shape);
        drawDots(canvas, pal, s);
        drawDock(canvas, pal, s, tile, shape);
        drawSearch(canvas, pal, s);

        canvas.restore();

        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(1.2f * s);
        line.setColor(pal.stroke);
        line.setShader(null);
        canvas.drawRoundRect(box, radius, radius, line);
    }

    private void drawTop(Canvas canvas, Palette pal, float s) {
        text.setShader(null);
        text.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(pal.text);
        text.setTextSize(44f * s);
        canvas.drawText(clock24 ? "9:41" : "9:41", 16f * s, 108f * s, text);

        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.setTextSize(10.5f * s);
        text.setColor(pal.textDim);
        canvas.drawText(getContext().getString(R.string.setup_preview_date),
                17f * s, 128f * s, text);

        // Battery chip, and the toggles button that sits beside it.
        float chipW = 46f * s;
        float chipH = 20f * s;
        box.set(getWidth() - 16f * s - chipW, 60f * s, getWidth() - 16f * s, 60f * s + chipH);
        fill.setShader(null);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(pal.card);
        canvas.drawRoundRect(box, chipH / 2f, chipH / 2f, fill);
        if (showBattery) {
            label.setShader(null);
            label.setColor(pal.textDim);
            label.setTextSize(9.5f * s);
            label.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("78%", box.centerX(), box.centerY() + 3.4f * s, label);
        }

        float toggleR = 12f * s;
        float toggleX = getWidth() - 16f * s - chipW - 10f * s - toggleR;
        fill.setColor(Theme.alpha(pal.accent, 60));
        canvas.drawCircle(toggleX, 70f * s, toggleR, fill);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(1.4f * s);
        line.setColor(pal.accent);
        line.setShader(null);
        for (int i = -1; i <= 1; i++) {
            canvas.drawLine(toggleX - 5f * s, 70f * s + i * 3.6f * s,
                    toggleX + 5f * s, 70f * s + i * 3.6f * s, line);
        }
    }

    private void drawGrid(Canvas canvas, Palette pal, float s, float tile, float rowH, float shape) {
        float cell = 82f * s;
        float left = 16f * s;
        int count = page == 0 ? 16 : 7;
        for (int index = 0; index < count; index++) {
            int col = index % 4;
            int row = index / 4;
            float x = left + col * cell + (cell - tile * s) / 2f;
            float y = GRID_TOP * s + row * rowH * s;
            drawTile(canvas, pal, s, x, y, tile * s, shape, index);
        }
        if (page == 1) {
            // A folder, drawn as two stacked tiles, because the real grid allows them.
            float x = left + 3 * cell + (cell - tile * s) / 2f;
            float y = GRID_TOP * s + 2f * rowH * s;
            float size = tile * s;
            fill.setShader(null);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(pal.cardStrong);
            box.set(x + 3f * s, y - 3f * s, x + size + 3f * s, y + size - 3f * s);
            canvas.drawRoundRect(box, size * shape, size * shape, fill);
            box.set(x, y, x + size, y + size);
            fill.setColor(pal.card);
            canvas.drawRoundRect(box, size * shape, size * shape, fill);
            for (int i = 0; i < 4; i++) {
                float gx = x + size * (0.28f + 0.22f * (i % 2));
                float gy = y + size * (0.28f + 0.22f * (i / 2));
                fill.setColor(Theme.alpha(pal.accent, 170));
                canvas.drawCircle(gx, gy, size * 0.09f, fill);
            }
        }
    }

    private void drawTile(Canvas canvas, Palette pal, float s, float x, float y, float size,
                          float shape, int index) {
        float radius = size * shape;
        float pressBoost = index == pressIndex ? 1f + 0.06f * press : 1f;
        if (pressBoost != 1f) {
            float grown = size * pressBoost;
            x -= (grown - size) / 2f;
            y -= (grown - size) / 2f;
            size = grown;
            radius = size * shape;
        }
        fill.setShader(null);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(pal.tileBg);
        box.set(x, y, x + size, y + size);
        canvas.drawRoundRect(box, radius, radius, fill);

        float inset = size * 0.17f;
        int tint = iconTint(pal, index);
        fill.setColor(tint);
        box.set(x + inset, y + inset, x + size - inset, y + size - inset);
        canvas.drawRoundRect(box, radius * 0.72f, radius * 0.72f, fill);

        glyph.setShader(null);
        glyph.setTextAlign(Paint.Align.CENTER);
        glyph.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        glyph.setTextSize(size * 0.34f);
        glyph.setColor(Theme.isLight(tint) ? 0xDD0B0E13 : 0xEEFFFFFF);
        float baseline = y + size / 2f + size * 0.12f;
        canvas.drawText(GLYPHS[Math.abs(index) % GLYPHS.length], x + size / 2f, baseline, glyph);

        // The label under a real tile, reduced to its silhouette.
        label.setShader(null);
        label.setColor(Theme.alpha(pal.textFaint, 150));
        float barW = size * 0.5f;
        float barH = 3.4f * s;
        box.set(x + size / 2f - barW / 2f, y + size + 6f * s,
                x + size / 2f + barW / 2f, y + size + 6f * s + barH);
        canvas.drawRoundRect(box, barH / 2f, barH / 2f, label);

        if (index == pressIndex && press > 0f) {
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(1.6f * s);
            line.setColor(Theme.alpha(pal.accent, Math.round(200 * press)));
            line.setShader(null);
            box.set(x - 3f * s, y - 3f * s, x + size + 3f * s, y + size + 3f * s);
            canvas.drawRoundRect(box, radius + 3f * s, radius + 3f * s, line);
        }
    }

    private void drawDots(Canvas canvas, Palette pal, float s) {
        float radius = 3f * s;
        float gap = 9f * s;
        float centerX = getWidth() / 2f;
        for (int i = 0; i < 2; i++) {
            float x = centerX + (i - 0.5f) * gap;
            float y = DOTS_Y * s + slide * slideDir * 18f * s;
            fill.setShader(null);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(i == page ? pal.accent : pal.textFaint);
            canvas.drawCircle(x, y, i == page ? radius * 1.25f : radius, fill);
        }
    }

    private void drawDock(Canvas canvas, Palette pal, float s, float tile, float shape) {
        float cell = (DESIGN_W - 32f) / 5f * s;
        float left = 16f * s;
        float size = (tile + 4f) * s;
        float y = DOCK_TOP * s;
        for (int i = 0; i < 5; i++) {
            float x = left + i * cell + (cell - size) / 2f;
            drawTile(canvas, pal, s, x, y, size, shape, 16 + i);
        }
    }

    private void drawSearch(Canvas canvas, Palette pal, float s) {
        float y = SEARCH_TOP * s;
        float height = 32f * s;
        float button = 32f * s;
        float left = 16f * s;
        float right = getWidth() - 16f * s - button - 8f * s;

        fill.setShader(null);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(pal.card);
        box.set(left, y, right, y + height);
        canvas.drawRoundRect(box, height / 2f, height / 2f, fill);

        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(1.5f * s);
        line.setColor(pal.textFaint);
        line.setShader(null);
        float iconX = left + 18f * s;
        float iconY = y + height / 2f;
        canvas.drawCircle(iconX, iconY, 4.4f * s, line);
        canvas.drawLine(iconX + 3.4f * s, iconY + 3.4f * s, iconX + 6.4f * s, iconY + 6.4f * s, line);

        label.setShader(null);
        label.setColor(pal.textFaint);
        label.setTextAlign(Paint.Align.LEFT);
        label.setTextSize(9.5f * s);
        canvas.drawText(getContext().getString(R.string.setup_preview_search),
                left + 30f * s, iconY + 3.2f * s, label);

        fill.setColor(pal.card);
        box.set(right + 8f * s, y, right + 8f * s + button, y + button);
        canvas.drawRoundRect(box, button * 0.32f, button * 0.32f, fill);
        fill.setColor(pal.textFaint);
        for (int i = 0; i < 4; i++) {
            float dotX = box.left + button * (0.34f + 0.32f * (i % 2));
            float dotY = y + button * (0.34f + 0.32f * (i / 2));
            canvas.drawCircle(dotX, dotY, 1.9f * s, fill);
        }
    }

    private static int iconTint(Palette pal, int index) {
        switch (index % 4) {
            case 0:
                return pal.accent;
            case 1:
                return Theme.blend(pal.accent, pal.text, 0.34f);
            case 2:
                return Theme.blend(pal.accent, pal.bgBottom, 0.42f);
            default:
                return Theme.blend(pal.text, pal.bgTop, 0.58f);
        }
    }

    private static Palette mix(Palette a, Palette b, float t) {
        float f = Math.max(0f, Math.min(1f, t));
        Palette p = new Palette();
        p.light = b.light;
        p.accent = Theme.blend(a.accent, b.accent, f);
        p.onAccent = b.onAccent;
        p.text = Theme.blend(a.text, b.text, f);
        p.textDim = Theme.blend(a.textDim, b.textDim, f);
        p.textFaint = Theme.blend(a.textFaint, b.textFaint, f);
        p.bgTop = Theme.blend(a.bgTop, b.bgTop, f);
        p.bgBottom = Theme.blend(a.bgBottom, b.bgBottom, f);
        p.sheet = Theme.blend(a.sheet, b.sheet, f);
        p.card = Theme.blend(a.card, b.card, f);
        p.cardStrong = Theme.blend(a.cardStrong, b.cardStrong, f);
        p.stroke = Theme.blend(a.stroke, b.stroke, f);
        p.tileBg = Theme.blend(a.tileBg, b.tileBg, f);
        p.ripple = Theme.blend(a.ripple, b.ripple, f);
        p.scrim = Theme.blend(a.scrim, b.scrim, f);
        return p;
    }

    private void turnPage(int next) {
        int target = Math.max(0, Math.min(1, next));
        if (target == page) {
            return;
        }
        slideDir = target > page ? 1 : -1;
        page = target;
        slide = 1f;
        if (tween != null) {
            tween.cancel();
        }
        ValueAnimator turn = ValueAnimator.ofFloat(1f, 0f);
        turn.setDuration(260L);
        turn.setInterpolator(new DecelerateInterpolator(1.8f));
        turn.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                slide = (Float) animation.getAnimatedValue();
                invalidate();
            }
        });
        turn.start();
    }

    private void animatePress() {
        if (tween != null) {
            tween.cancel();
        }
        ValueAnimator dip = ValueAnimator.ofFloat(1f, 0f);
        dip.setDuration(280L);
        dip.setInterpolator(new DecelerateInterpolator(1.4f));
        dip.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                press = (Float) animation.getAnimatedValue();
                invalidate();
            }
        });
        dip.start();
    }

    private int tileAt(float x, float y) {
        float s = getWidth() / DESIGN_W;
        float tile = (prevTile + (curTile - prevTile) * morph) * s;
        float rowH = (prevRow + (curRow - prevRow) * morph) * s;
        float cell = 82f * s;
        float left = 16f * s;
        for (int index = 0; index < 16; index++) {
            float tx = left + (index % 4) * cell + (cell - tile) / 2f;
            float ty = GRID_TOP * s + (index / 4) * rowH;
            if (x >= tx && x <= tx + tile && y >= ty && y <= ty + tile) {
                return index;
            }
        }
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                glowX = event.getX() / Math.max(1f, getWidth());
                glowY = event.getY() / Math.max(1f, getHeight());
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                glowX = event.getX() / Math.max(1f, getWidth());
                glowY = event.getY() / Math.max(1f, getHeight());
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                float s = getWidth() / DESIGN_W;
                float dotY = DOTS_Y * s;
                if (Math.abs(event.getY() - dotY) < 22f * s) {
                    boolean leftHalf = event.getX() < getWidth() / 2f;
                    turnPage(leftHalf ? 0 : 1);
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    return true;
                }
                int index = tileAt(event.getX(), event.getY());
                if (index >= 0) {
                    pressIndex = index;
                    animatePress();
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                press = 0f;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }
}
