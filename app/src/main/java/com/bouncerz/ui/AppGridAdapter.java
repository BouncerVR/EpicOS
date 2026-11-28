package com.bouncerz.ui;

import android.content.Context;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Adapter for the all-apps grid. */
public class AppGridAdapter extends BaseAdapter {

    /** How long after the drawer opens the staggered entrance keeps running. */
    private static final long ENTER_WINDOW = 600L;
    private static final int ENTER_STEP = 16;
    private static final int ENTER_LIMIT = 16;

    private final Context context;
    private final List<AppEntry> items = new ArrayList<>();

    private int labelColor = 0xB3FFFFFF;
    private int subtitleColor = 0x66FFFFFF;
    private int accentColor = 0xFFFFFFFF;
    /** Apps and folders the drawer should mark as locked behind the password. */
    private Set<String> lockedPkgs = Collections.emptySet();
    private int tileColor = 0x1AFFFFFF;
    private int rippleColor = 0x40FFFFFF;
    private int iconPadding;
    private int iconDp = 52;
    private float labelSp = 11f;
    private float subtitleSp = 9f;
    private int shape;
    private float tileRadius;
    private float pressRadius;
    private long enterAt;

    public AppGridAdapter(Context context) {
        this.context = context;
    }

    public void setStyle(Palette palette, int shape) {
        labelColor = palette.textDim;
        subtitleColor = palette.textFaint;
        accentColor = palette.accent;
        tileColor = palette.tileBg;
        rippleColor = palette.ripple;
        this.shape = shape;
        iconPadding = Ui.dp(context, iconDp >= 56 ? 10 : 8);
        tileRadius = Ui.tileRadius(context, shape, iconDp);
        pressRadius = Ui.dp(context, 18);
        notifyDataSetChanged();
    }

    /** Drawer tiles follow the screen size, so a tablet does not show phone-sized icons. */
    public void setIconDp(int dp) {
        if (dp == iconDp) {
            return;
        }
        iconDp = dp;
        iconPadding = Ui.dp(context, dp >= 56 ? 10 : 8);
        tileRadius = Ui.tileRadius(context, shape, dp);
        notifyDataSetChanged();
    }

    /** Drawer labels grow with the screen class, so they stay readable on a tablet. */
    public void setLabelSp(float sp) {
        if (sp == labelSp) {
            return;
        }
        labelSp = sp;
        subtitleSp = sp - 2f;
        notifyDataSetChanged();
    }

    /** Locked apps say so under the name, the same padlock idea as on the home screen. */
    public void setLockedApps(Set<String> pkgs) {
        lockedPkgs = pkgs == null ? Collections.<String>emptySet() : pkgs;
        notifyDataSetChanged();
    }

    public void setItems(List<AppEntry> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    /** Lets the grid ease in tile by tile the next time it is laid out. */
    public void animateIn() {
        enterAt = SystemClock.uptimeMillis();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public AppEntry getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView;
        if (view == null) {
            view = LayoutInflater.from(context).inflate(R.layout.item_app, parent, false);
        }
        ImageView icon = (ImageView) view.findViewById(R.id.icon);
        ViewGroup.LayoutParams iconParams = icon.getLayoutParams();
        int iconPx = Ui.dp(context, iconDp);
        if (iconParams != null && iconParams.width != iconPx) {
            iconParams.width = iconPx;
            iconParams.height = iconPx;
            icon.setLayoutParams(iconParams);
        }
        TextView label = (TextView) view.findViewById(R.id.label);
        TextView subtitle = (TextView) view.findViewById(R.id.subtitle);
        AppEntry entry = items.get(position);

        icon.setImageDrawable(entry.icon());
        icon.setPadding(iconPadding, iconPadding, iconPadding, iconPadding);
        icon.setBackground(Ui.round(tileColor, tileRadius));

        label.setText(entry.label);
        label.setTextSize(labelSp);
        label.setTextColor(labelColor);

        // The two tiles Epic ships itself say so under the name.
        if (entry.builtIn) {
            subtitle.setText(R.string.built_in);
            subtitle.setTextSize(subtitleSp);
            subtitle.setTextColor(subtitleColor);
            subtitle.setVisibility(View.VISIBLE);
        } else if (lockedPkgs.contains(entry.pkg)) {
            subtitle.setText(R.string.locked_badge);
            subtitle.setTextSize(subtitleSp);
            subtitle.setTextColor(accentColor);
            subtitle.setVisibility(View.VISIBLE);
        } else {
            subtitle.setVisibility(View.GONE);
        }

        view.setBackground(Ui.ripple(0x00000000, pressRadius, rippleColor));
        enter(view, position);
        return view;
    }

    /**
     * The drawer's tiles come up in a short wave instead of appearing all at once. After
     * the window closes every recycled tile is put back to rest, so scrolling is untouched.
     */
    private void enter(View view, int position) {
        view.animate().cancel();
        if (enterAt > 0L && SystemClock.uptimeMillis() - enterAt < ENTER_WINDOW) {
            view.setAlpha(0f);
            view.setTranslationY(Ui.dp(context, 12));
            view.animate().alpha(1f).translationY(0f)
                    .setStartDelay(Math.min(position, ENTER_LIMIT) * ENTER_STEP)
                    .setDuration(Fx.NORMAL)
                    .setInterpolator(new DecelerateInterpolator(1.7f)).start();
            return;
        }
        view.setAlpha(1f);
        view.setTranslationY(0f);
        if (enterAt > 0L) {
            enterAt = 0L;
        }
    }
}
