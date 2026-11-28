#!/usr/bin/env python3
"""1.35: per-widget resize (remembered) and previews in the add-widget picker."""

import io

def read(p):
    return io.open(p, encoding='utf-8').read()

def write(p, s):
    io.open(p, 'w', encoding='utf-8').write(s)

def sub(s, old, new, count=1):
    assert s.count(old) == count, (s.count(old), old[:80])
    return s.replace(old, new, 1)


SECTION = '''    // -------------------------------------------------------------- widgets

    /** The panel: Zenith's own widgets and every widget hosted from another app. */
    private void showWidgets() {
        if (widgetsDialog != null) {
            Dialog stale = widgetsDialog;
            widgetsDialog = null;
            stale.dismiss();
        }
        final Dialog dialog = new Dialog(this);
        widgetsDialog = dialog;
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dismissed) {
                if (widgetsDialog == dialog) {
                    widgetsDialog = null;
                }
            }
        });

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout box = sheetBox();
        scroll.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText(R.string.widgets_title);
        title.setTextSize(22f);
        title.setTextColor(pal.text);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        box.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(R.string.widgets_subtitle);
        subtitle.setTextSize(12f);
        subtitle.setTextColor(pal.textFaint);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subtitleParams.topMargin = Ui.dp(this, 3);
        box.addView(subtitle, subtitleParams);

        TextView add = dialogButton(getString(R.string.action_add_widget), true);
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showWidgetPicker();
            }
        });
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addParams.topMargin = Ui.dp(this, 14);
        box.addView(add, addParams);

        List<WidgetStore.Item> items = widgetStore.load();
        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.widgets_empty);
            empty.setTextSize(14f);
            empty.setTextColor(pal.textDim);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(Ui.dp(this, 12), Ui.dp(this, 36), Ui.dp(this, 12), Ui.dp(this, 28));
            box.addView(empty);
        }

        // A widget whose app was uninstalled has no provider any more: drop it quietly.
        List<WidgetStore.Item> kept = new ArrayList<>();
        boolean dropped = false;
        for (WidgetStore.Item item : items) {
            View card = buildWidgetCard(item);
            if (card == null) {
                dropped = true;
                continue;
            }
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardParams.topMargin = Ui.dp(this, 10);
            box.addView(card, cardParams);
            kept.add(item);
        }
        if (dropped) {
            widgetStore.save(kept);
        }

        TextView hint = new TextView(this);
        hint.setText(R.string.widgets_long_press);
        hint.setTextSize(11.5f);
        hint.setTextColor(pal.textFaint);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = Ui.dp(this, 18);
        box.addView(hint, hintParams);

        showSheet(dialog, scroll, true);
    }

    /** Null when the widget cannot be shown any more (its app is gone). */
    private View buildWidgetCard(final WidgetStore.Item item) {
        String name;
        String caption;
        View content;
        int heightDp = widgetStore.height(item.token(), -1);

        if (item.isApp()) {
            AppWidgetProviderInfo info = AppWidgetManager.getInstance(this).getAppWidgetInfo(item.hostId);
            if (info == null) {
                return null;
            }
            PackageManager pm = getPackageManager();
            try {
                name = pm.getApplicationLabel(
                        pm.getApplicationInfo(info.provider.getPackageName(), 0)).toString();
            } catch (Throwable t) {
                name = info.provider.getPackageName();
            }
            try {
                caption = info.loadLabel(pm);
            } catch (Throwable t) {
                caption = getString(R.string.widgets_from_apps);
            }
            AppWidgetHostView hostView;
            try {
                hostView = widgetHost.createView(this, item.hostId, info);
            } catch (Throwable t) {
                return null;
            }
            hostView.setAppWidget(item.hostId, info);
            content = hostView;
            if (heightDp < 0) {
                heightDp = defaultWidgetHeight(item);
            }
            pushWidgetSize(item.hostId, hostView);
        } else {
            name = WidgetViews.title(this, item.type);
            caption = WidgetViews.subtitle(this, item.type);
            View built = WidgetViews.build(this, pal, prefs, item.type, new Runnable() {
                @Override
                public void run() {
                    openNotepad();
                }
            });
            if (heightDp > 0) {
                // A resized built-in widget keeps its content centred in the taller card.
                FrameLayout frame = new FrameLayout(this);
                frame.addView(built, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER_VERTICAL));
                content = frame;
            } else {
                content = built;
            }
        }

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 16));
        card.setBackground(Ui.roundStroke(pal.card, Ui.dp(this, 22), Ui.dp(this, 1), pal.stroke));

        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);

        TextView nameView = new TextView(this);
        nameView.setText(name);
        nameView.setTextSize(15.5f);
        nameView.setTextColor(pal.text);
        nameView.setSingleLine(true);
        nameView.setEllipsize(TextUtils.TruncateAt.END);
        nameView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        names.addView(nameView);

        TextView captionView = new TextView(this);
        captionView.setText(caption);
        captionView.setTextSize(11.5f);
        captionView.setTextColor(pal.textFaint);
        captionView.setSingleLine(true);
        captionView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        captionParams.topMargin = Ui.dp(this, 2);
        names.addView(captionView, captionParams);

        card.addView(names);

        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                heightDp > 0 ? Ui.dp(this, heightDp) : ViewGroup.LayoutParams.WRAP_CONTENT);
        contentParams.topMargin = Ui.dp(this, 12);
        card.addView(content, contentParams);

        card.setLongClickable(true);
        card.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                showWidgetMenu(item);
                return true;
            }
        });
        return card;
    }

    /** How tall the widget is before the user resizes it. */
    private int defaultWidgetHeight(WidgetStore.Item item) {
        if (!item.isApp()) {
            return 150;
        }
        AppWidgetProviderInfo info = AppWidgetManager.getInstance(this).getAppWidgetInfo(item.hostId);
        if (info == null) {
            return 180;
        }
        return Math.max(120, Math.min(320, info.minHeight));
    }

    /** Tells the widget how much room it was actually given, so it can lay itself out. */
    private void pushWidgetSize(final int widgetId, final View hostView) {
        hostView.post(new Runnable() {
            @Override
            public void run() {
                int width = hostView.getWidth();
                int height = hostView.getHeight();
                if (width <= 0 || height <= 0) {
                    return;
                }
                float density = getResources().getDisplayMetrics().density;
                int widthDp = Math.round(width / density);
                int heightDp = Math.round(height / density);
                Bundle options = new Bundle();
                options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp);
                options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp);
                options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp);
                options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp);
                try {
                    AppWidgetManager.getInstance(MainActivity.this)
                            .updateAppWidgetOptions(widgetId, options);
                } catch (Throwable ignored) {
                    // the widget keeps the size it asked for
                }
            }
        });
    }

    private void showWidgetMenu(final WidgetStore.Item item) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox();
        addSectionLabel(box, widgetTitle(item));
        addSheetRow(box, getString(R.string.action_resize), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showWidgetResize(item);
            }
        });
        if (widgetStore.height(item.token(), -1) > 0) {
            addSheetRow(box, getString(R.string.action_use_default_size), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            widgetStore.clearHeight(item.token());
                            showWidgets();
                        }
                    });
        }
        addSheetRow(box, getString(R.string.action_remove_widget), true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                confirmAction(R.string.widget_remove_title, R.string.widget_remove_body,
                        new Runnable() {
                            @Override
                            public void run() {
                                removeWidget(item);
                            }
                        });
            }
        });
        addSheetRow(box, getString(R.string.close), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        showSheet(dialog, box, false);
    }

    /** A slider for the widget's height; the choice is stored with the widget. */
    private void showWidgetResize(final WidgetStore.Item item) {
        final int start = Math.max(WIDGET_MIN_HEIGHT,
                Math.min(WIDGET_MAX_HEIGHT, widgetStore.height(item.token(), defaultWidgetHeight(item))));
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox();

        addSectionLabel(box, widgetTitle(item));

        final TextView value = new TextView(this);
        value.setText(getString(R.string.widget_resize_value, start));
        value.setTextSize(24f);
        value.setTextColor(pal.accent);
        value.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        box.addView(value);

        TextView hint = new TextView(this);
        hint.setText(R.string.widget_resize_hint);
        hint.setTextSize(12f);
        hint.setTextColor(pal.textFaint);
        hint.setLineSpacing(0f, 1.2f);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = Ui.dp(this, 4);
        box.addView(hint, hintParams);

        final SeekBar bar = new SeekBar(this);
        bar.setMax(WIDGET_MAX_HEIGHT - WIDGET_MIN_HEIGHT);
        bar.setProgress(start - WIDGET_MIN_HEIGHT);
        bar.setProgressTintList(ColorStateList.valueOf(pal.accent));
        bar.setThumbTintList(ColorStateList.valueOf(pal.accent));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                value.setText(getString(R.string.widget_resize_value, progress + WIDGET_MIN_HEIGHT));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        barParams.topMargin = Ui.dp(this, 10);
        box.addView(bar, barParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = Ui.dp(this, 14);

        TextView cancel = dialogButton(getString(R.string.action_cancel), false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showWidgets();
            }
        });
        TextView apply = dialogButton(getString(R.string.action_apply), true);
        apply.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                widgetStore.setHeight(item.token(), bar.getProgress() + WIDGET_MIN_HEIGHT);
                dialog.dismiss();
                Toast.makeText(MainActivity.this, R.string.widget_resized,
                        Toast.LENGTH_SHORT).show();
                showWidgets();
            }
        });

        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cancelParams.rightMargin = Ui.dp(this, 8);
        actions.addView(cancel, cancelParams);
        actions.addView(apply, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(actions, actionsParams);

        showSheet(dialog, box, false);
    }

    private String widgetTitle(WidgetStore.Item item) {
        if (!item.isApp()) {
            return WidgetViews.title(this, item.type);
        }
        AppWidgetProviderInfo info = AppWidgetManager.getInstance(this).getAppWidgetInfo(item.hostId);
        if (info == null) {
            return getString(R.string.widgets_title);
        }
        try {
            return getPackageManager().getApplicationLabel(getPackageManager()
                    .getApplicationInfo(info.provider.getPackageName(), 0)).toString();
        } catch (Throwable t) {
            return info.provider.getPackageName();
        }
    }

    private void removeWidget(WidgetStore.Item item) {
        if (item.isApp()) {
            try {
                widgetHost.deleteAppWidgetId(item.hostId);
            } catch (Throwable ignored) {
                // the system already forgot it
            }
        }
        widgetStore.remove(item);
        Toast.makeText(this, R.string.widget_removed, Toast.LENGTH_SHORT).show();
        showWidgets();
    }

    private void refreshOpenWidgetPanel() {
        if (widgetsDialog != null && widgetsDialog.isShowing()) {
            showWidgets();
        }
    }

    /** Zenith's own widgets first, then everything the installed apps publish. */
    private void showWidgetPicker() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout box = sheetBox();
        scroll.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText(R.string.action_add_widget);
        title.setTextSize(22f);
        title.setTextColor(pal.text);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        box.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(R.string.widgets_subtitle);
        subtitle.setTextSize(12f);
        subtitle.setTextColor(pal.textFaint);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subtitleParams.topMargin = Ui.dp(this, 3);
        box.addView(subtitle, subtitleParams);

        addSectionLabel(box, getString(R.string.widgets_builtin));
        addBuiltInWidgetRow(box, dialog, WidgetStore.CLOCK);
        addBuiltInWidgetRow(box, dialog, WidgetStore.BATTERY);
        addBuiltInWidgetRow(box, dialog, WidgetStore.NOTES);

        addSectionLabel(box, getString(R.string.widgets_from_apps));
        List<AppWidgetProviderInfo> providers = new ArrayList<>();
        try {
            providers.addAll(AppWidgetManager.getInstance(this).getInstalledProviders());
        } catch (Throwable ignored) {
            // no widget service on this build
        }
        final PackageManager pm = getPackageManager();
        Collections.sort(providers, new Comparator<AppWidgetProviderInfo>() {
            @Override
            public int compare(AppWidgetProviderInfo a, AppWidgetProviderInfo b) {
                return appWidgetLabel(pm, a).compareToIgnoreCase(appWidgetLabel(pm, b));
            }
        });
        if (providers.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(R.string.widget_none_found);
            none.setTextSize(13.5f);
            none.setTextColor(pal.textDim);
            none.setLineSpacing(0f, 1.25f);
            none.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
            LinearLayout.LayoutParams noneParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            noneParams.topMargin = Ui.dp(this, 8);
            box.addView(none, noneParams);
        }
        for (AppWidgetProviderInfo info : providers) {
            addAppWidgetRow(box, dialog, pm, info);
        }

        showSheet(dialog, scroll, true);
    }

    private String appWidgetLabel(PackageManager pm, AppWidgetProviderInfo info) {
        String app;
        try {
            app = pm.getApplicationLabel(
                    pm.getApplicationInfo(info.provider.getPackageName(), 0)).toString();
        } catch (Throwable t) {
            app = info.provider.getPackageName();
        }
        return app + " " + info.loadLabel(pm);
    }

    /** The preview frame shared by both kinds of picker row. */
    private LinearLayout pickerCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 14));
        card.setBackground(Ui.ripple(pal.card, Ui.dp(this, 18), pal.ripple));
        return card;
    }

    private FrameLayout previewFrame() {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(Ui.round(pal.tileBg, Ui.dp(this, 16)));
        frame.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        return frame;
    }

    private void addPickerCaption(LinearLayout card, String name, String caption) {
        TextView nameView = new TextView(this);
        nameView.setText(name);
        nameView.setTextSize(14.5f);
        nameView.setTextColor(pal.text);
        nameView.setSingleLine(true);
        nameView.setEllipsize(TextUtils.TruncateAt.END);
        nameView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nameParams.topMargin = Ui.dp(this, 10);
        card.addView(nameView, nameParams);

        TextView captionView = new TextView(this);
        captionView.setText(caption);
        captionView.setTextSize(11.5f);
        captionView.setTextColor(pal.textFaint);
        captionView.setSingleLine(true);
        captionView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        captionParams.topMargin = Ui.dp(this, 2);
        card.addView(captionView, captionParams);
    }

    private void addBuiltInWidgetRow(LinearLayout parent, final Dialog dialog, final String type) {
        LinearLayout card = pickerCard();

        // A real, live copy of the widget, so the picker shows what will be added.
        FrameLayout preview = previewFrame();
        View sample = WidgetViews.build(this, pal, prefs, type, null);
        sample.setClickable(false);
        sample.setFocusable(false);
        preview.addView(sample, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_VERTICAL));
        card.addView(preview, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 116)));

        addPickerCaption(card, WidgetViews.title(this, type), WidgetViews.subtitle(this, type));

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                if (widgetStore.has(type)) {
                    Toast.makeText(MainActivity.this, R.string.widget_already_added,
                            Toast.LENGTH_SHORT).show();
                    showWidgets();
                    return;
                }
                widgetStore.add(new WidgetStore.Item(type, -1));
                Toast.makeText(MainActivity.this, R.string.widget_added, Toast.LENGTH_SHORT).show();
                showWidgets();
            }
        });

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 8);
        parent.addView(card, params);
    }

    private void addAppWidgetRow(LinearLayout parent, final Dialog dialog, PackageManager pm,
                                 final AppWidgetProviderInfo info) {
        LinearLayout card = pickerCard();

        FrameLayout preview = previewFrame();
        ImageView art = new ImageView(this);
        art.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Drawable picture = null;
        try {
            if (info.previewImage != 0) {
                Resources resources = pm.getResourcesForApplication(info.provider.getPackageName());
                picture = resources.getDrawable(info.previewImage);
            }
        } catch (Throwable ignored) {
            picture = null;
        }
        if (picture == null) {
            try {
                picture = pm.getApplicationIcon(info.provider.getPackageName());
            } catch (Throwable ignored) {
                picture = null;
            }
        }
        if (picture != null) {
            art.setImageDrawable(picture);
        }
        preview.addView(art, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        card.addView(preview, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 116)));

        String appName;
        try {
            appName = pm.getApplicationLabel(
                    pm.getApplicationInfo(info.provider.getPackageName(), 0)).toString();
        } catch (Throwable t) {
            appName = info.provider.getPackageName();
        }
        String label = info.loadLabel(pm);
        addPickerCaption(card, appName,
                label == null || label.isEmpty() ? getString(R.string.widgets_from_apps) : label);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                bindAppWidget(info);
            }
        });

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 8);
        parent.addView(card, params);
    }

    /**
     * A launcher has to ask the system for every widget it hosts. The first time, Android
     * shows its own "allow this app to place widgets?" dialog; later the same call succeeds
     * silently.
     */
    private void bindAppWidget(AppWidgetProviderInfo info) {
        if (widgetHost == null) {
            return;
        }
        final int widgetId;
        try {
            widgetId = widgetHost.allocateAppWidgetId();
        } catch (Throwable t) {
            Toast.makeText(this, R.string.widget_add_failed, Toast.LENGTH_SHORT).show();
            return;
        }

        boolean allowed = false;
        try {
            allowed = AppWidgetManager.getInstance(this)
                    .bindAppWidgetIdIfAllowed(widgetId, info.provider);
        } catch (Throwable ignored) {
            // fall through and ask the system
        }
        if (allowed) {
            widgetStore.add(new WidgetStore.Item(WidgetStore.APP, widgetId));
            Toast.makeText(this, R.string.widget_added, Toast.LENGTH_SHORT).show();
            showWidgets();
            return;
        }

        pendingWidgetId = widgetId;
        pendingWidgetProvider = info.provider;
        try {
            Intent intent = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider);
            startActivityForResult(intent, REQUEST_BIND_WIDGET);
        } catch (Throwable t) {
            pendingWidgetId = -1;
            pendingWidgetProvider = null;
            try {
                widgetHost.deleteAppWidgetId(widgetId);
            } catch (Throwable ignored) {
                // nothing to release
            }
            Toast.makeText(this, R.string.widget_add_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void finishWidgetBind(int resultCode) {
        final int widgetId = pendingWidgetId;
        ComponentName provider = pendingWidgetProvider;
        pendingWidgetId = -1;
        pendingWidgetProvider = null;
        if (widgetId < 0) {
            return;
        }
        boolean allowed = false;
        if (resultCode == RESULT_OK && provider != null) {
            try {
                allowed = AppWidgetManager.getInstance(this)
                        .bindAppWidgetIdIfAllowed(widgetId, provider);
            } catch (Throwable ignored) {
                // treated as a refusal
            }
        }
        if (!allowed) {
            try {
                widgetHost.deleteAppWidgetId(widgetId);
            } catch (Throwable ignored) {
                // nothing to release
            }
            Toast.makeText(this, R.string.widget_bind_denied, Toast.LENGTH_SHORT).show();
            return;
        }
        widgetStore.add(new WidgetStore.Item(WidgetStore.APP, widgetId));
        Toast.makeText(this, R.string.widget_added, Toast.LENGTH_SHORT).show();
        handler.post(new Runnable() {
            @Override
            public void run() {
                showWidgets();
            }
        });
    }

'''


# =============================================================== MainActivity
M = 'app/src/main/java/com/bouncerz/ui/MainActivity.java'
s = read(M)

lines = s.split('\n')
last_import = max(i for i, l in enumerate(lines) if l.startswith('import '))
wanted = [
    'import android.content.res.ColorStateList;',
    'import android.content.res.Resources;',
    'import android.graphics.drawable.Drawable;',
    'import android.widget.SeekBar;',
]
missing = [w for w in wanted if w not in s]
if missing:
    lines[last_import + 1:last_import + 1] = missing
    s = '\n'.join(lines)

s = sub(s, '    private static final int WIDGET_HOST_ID = 0x5A17;',
        '''    private static final int WIDGET_HOST_ID = 0x5A17;
    private static final int WIDGET_MIN_HEIGHT = 120;
    private static final int WIDGET_MAX_HEIGHT = 480;''')

start = s.index('    // -------------------------------------------------------------- widgets')
end = s.index('    private void openNotepad() {', start)
s = s[:start] + SECTION + s[end:]
write(M, s)
print('MainActivity: resizable widgets + picker previews')


# ================================================================= WidgetStore
W = 'app/src/main/java/com/bouncerz/ui/WidgetStore.java'
w = read(W)
w = sub(w, '''    void remove(Item item) {
        List<Item> items = load();
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).token().equals(item.token())) {
                items.remove(i);
                break;
            }
        }
        save(items);
    }''', '''    void remove(Item item) {
        List<Item> items = load();
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).token().equals(item.token())) {
                items.remove(i);
                break;
            }
        }
        save(items);
        clearHeight(item.token());
    }

    /** The height the user chose for this widget, or {@code fallback} if never resized. */
    int height(String token, int fallback) {
        for (String line : prefs.widgetSizes().split("\\n")) {
            int split = line.indexOf('=');
            if (split <= 0 || !line.substring(0, split).equals(token)) {
                continue;
            }
            try {
                return Integer.parseInt(line.substring(split + 1).trim());
            } catch (NumberFormatException e) {
                return fallback;
            }
        }
        return fallback;
    }

    void setHeight(String token, int heightDp) {
        int clamped = Math.max(120, Math.min(480, heightDp));
        StringBuilder text = new StringBuilder();
        boolean replaced = false;
        for (String line : prefs.widgetSizes().split("\\n")) {
            if (line.trim().isEmpty()) {
                continue;
            }
            int split = line.indexOf('=');
            if (split > 0 && line.substring(0, split).equals(token)) {
                if (!replaced) {
                    append(text, token + "=" + clamped);
                    replaced = true;
                }
                continue;
            }
            append(text, line.trim());
        }
        if (!replaced) {
            append(text, token + "=" + clamped);
        }
        prefs.setWidgetSizes(text.toString());
    }

    void clearHeight(String token) {
        StringBuilder text = new StringBuilder();
        for (String line : prefs.widgetSizes().split("\\n")) {
            if (line.trim().isEmpty()) {
                continue;
            }
            int split = line.indexOf('=');
            if (split > 0 && line.substring(0, split).equals(token)) {
                continue;
            }
            append(text, line.trim());
        }
        prefs.setWidgetSizes(text.toString());
    }

    private static void append(StringBuilder text, String line) {
        if (text.length() > 0) {
            text.append('\\n');
        }
        text.append(line);
    }''')
write(W, w)
print('WidgetStore: remembered heights')


# ======================================================================= Prefs
P = 'app/src/main/java/com/bouncerz/ui/Prefs.java'
p = read(P)
p = sub(p, '''    public void reset() {''', '''    /** Chosen widget heights, newline separated {@code token=dp} pairs. */
    public String widgetSizes() {
        return sp.getString("widgetSizes", "");
    }

    public void setWidgetSizes(String value) {
        sp.edit().putString("widgetSizes", value == null ? "" : value).apply();
    }

    public void reset() {''')
write(P, p)
print('Prefs: widget size storage')


# ===================================================================== strings
STRINGS = [
    ('action_resize', 'Resize', 'Tamaño', 'Taille', 'Größe'),
    ('action_apply', 'Apply', 'Aplicar', 'Appliquer', 'Übernehmen'),
    ('action_use_default_size', 'Use the default size', 'Usar el tamaño original',
     'Utiliser la taille par défaut', 'Standardgröße verwenden'),
    ('widget_resize_title', 'Widget height', 'Altura del widget', 'Hauteur du widget',
     'Widget-Höhe'),
    ('widget_resize_value', '%1$d dp', '%1$d dp', '%1$d dp', '%1$d dp'),
    ('widget_resize_hint',
     'Drag to make this widget taller or shorter. Zenith remembers it.',
     'Arrastra para hacer este widget más alto o más bajo. Zenith lo recuerda.',
     "Faites glisser pour rendre ce widget plus haut ou plus bas. Zenith s\\'en souvient.",
     'Ziehe, um dieses Widget höher oder niedriger zu machen. Zenith merkt sich das.'),
    ('widget_resized', 'Size updated', 'Tamaño actualizado', 'Taille mise à jour',
     'Größe aktualisiert'),
]

FILES = ['app/src/main/res/values/strings.xml',
         'app/src/main/res/values-es/strings.xml',
         'app/src/main/res/values-fr/strings.xml',
         'app/src/main/res/values-de/strings.xml']

for index, path in enumerate(FILES):
    text = read(path)
    block = []
    for row in STRINGS:
        assert 'name="%s"' % row[0] not in text, (path, row[0])
        block.append('    <string name="%s">%s</string>' % (row[0], row[index + 1]))
    text = sub(text, '</resources>', '\n'.join(block) + '\n</resources>')
    text = text.replace('Zenith OS · v1.34', 'Zenith OS · v1.35')
    write(path, text)
print('strings added in 4 locales')


# ===================================================================== version
b = read('build.sh')
b = sub(b, 'VERSION_NAME="1.34"', 'VERSION_NAME="1.35"')
b = sub(b, 'VERSION_CODE="38"', 'VERSION_CODE="39"')
write('build.sh', b)

R = 'README.md'
r = read(R)
r = sub(r, '''Adding one asks Android
for permission the first time; long-press a card to remove it.''',
        '''Adding one asks Android
for permission the first time, and the picker previews every widget before you commit:
Zenith's own are drawn live, app widgets show the preview image they ship. Long-press a
card to resize it (the height is remembered) or remove it.''')
r = r.replace('**v1.34**', '**v1.35**')
write(R, r)
print('README + version updated')
