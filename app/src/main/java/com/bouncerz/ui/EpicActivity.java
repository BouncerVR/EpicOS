package com.bouncerz.ui;

import android.app.Activity;
import android.content.Context;

/** Every screen in the launcher, so the chosen language applies to all of them. */
public class EpicActivity extends Activity {

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppLocales.wrap(base));
    }
}
