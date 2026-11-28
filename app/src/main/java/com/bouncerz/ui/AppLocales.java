package com.bouncerz.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.text.TextUtils;

import java.util.Locale;

/** Applies the language picked during setup to the whole app, on every Android version. */
final class AppLocales {

    private AppLocales() {
    }

    /** Returns a context whose resources are in the chosen language, or the original one. */
    static Context wrap(Context base) {
        if (base == null) {
            return null;
        }
        String tag;
        try {
            tag = new Prefs(base).language();
        } catch (Throwable t) {
            return base;
        }
        if (TextUtils.isEmpty(tag)) {
            // Empty means "whatever the phone is set to".
            return base;
        }
        Locale locale = Locale.forLanguageTag(tag);
        if (TextUtils.isEmpty(locale.getLanguage())) {
            return base;
        }
        try {
            Configuration config = new Configuration(base.getResources().getConfiguration());
            config.setLocale(locale);
            config.setLayoutDirection(locale);
            return base.createConfigurationContext(config);
        } catch (Throwable t) {
            return base;
        }
    }
}
