    // -------------------------------------------------------------- widgets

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
        int appWidgetHeight = -1;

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
            appWidgetHeight = Math.max(120, Math.min(320, info.minHeight));
            pushWidgetSize(item.hostId, hostView);
        } else {
            name = WidgetViews.title(this, item.type);
            caption = WidgetViews.subtitle(this, item.type);
            content = WidgetViews.build(this, pal, prefs, item.type, new Runnable() {
                @Override
                public void run() {
                    openNotepad();
                }
            });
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
                appWidgetHeight > 0 ? Ui.dp(this, appWidgetHeight)
                        : ViewGroup.LayoutParams.WRAP_CONTENT);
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

    private void addBuiltInWidgetRow(LinearLayout parent, final Dialog dialog, final String type) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        row.setBackground(Ui.ripple(pal.card, Ui.dp(this, 16), pal.ripple));

        TextView name = new TextView(this);
        name.setText(WidgetViews.title(this, type));
        name.setTextSize(15f);
        name.setTextColor(pal.text);
        row.addView(name);

        TextView caption = new TextView(this);
        caption.setText(WidgetViews.subtitle(this, type));
        caption.setTextSize(11.5f);
        caption.setTextColor(pal.textFaint);
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        captionParams.topMargin = Ui.dp(this, 2);
        row.addView(caption, captionParams);

        row.setOnClickListener(new View.OnClickListener() {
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
        parent.addView(row, params);
    }

    private void addAppWidgetRow(LinearLayout parent, final Dialog dialog, PackageManager pm,
                                 final AppWidgetProviderInfo info) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        row.setBackground(Ui.ripple(pal.card, Ui.dp(this, 16), pal.ripple));

        ImageView icon = new ImageView(this);
        try {
            icon.setImageDrawable(pm.getApplicationIcon(info.provider.getPackageName()));
        } catch (Throwable ignored) {
            // leave the row without an icon
        }
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));

        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);

        TextView name = new TextView(this);
        try {
            name.setText(pm.getApplicationLabel(
                    pm.getApplicationInfo(info.provider.getPackageName(), 0)));
        } catch (Throwable t) {
            name.setText(info.provider.getPackageName());
        }
        name.setTextSize(15f);
        name.setTextColor(pal.text);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        names.addView(name);

        TextView caption = new TextView(this);
        String label = info.loadLabel(pm);
        caption.setText(label == null || label.isEmpty()
                ? getString(R.string.widgets_from_apps) : label);
        caption.setTextSize(11.5f);
        caption.setTextColor(pal.textFaint);
        caption.setSingleLine(true);
        caption.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        captionParams.topMargin = Ui.dp(this, 2);
        names.addView(caption, captionParams);

        LinearLayout.LayoutParams namesParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        namesParams.leftMargin = Ui.dp(this, 12);
        row.addView(names, namesParams);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                bindAppWidget(info);
            }
        });

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 8);
        parent.addView(row, params);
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

