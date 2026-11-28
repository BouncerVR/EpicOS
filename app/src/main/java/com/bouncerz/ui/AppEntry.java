package com.bouncerz.ui;

import android.content.ComponentName;
import android.graphics.drawable.Drawable;

/** One launchable application. */
public class AppEntry {

    public final String label;
    public final String pkg;
    public final ComponentName component;
    /** Set for the tiles Epic ships itself; they keep their own name and icon. */
    public boolean builtIn;

    private Drawable icon;
    /**
     * An installed app's icon is decoded the first time a tile shows it, not for every app in
     * the scan: a phone with 200 apps would otherwise pay for 200 icons to show 20.
     */
    private boolean iconPending;

    public AppEntry(String label, String pkg, ComponentName component, Drawable icon) {
        this(label, pkg, component, icon, false);
    }

    AppEntry(String label, String pkg, ComponentName component, Drawable icon, boolean lazy) {
        this.label = label;
        this.pkg = pkg;
        this.component = component;
        this.icon = icon;
        this.iconPending = lazy;
    }

    public Drawable icon() {
        if (iconPending) {
            iconPending = false;
            icon = AppRepo.installedIcon(pkg, component);
        }
        return icon;
    }
}
