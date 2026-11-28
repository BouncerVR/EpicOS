package com.bouncerz.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Colour wheel: the angle picks the hue, the distance from the centre the saturation. */
public class ColorWheelView extends View {

    /** Reports the picked colour; {@code commit} is true once the pick is finished. */
    public interface Listener {
        void onColor(int color, boolean commit);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF bounds = new RectF();

    private Bitmap wheel;
    private float hue;
    private float saturation;
    private float value = 1f;
    private Listener listener;

    public ColorWheelView(Context context) {
        super(context);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** The colour under the thumb, at the brightness chosen with the slider. */
    public int color() {
        return Color.HSVToColor(new float[]{hue * 360f, saturation, value});
    }

    public void setColor(int color) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hue = clampHue(hsv[0] / 360f);
        saturation = clamp(hsv[1]);
        value = clampBrightness(hsv[2]);
        invalidate();
    }

    public float value() {
        return value;
    }

    public void setValue(float value) {
        this.value = clampBrightness(value);
        invalidate();
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static float clampHue(float value) {
        return Math.max(0f, Math.min(0.9999f, value));
    }

    private static float clampBrightness(float value) {
        return Math.max(0.05f, Math.min(1f, value));
    }

    private void setPosition(float hue, float saturation) {
        this.hue = clampHue(hue);
        this.saturation = clamp(saturation);
        invalidate();
    }

    /** Full-brightness wheel; the brightness slider decides how dark the pick becomes. */
    private Bitmap buildWheel(int size) {
        int[] pixels = new int[size * size];
        float radius = size / 2f;
        float[] hsv = new float[3];
        hsv[2] = 1f;
        for (int y = 0; y < size; y++) {
            float dy = y + 0.5f - radius;
            for (int x = 0; x < size; x++) {
                float dx = x + 0.5f - radius;
                float distance = (float) Math.sqrt(dx * dx + dy * dy);
                if (distance > radius) {
                    pixels[y * size + x] = 0;
                    continue;
                }
                float degrees = (float) Math.toDegrees(Math.atan2(dy, dx));
                if (degrees < 0f) {
                    degrees += 360f;
                }
                hsv[0] = degrees;
                hsv[1] = Math.min(1f, distance / radius);
                int alpha = distance > radius - 1.5f
                        ? Math.round(255f * Math.max(0f, (radius - distance) / 1.5f))
                        : 255;
                pixels[y * size + x] = Color.HSVToColor(alpha, hsv);
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int width = getWidth();
        int height = getHeight();
        int size = Math.min(width, height);
        if (size <= 0) {
            return;
        }
        if (wheel == null || wheel.getWidth() != size || wheel.getHeight() != size) {
            wheel = buildWheel(size);
        }
        float left = (width - size) / 2f;
        float top = (height - size) / 2f;
        bounds.set(left, top, left + size, top + size);
        canvas.drawBitmap(wheel, null, bounds, bitmapPaint);

        float radius = size / 2f;
        float cx = left + radius;
        float cy = top + radius;
        double angle = Math.toRadians(hue * 360.0);
        float thumbRadius = Math.max(9f, radius * 0.075f);
        float px = cx + (float) Math.cos(angle) * saturation * (radius - thumbRadius);
        float py = cy + (float) Math.sin(angle) * saturation * (radius - thumbRadius);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF000000);
        paint.setAlpha(70);
        canvas.drawCircle(px, py + thumbRadius * 0.2f, thumbRadius, paint);

        paint.setColor(0xFFFFFFFF);
        paint.setAlpha(255);
        canvas.drawCircle(px, py, thumbRadius, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, radius * 0.016f));
        paint.setColor(0xE6000000);
        canvas.drawCircle(px, py, thumbRadius, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) {
                    // Keep vertical drags on the wheel instead of letting a scroll view take them.
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                pick(event.getX(), event.getY(), false);
                return true;
            case MotionEvent.ACTION_MOVE:
                pick(event.getX(), event.getY(), false);
                return true;
            case MotionEvent.ACTION_UP:
                pick(event.getX(), event.getY(), true);
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(false);
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(false);
                }
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void pick(float x, float y, boolean commit) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = Math.min(getWidth(), getHeight()) / 2f;
        float dx = x - cx;
        float dy = y - cy;
        float degrees = (float) Math.toDegrees(Math.atan2(dy, dx));
        if (degrees < 0f) {
            degrees += 360f;
        }
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        setPosition(degrees / 360f, radius <= 0f ? 0f : Math.min(1f, distance / radius));
        if (listener != null) {
            listener.onColor(color(), commit);
        }
    }
}
