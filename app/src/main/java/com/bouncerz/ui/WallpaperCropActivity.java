package com.bouncerz.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;

/** Full-screen crop editor: pinch to zoom the background image, drag to move it. */
public class WallpaperCropActivity extends EpicActivity {

    /** Result extra so the launcher knows the crop was saved. */
    public static final String EXTRA_SAVED = "saved";

    private static final int MAX_ZOOM = 5;
    private static final int ACCENT = 0xFFFFDD58;
    private static final int ON_ACCENT = 0xFF1A1400;
    private static final int BUTTON_BG = 0x33FFFFFF;

    private Prefs prefs;
    private FrameLayout stage;
    private CropView cropView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        // Build the controls first and decode the photo in the background, so the editor
        // appears immediately instead of sitting on a black window.
        buildShell();

        new Thread(new Runnable() {
            @Override
            public void run() {
                final Bitmap source = loadImage();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        if (source == null) {
                            Toast.makeText(WallpaperCropActivity.this,
                                    R.string.wallpaper_pick_first, Toast.LENGTH_SHORT).show();
                            setResult(RESULT_CANCELED);
                            finish();
                            return;
                        }
                        attachImage(source);
                    }
                });
            }
        }, "crop-decode").start();
    }

    private void attachImage(Bitmap source) {
        cropView = new CropView(this, source);
        cropView.setCrop(prefs.cropZoom(), prefs.cropOffsetX(), prefs.cropOffsetY());
        stage.addView(cropView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void buildShell() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);

        stage = new FrameLayout(this);
        root.addView(stage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView hint = new TextView(this);
        hint.setText(R.string.crop_hint);
        hint.setTextSize(12.5f);
        hint.setTextColor(0xFFF2F4F8);
        hint.setBackground(Ui.round(0x66000000, Ui.dp(this, 14)));
        hint.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
        FrameLayout.LayoutParams hintParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        hintParams.topMargin = Ui.dp(this, 28);
        root.addView(hint, hintParams);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(0xD9000000);
        bar.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 20));

        TextView reset = actionButton(getString(R.string.action_reset_crop), false);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (cropView != null) {
                    cropView.reset();
                }
            }
        });
        bar.addView(reset);

        View spacer = new View(this);
        bar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView cancel = actionButton(getString(R.string.action_cancel), false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setResult(RESULT_CANCELED);
                finish();
            }
        });
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cancelParams.rightMargin = Ui.dp(this, 8);
        bar.addView(cancel, cancelParams);

        TextView use = actionButton(getString(R.string.action_use), true);
        use.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (cropView == null) {
                    return;
                }
                prefs.setCrop(cropView.zoom(), cropView.offsetX(), cropView.offsetY());
                setResult(RESULT_OK, getIntent().putExtra(EXTRA_SAVED, true));
                finish();
            }
        });
        bar.addView(use);

        FrameLayout.LayoutParams barParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        root.addView(bar, barParams);

        setContentView(root);
    }

    private TextView actionButton(String text, boolean accent) {
        TextView button = new TextView(this);
        button.setText(text);
        button.setTextSize(14f);
        button.setGravity(Gravity.CENTER);
        button.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 12));
        button.setTextColor(accent ? ON_ACCENT : 0xFFEDEFF4);
        button.setBackground(Ui.ripple(accent ? ACCENT : BUTTON_BG, Ui.dp(this, 16), 0x33FFFFFF));
        return button;
    }

    private Bitmap loadImage() {
        String uriString = prefs.wallpaperUri();
        if (prefs.wallpaperMode() != Prefs.BG_CUSTOM || TextUtils.isEmpty(uriString)) {
            return null;
        }
        Uri uri = Uri.parse(uriString);
        try {
            int screenWidth = Math.max(1, getResources().getDisplayMetrics().widthPixels);
            int screenHeight = Math.max(1, getResources().getDisplayMetrics().heightPixels);

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            InputStream probe = getContentResolver().openInputStream(uri);
            try {
                BitmapFactory.decodeStream(probe, null, bounds);
            } finally {
                if (probe != null) {
                    probe.close();
                }
            }
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= screenWidth * 2
                    && bounds.outHeight / (sample * 2) >= screenHeight * 2) {
                sample *= 2;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            InputStream stream = getContentResolver().openInputStream(uri);
            try {
                return BitmapFactory.decodeStream(stream, null, options);
            } finally {
                if (stream != null) {
                    stream.close();
                }
            }
        } catch (Throwable t) {
            return null;
        }
    }

    /** The image drawn to fill the view, with the user's zoom and pan on top of that. */
    private static final class CropView extends View {

        private final Bitmap bitmap;
        private final Matrix matrix = new Matrix();
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private final ScaleGestureDetector scaler;

        private float zoom = 1f;
        private float offsetX;
        private float offsetY;
        private float lastX;
        private float lastY;

        CropView(Context context, Bitmap bitmap) {
            super(context);
            this.bitmap = bitmap;
            scaler = new ScaleGestureDetector(context,
                    new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                        @Override
                        public boolean onScale(ScaleGestureDetector detector) {
                            setZoom(zoom * detector.getScaleFactor(), offsetX, offsetY);
                            return true;
                        }
                    });
        }

        void setCrop(float zoom, float offsetX, float offsetY) {
            setZoom(zoom, offsetX, offsetY);
        }

        void setZoom(float value, float x, float y) {
            zoom = Math.max(1f, Math.min(MAX_ZOOM, value));
            offsetX = x;
            offsetY = y;
            clampOffsets();
            invalidate();
        }

        float zoom() {
            return zoom;
        }

        float offsetX() {
            return offsetX;
        }

        float offsetY() {
            return offsetY;
        }

        void reset() {
            setZoom(1f, 0f, 0f);
        }

        private float baseScale() {
            return Math.max(getWidth() / (float) bitmap.getWidth(),
                    getHeight() / (float) bitmap.getHeight());
        }

        private void clampOffsets() {
            int width = getWidth();
            int height = getHeight();
            if (width == 0 || height == 0) {
                return;
            }
            float scale = baseScale() * zoom;
            float limitX = Math.max(0f, (bitmap.getWidth() * scale - width) / (2f * width));
            float limitY = Math.max(0f, (bitmap.getHeight() * scale - height) / (2f * height));
            offsetX = Math.max(-limitX, Math.min(limitX, offsetX));
            offsetY = Math.max(-limitY, Math.min(limitY, offsetY));
        }

        private void updateMatrix() {
            int width = getWidth();
            int height = getHeight();
            float scale = baseScale() * zoom;
            matrix.setScale(scale, scale);
            matrix.postTranslate((width - bitmap.getWidth() * scale) / 2f + offsetX * width,
                    (height - bitmap.getHeight() * scale) / 2f + offsetY * height);
        }

        @Override
        protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            super.onSizeChanged(width, height, oldWidth, oldHeight);
            clampOffsets();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            updateMatrix();
            canvas.drawBitmap(bitmap, matrix, paint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            scaler.onTouchEvent(event);
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = event.getX();
                    lastY = event.getY();
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (scaler.isInProgress() || event.getPointerCount() > 1) {
                        lastX = event.getX();
                        lastY = event.getY();
                        break;
                    }
                    int width = getWidth();
                    int height = getHeight();
                    if (width > 0 && height > 0) {
                        offsetX += (event.getX() - lastX) / width;
                        offsetY += (event.getY() - lastY) / height;
                        lastX = event.getX();
                        lastY = event.getY();
                        clampOffsets();
                        invalidate();
                    }
                    break;
                default:
                    lastX = event.getX();
                    lastY = event.getY();
                    break;
            }
            return true;
        }
    }
}
