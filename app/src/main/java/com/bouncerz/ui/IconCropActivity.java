package com.bouncerz.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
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

/**
 * Places a chosen picture inside a round icon: drag to move it, pinch to zoom. The launcher
 * shows every icon as a circle, so this is where a photo has to be lined up before it is
 * saved as an app icon.
 */
public class IconCropActivity extends EpicActivity {

    public static final String EXTRA_PACKAGE = "pkg";
    public static final String EXTRA_URI = "uri";

    private static final int ACCENT = 0xFFFFDD58;
    private static final int ON_ACCENT = 0xFF1A1400;
    private static final int BUTTON_BG = 0x33FFFFFF;

    private Prefs prefs;
    private String pkg;
    private String uriString;
    private FrameLayout stage;
    private CropView cropView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        pkg = getIntent().getStringExtra(EXTRA_PACKAGE);
        uriString = getIntent().getStringExtra(EXTRA_URI);
        if (TextUtils.isEmpty(pkg) || TextUtils.isEmpty(uriString)) {
            setResult(RESULT_CANCELED);
            finish();
            return;
        }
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
                            Toast.makeText(IconCropActivity.this,
                                    R.string.icon_crop_failed, Toast.LENGTH_SHORT).show();
                            setResult(RESULT_CANCELED);
                            finish();
                            return;
                        }
                        attachImage(source);
                    }
                });
            }
        }, "icon-decode").start();
    }

    private void attachImage(Bitmap source) {
        cropView = new CropView(this, source);
        cropView.setCrop(prefs.iconZoom(pkg), prefs.iconOffsetX(pkg), prefs.iconOffsetY(pkg));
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
        hint.setText(R.string.icon_crop_hint);
        hint.setTextSize(12.5f);
        hint.setTextColor(0xFFF2F4F8);
        hint.setBackground(Ui.round(0x66000000, Ui.dp(this, 14)));
        hint.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
        FrameLayout.LayoutParams hintParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        hintParams.topMargin = Ui.dp(this, 28);
        root.addView(hint, hintParams);

        TextView title = new TextView(this);
        title.setText(R.string.icon_crop_title);
        title.setTextSize(17f);
        title.setTextColor(0xFFF2F4F8);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium",
                android.graphics.Typeface.NORMAL));
        FrameLayout.LayoutParams titleParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        titleParams.topMargin = Ui.dp(this, 64);
        root.addView(title, titleParams);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(0xD9000000);
        bar.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 20));

        TextView center = actionButton(getString(R.string.action_center), false);
        center.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (cropView != null) {
                    cropView.reset();
                }
            }
        });
        bar.addView(center);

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

        TextView use = actionButton(getString(R.string.action_use_icon), true);
        use.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (cropView == null) {
                    return;
                }
                prefs.setCustomIcon(pkg, uriString);
                prefs.setIconCrop(pkg, cropView.zoom(), cropView.offsetX(), cropView.offsetY());
                AppRepo.get(IconCropActivity.this).clearIconCache();
                setResult(RESULT_OK, new android.content.Intent());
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
        Uri uri = Uri.parse(uriString);
        try {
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
            // 720px is plenty for an icon that is never drawn larger than a tile.
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= 720 && bounds.outHeight / (sample * 2) >= 720) {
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

    /** The picture inside the round frame, moved and zoomed by the gestures. */
    private static final class CropView extends View {

        private final CircularIcon preview;
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final ScaleGestureDetector scaler;

        private float zoom = 1f;
        private float offsetX;
        private float offsetY;
        private float lastX;
        private float lastY;

        CropView(Context context, Bitmap bitmap) {
            super(context);
            preview = new CircularIcon(new BitmapDrawable(context.getResources(), bitmap));
            scaler = new ScaleGestureDetector(context,
                    new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                        @Override
                        public boolean onScale(ScaleGestureDetector detector) {
                            setZoom(zoom * detector.getScaleFactor());
                            return true;
                        }
                    });
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(Ui.dp(context, 2));
            ring.setColor(0x66FFFFFF);
        }

        void setCrop(float zoom, float offsetX, float offsetY) {
            this.zoom = Math.max(1f, Math.min(CircularIcon.MAX_ZOOM, zoom));
            this.offsetX = Math.max(-1f, Math.min(1f, offsetX));
            this.offsetY = Math.max(-1f, Math.min(1f, offsetY));
            apply();
        }

        private void setZoom(float value) {
            zoom = Math.max(1f, Math.min(CircularIcon.MAX_ZOOM, value));
            apply();
        }

        private void apply() {
            preview.setCrop(zoom, offsetX, offsetY);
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
            zoom = 1f;
            offsetX = 0f;
            offsetY = 0f;
            apply();
        }

        private int side() {
            return Math.min(getWidth(), getHeight());
        }

        private float slack() {
            return Math.max(0f, side() * (zoom - 1f) / 2f);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int side = side();
            if (side <= 0) {
                return;
            }
            float left = (getWidth() - side) / 2f;
            float top = (getHeight() - side) / 2f;
            preview.setBounds(Math.round(left), Math.round(top),
                    Math.round(left + side), Math.round(top + side));
            preview.draw(canvas);
            canvas.drawCircle(getWidth() / 2f, getHeight() / 2f, side / 2f, ring);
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
                    float slack = slack();
                    if (slack > 1f) {
                        offsetX = Math.max(-1f, Math.min(1f,
                                offsetX + (event.getX() - lastX) / slack));
                        offsetY = Math.max(-1f, Math.min(1f,
                                offsetY + (event.getY() - lastY) / slack));
                        apply();
                    }
                    lastX = event.getX();
                    lastY = event.getY();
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
