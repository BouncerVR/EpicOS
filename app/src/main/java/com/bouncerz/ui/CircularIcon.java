package com.bouncerz.ui;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Draws an app icon inside a circle.
 *
 * <p>Epic shows one icon shape everywhere, so artwork that is square, squircle or a
 * full-bleed adaptive icon is centre-cropped to the inscribed circle instead of being
 * stretched. A custom icon picked by the user keeps its crop: {@code zoom} above 1 lets
 * the pan offsets move the picture around inside the circle.
 */
public final class CircularIcon extends Drawable {

    public static final float MAX_ZOOM = 5f;

    private final Drawable source;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG
            | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Matrix matrix = new Matrix();

    private Bitmap art;
    private BitmapShader shader;
    private float zoom = 1f;
    private float offsetX;
    private float offsetY;

    public CircularIcon(Drawable source) {
        this(source, 1f, 0f, 0f);
    }

    public CircularIcon(Drawable source, float zoom, float offsetX, float offsetY) {
        this.source = source;
        setCrop(zoom, offsetX, offsetY);
    }

    /** Sets how the picture sits inside the circle; offsets run from -1 to 1. */
    public void setCrop(float zoom, float offsetX, float offsetY) {
        this.zoom = Math.max(1f, Math.min(MAX_ZOOM, zoom));
        this.offsetX = Math.max(-1f, Math.min(1f, offsetX));
        this.offsetY = Math.max(-1f, Math.min(1f, offsetY));
        invalidateSelf();
    }

    @Override
    public int getIntrinsicWidth() {
        return source == null ? -1 : source.getIntrinsicWidth();
    }

    @Override
    public int getIntrinsicHeight() {
        return source == null ? -1 : source.getIntrinsicHeight();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
    }

    /**
     * Rasterises the source once per size, scaled to cover a square so adaptive layers and
     * square artwork both fill the circle. Zoom and pan are applied when drawing, so a crop
     * gesture never re-decodes or re-scales the bitmap.
     */
    private void prepare(int side) {
        if (art != null && art.getWidth() == side) {
            return;
        }
        Bitmap bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        if (source != null) {
            int width = Math.max(1, source.getIntrinsicWidth());
            int height = Math.max(1, source.getIntrinsicHeight());
            float scale = Math.max(side / (float) width, side / (float) height);
            float drawnWidth = width * scale;
            float drawnHeight = height * scale;
            float left = (side - drawnWidth) / 2f;
            float top = (side - drawnHeight) / 2f;
            source.setBounds(Math.round(left), Math.round(top),
                    Math.round(left + drawnWidth), Math.round(top + drawnHeight));
            source.draw(canvas);
        }
        art = bitmap;
        shader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        int side = Math.min(bounds.width(), bounds.height());
        if (side <= 0) {
            return;
        }
        prepare(side);

        float centerX = bounds.left + bounds.width() / 2f;
        float centerY = bounds.top + bounds.height() / 2f;
        float drawn = side * zoom;
        float slack = (drawn - side) / 2f;
        float left = centerX - drawn / 2f + offsetX * slack;
        float top = centerY - drawn / 2f + offsetY * slack;

        matrix.setScale(zoom, zoom);
        matrix.postTranslate(left, top);
        shader.setLocalMatrix(matrix);
        paint.setShader(shader);
        canvas.drawCircle(centerX, centerY, side / 2f, paint);
    }
}
