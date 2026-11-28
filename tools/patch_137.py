#!/usr/bin/env python3
"""1.37: widgets live on a home page and can be dragged anywhere on it."""

import io

def read(p):
    return io.open(p, encoding='utf-8').read()

def write(p, s):
    io.open(p, 'w', encoding='utf-8').write(s)

def sub(s, old, new, count=1):
    assert s.count(old) == count, (s.count(old), old[:80])
    return s.replace(old, new, 1)


SECTION = r'''    // -------------------------------------------------------------- widgets

    /** Built once: the home page the widgets float on, shown instead of the app grid. */
    private void buildWidgetPage() {
        if (widgetPage != null) {
            return;
        }
        widgetPage = new FrameLayout(this);
        widgetPage.setVisibility(View.GONE);
        widgetPage.setClickable(true);
        root.addView(widgetPage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        widgetPageColumn = new LinearLayout(this);
        widgetPageColumn.setOrientation(LinearLayout.VERTICAL);
        int horizontal = Ui.dp(this, 20);
        widgetPageColumn.setPadding(horizontal, Ui.dp(this, 14), horizontal, Ui.dp(this, 12));
        widgetPage.addView(widgetPageColumn, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        widgetPageTitle = new TextView(this);
        widgetPageTitle.setText(R.string.widgets_title);
        widgetPageTitle.setTextSize(22f);
        widgetPageTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        header.addView(widgetPageTitle, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        widgetPageClose = new TextView(this);
        widgetPageClose.setText(R.string.close);
        widgetPageClose.setTextSize(13f);
        widgetPageClose.setGravity(Gravity.CENTER);
        widgetPageClose.setPadding(Ui.dp(this, 16), Ui.dp(this, 9), Ui.dp(this, 16), Ui.dp(this, 9));
        widgetPageClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeWidgetPage();
            }
        });
        header.addView(widgetPageClose);
        widgetPageColumn.addView(header);

        widgetPageHint = new TextView(this);
        widgetPageHint.setText(R.string.widgets_page_hint);
        widgetPageHint.setTextSize(11.5f);
        widgetPageHint.setLineSpacing(0f, 1.2f);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = Ui.dp(this, 4);
        widgetPageColumn.addView(widgetPageHint, hintParams);

        widgetCanvas = new FrameLayout(this);
        LinearLayout.LayoutParams canvasParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        canvasParams.topMargin = Ui.dp(this, 10);
        widgetPageColumn.addView(widgetCanvas, canvasParams);

        TextView add = new TextView(this);
        add.setTag("widgetAdd");
        add.setText(R.string.action_add_widget);
        add.setTextSize(14f);
        add.setGravity(Gravity.CENTER);
        add.setPadding(0, Ui.dp(this, 13), 0, Ui.dp(this, 13));
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showWidgetPicker();
            }
        });
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addParams.topMargin = Ui.dp(this, 12);
        widgetPageColumn.addView(add, addParams);

        styleWidgetPage();
    }

    private void styleWidgetPage() {
        if (widgetPage == null) {
            return;
        }
        widgetPageTitle.setTextColor(pal.text);
        widgetPageHint.setTextColor(pal.textFaint);
        widgetPageClose.setTextColor(pal.textDim);
        widgetPageClose.setBackground(Ui.ripple(pal.card, Ui.dp(this, 16), pal.ripple));
        for (int i = 0; i < widgetPageColumn.getChildCount(); i++) {
            View child = widgetPageColumn.getChildAt(i);
            if ("widgetAdd".equals(child.getTag())) {
                child.setTextColor(pal.onAccent);
                child.setBackground(Ui.ripple(pal.accent, Ui.dp(this, 16), pal.ripple));
            }
        }
    }

    /** The Widgets chip toggles the page, so the chip is both the way in and the way out. */
    private void showWidgets() {
        if (widgetPageOpen) {
            closeWidgetPage();
        } else {
            openWidgetPage();
        }
    }

    private void openWidgetPage() {
        if (widgetPage == null) {
            return;
        }
        if (drawerOpen) {
            closeDrawer();
        }
        widgetPageOpen = true;
        homeContainer.setVisibility(View.GONE);
        widgetPage.setVisibility(View.VISIBLE);
        widgetPage.setAlpha(0f);
        widgetPage.animate().alpha(1f).setDuration(160).start();
        rebuildWidgetCanvas();
    }

    private void closeWidgetPage() {
        if (widgetPage == null || !widgetPageOpen) {
            return;
        }
        widgetPageOpen = false;
        widgetPage.animate().alpha(0f).setDuration(140).withEndAction(new Runnable() {
            @Override
            public void run() {
                widgetPage.setVisibility(View.GONE);
                homeContainer.setVisibility(View.VISIBLE);
            }
        }).start();
    }

    /** Replaces the floating cards; positions are fractions of the free space on the page. */
    private void rebuildWidgetCanvas() {
        if (widgetCanvas == null) {
            return;
        }
        widgetCanvas.removeAllViews();
        List<WidgetStore.Item> items = widgetStore.load();
        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.widgets_empty);
            empty.setTextSize(14f);
            empty.setTextColor(pal.textDim);
            empty.setGravity(Gravity.CENTER);
            empty.setLineSpacing(0f, 1.25f);
            empty.setPadding(Ui.dp(this, 24), 0, Ui.dp(this, 24), 0);
            widgetCanvas.addView(empty, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            return;
        }
        widgetCanvas.post(new Runnable() {
            @Override
            public void run() {
                int width = widgetCanvas.getWidth();
                int height = widgetCanvas.getHeight();
                if (width <= 0 || height <= 0) {
                    return;
                }
                widgetCanvas.removeAllViews();
                List<WidgetStore.Item> list = widgetStore.load();
                List<WidgetStore.Item> kept = new ArrayList<>();
                int placed = 0;
                for (WidgetStore.Item item : list) {
                    View card = buildPlacedWidget(item, width, height, placed);
                    if (card == null) {
                        continue;
                    }
                    widgetCanvas.addView(card);
                    kept.add(item);
                    placed++;
                }
                if (kept.size() != list.size()) {
                    widgetStore.save(kept);
                }
            }
        });
    }

    /** One floating widget card, with a drag bar across the top. */
    private View buildPlacedWidget(final WidgetStore.Item item, int canvasWidth, int canvasHeight,
                                   int index) {
        int heightDp = widgetStore.height(item.token(), -1);
        int maxContent = Math.max(Ui.dp(this, 120), canvasHeight - Ui.dp(this, 110));
        View content;
        String name;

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
            AppWidgetHostView hostView;
            try {
                hostView = widgetHost.createView(this, item.hostId, info);
            } catch (Throwable t) {
                return null;
            }
            hostView.setAppWidget(item.hostId, info);
            content = hostView;
            if (heightDp < 0) {
                heightDp = Math.max(120, Math.min(320, info.minHeight));
            }
            pushWidgetSize(item.hostId, hostView);
        } else {
            name = WidgetViews.title(this, item.type);
            View built = WidgetViews.build(this, pal, prefs, item.type, new Runnable() {
                @Override
                public void run() {
                    openNotepad();
                }
            });
            if (heightDp < 0) {
                heightDp = 150;
            }
            FrameLayout frame = new FrameLayout(this);
            frame.addView(built, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER_VERTICAL));
            content = frame;
        }

        final LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.roundStroke(pal.cardStrong, Ui.dp(this, 22), Ui.dp(this, 1), pal.stroke));
        card.setClipToOutline(true);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 6));

        TextView title = new TextView(this);
        title.setText(name);
        title.setTextSize(12.5f);
        title.setTextColor(pal.textDim);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        bar.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView grip = new TextView(this);
        grip.setText("\u2807");
        grip.setTextSize(15f);
        grip.setTextColor(pal.textFaint);
        grip.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 4), 0);
        bar.addView(grip);

        card.addView(bar);

        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.min(Ui.dp(this, heightDp), maxContent));
        contentParams.leftMargin = Ui.dp(this, 12);
        contentParams.rightMargin = Ui.dp(this, 12);
        contentParams.bottomMargin = Ui.dp(this, 12);
        card.addView(content, contentParams);

        card.setLayoutParams(new FrameLayout.LayoutParams(
                Math.round(canvasWidth * 0.9f), ViewGroup.LayoutParams.WRAP_CONTENT));

        attachWidgetDrag(bar, card, item, canvasWidth, canvasHeight);

        final int slot = index;
        card.post(new Runnable() {
            @Override
            public void run() {
                int width = card.getWidth();
                int height = card.getHeight();
                float freeX = Math.max(1f, canvasWidth() - width);
                float freeY = Math.max(1f, canvasHeight() - height);
                float[] place = widgetStore.place(item.token());
                float fractionX = place != null ? place[0] : 0.5f;
                float fractionY = place != null ? place[1]
                        : Math.min(0.9f, 0.05f + slot * 0.16f);
                card.setX(clamp(fractionX) * freeX);
                card.setY(clamp(fractionY) * freeY);
            }
        });
        return card;
    }

    private int canvasWidth() {
        return widgetCanvas == null ? 0 : widgetCanvas.getWidth();
    }

    private int canvasHeight() {
        return widgetCanvas == null ? 0 : widgetCanvas.getHeight();
    }

    private static float clamp(float fraction) {
        return Math.max(0f, Math.min(1f, fraction));
    }

    /** Drag the card by its title bar; a tap on the bar opens the widget's menu. */
    private void attachWidgetDrag(View bar, final View card, final WidgetStore.Item item,
                                  final int canvasWidth, final int canvasHeight) {
        bar.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            private float downY;
            private float startX;
            private float startY;
            private boolean dragging;

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        startX = card.getX();
                        startY = card.getY();
                        dragging = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - downX;
                        float dy = event.getRawY() - downY;
                        if (!dragging && Math.hypot(dx, dy) > Ui.dp(MainActivity.this, 6)) {
                            dragging = true;
                            card.bringToFront();
                            card.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                            card.animate().scaleX(1.03f).scaleY(1.03f).setDuration(80).start();
                        }
                        if (dragging) {
                            float freeX = Math.max(0f, canvasWidth - card.getWidth());
                            float freeY = Math.max(0f, canvasHeight - card.getHeight());
                            card.setX(Math.max(0f, Math.min(freeX, startX + dx)));
                            card.setY(Math.max(0f, Math.min(freeY, startY + dy)));
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (dragging) {
                            card.animate().scaleX(1f).scaleY(1f).setDuration(80).start();
                            float freeX = Math.max(1f, canvasWidth - card.getWidth());
                            float freeY = Math.max(1f, canvasHeight - card.getHeight());
                            widgetStore.setPlace(item.token(), card.getX() / freeX,
                                    card.getY() / freeY);
                        } else if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                            showWidgetMenu(item);
                        }
                        dragging = false;
                        return true;
                    default:
                        return false;
                }
            }
        });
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
        if (widgetStore.height(item.token(), -1) > 0
                || widgetStore.place(item.token()) != null) {
            addSheetRow(box, getString(R.string.action_use_default_size), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            widgetStore.clearHeight(item.token());
                            widgetStore.clearPlace(item.token());
                            rebuildWidgetCanvas();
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
                rebuildWidgetCanvas();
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
        rebuildWidgetCanvas();
    }

    private void refreshOpenWidgetPanel() {
        if (widgetPageOpen) {
            rebuildWidgetCanvas();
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
                    return;
                }
                widgetStore.add(new WidgetStore.Item(type, -1));
                Toast.makeText(MainActivity.this, R.string.widget_added, Toast.LENGTH_SHORT).show();
                rebuildWidgetCanvas();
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
            rebuildWidgetCanvas();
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
                rebuildWidgetCanvas();
            }
        });
    }

'''


# =============================================================== MainActivity
M = 'app/src/main/java/com/bouncerz/ui/MainActivity.java'
s = read(M)

s = sub(s, '''    private AppWidgetHost widgetHost;
    private WidgetStore widgetStore;
    private Dialog widgetsDialog;''', '''    private AppWidgetHost widgetHost;
    private WidgetStore widgetStore;
    private FrameLayout widgetPage;
    private LinearLayout widgetPageColumn;
    private FrameLayout widgetCanvas;
    private TextView widgetPageTitle;
    private TextView widgetPageHint;
    private TextView widgetPageClose;
    private boolean widgetPageOpen;''')

s = sub(s, '''        setupWindow();
        wireListeners();
''', '''        setupWindow();
        wireListeners();
        buildWidgetPage();
''')

s = sub(s, '''        if (drawerOpen) {
            closeDrawer();
        }
        // On the home screen back does nothing, like every launcher.
    }''', '''        if (drawerOpen) {
            closeDrawer();
            return;
        }
        if (widgetPageOpen) {
            closeWidgetPage();
        }
        // On the home screen back does nothing, like every launcher.
    }''')

s = sub(s, '''                drawerPanel.setPadding(horizontal, top + Ui.dp(MainActivity.this, 16), horizontal,
                        bottom + Ui.dp(MainActivity.this, 10));''',
        '''                drawerPanel.setPadding(horizontal, top + Ui.dp(MainActivity.this, 16), horizontal,
                        bottom + Ui.dp(MainActivity.this, 10));
                if (widgetPageColumn != null) {
                    widgetPageColumn.setPadding(horizontal, top + Ui.dp(MainActivity.this, 14),
                            horizontal, bottom + Ui.dp(MainActivity.this, 12));
                }''')

s = sub(s, '''        if (rebuild) {
            rebuildHome();
            rebuildDock();
        }
        updateBattery();''', '''        if (rebuild) {
            rebuildHome();
            rebuildDock();
        }
        styleWidgetPage();
        if (rebuild && widgetPageOpen) {
            rebuildWidgetCanvas();
        }
        updateBattery();''')

s = sub(s, '''    private void openDrawer(boolean focusSearch) {
        if (drawerOpen) {''', '''    private void openDrawer(boolean focusSearch) {
        if (widgetPageOpen) {
            closeWidgetPage();
        }
        if (drawerOpen) {''')

start = s.index('    // -------------------------------------------------------------- widgets')
end = s.index('    private void openNotepad() {', start)
s = s[:start] + SECTION + s[end:]
write(M, s)
print('MainActivity: widgets now live on a draggable home page')


# ================================================================= WidgetStore
W = 'app/src/main/java/com/bouncerz/ui/WidgetStore.java'
w = read(W)
w = sub(w, '''    void clearHeight(String token) {''', '''    /** Where the card sits on the page, as fractions of the free space; null if never moved. */
    float[] place(String token) {
        for (String line : prefs.widgetPlaces().split("\\n")) {
            int split = line.indexOf('=');
            if (split <= 0 || !line.substring(0, split).equals(token)) {
                continue;
            }
            String[] parts = line.substring(split + 1).split(",");
            if (parts.length != 2) {
                return null;
            }
            try {
                return new float[]{Float.parseFloat(parts[0]), Float.parseFloat(parts[1])};
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    void setPlace(String token, float fractionX, float fractionY) {
        String value = token + "=" + clamp(fractionX) + "," + clamp(fractionY);
        StringBuilder text = new StringBuilder();
        boolean replaced = false;
        for (String line : prefs.widgetPlaces().split("\\n")) {
            if (line.trim().isEmpty()) {
                continue;
            }
            int split = line.indexOf('=');
            if (split > 0 && line.substring(0, split).equals(token)) {
                if (!replaced) {
                    append(text, value);
                    replaced = true;
                }
                continue;
            }
            append(text, line.trim());
        }
        if (!replaced) {
            append(text, value);
        }
        prefs.setWidgetPlaces(text.toString());
    }

    void clearPlace(String token) {
        StringBuilder text = new StringBuilder();
        for (String line : prefs.widgetPlaces().split("\\n")) {
            if (line.trim().isEmpty()) {
                continue;
            }
            int split = line.indexOf('=');
            if (split > 0 && line.substring(0, split).equals(token)) {
                continue;
            }
            append(text, line.trim());
        }
        prefs.setWidgetPlaces(text.toString());
    }

    private static float clamp(float fraction) {
        return Math.max(0f, Math.min(1f, fraction));
    }

    void clearHeight(String token) {''')

w = sub(w, '''        save(items);
        clearHeight(item.token());''', '''        save(items);
        clearHeight(item.token());
        clearPlace(item.token());''')
write(W, w)
print('WidgetStore: remembered positions')


# ====================================================================== Prefs
P = 'app/src/main/java/com/bouncerz/ui/Prefs.java'
p = read(P)
p = sub(p, '    public void reset() {', '''    /** Widget positions on the home page, newline separated {@code token=x,y} pairs. */
    public String widgetPlaces() {
        return sp.getString("widgetPlaces", "");
    }

    public void setWidgetPlaces(String value) {
        sp.edit().putString("widgetPlaces", value == null ? "" : value).apply();
    }

    public void reset() {''')
write(P, p)


# ==================================================================== strings
NEW = [
    ('widgets_page_hint',
     'Drag a widget by its name bar to move it. Tap the name bar for size and removal.',
     'Arrastra un widget por su barra de nombre para moverlo. Toca la barra para el tamaño y quitarlo.',
     "Faites glisser un widget par sa barre de nom pour le déplacer. Touchez la barre pour la taille et le retrait.",
     'Ziehe ein Widget an seiner Namensleiste, um es zu verschieben. Tippe auf die Leiste für Größe und Entfernen.'),
]
EMPTY = {
    'app/src/main/res/values/strings.xml': (
        'No widgets yet. Add one above.', 'No widgets yet. Add one below.'),
    'app/src/main/res/values-es/strings.xml': (
        'Aún no hay widgets. Añade uno arriba.', 'Aún no hay widgets. Añade uno abajo.'),
    'app/src/main/res/values-de/strings.xml': (
        'Noch keine Widgets. Füge oben eines hinzu.', 'Noch keine Widgets. Füge unten eines hinzu.'),
}

FILES = ['app/src/main/res/values/strings.xml',
         'app/src/main/res/values-es/strings.xml',
         'app/src/main/res/values-fr/strings.xml',
         'app/src/main/res/values-de/strings.xml']

for index, path in enumerate(FILES):
    text = read(path)
    if path in EMPTY:
        text = sub(text, '<string name="widgets_empty">%s</string>' % EMPTY[path][0],
                   '<string name="widgets_empty">%s</string>' % EMPTY[path][1])
    block = []
    for row in NEW:
        assert 'name="%s"' % row[0] not in text, (path, row[0])
        block.append('    <string name="%s">%s</string>' % (row[0], row[index + 1]))
    text = sub(text, '</resources>', '\n'.join(block) + '\n</resources>')
    text = text.replace('Zenith OS · v1.36', 'Zenith OS · v1.37')
    write(path, text)
print('strings updated')


# ===================================================================== version
b = read('build.sh')
b = sub(b, 'VERSION_NAME="1.36"', 'VERSION_NAME="1.37"')
b = sub(b, 'VERSION_CODE="40"', 'VERSION_CODE="41"')
write('build.sh', b)

R = 'README.md'
r = read(R)
r = sub(r, '''The **Widgets** chip in the home bar opens the widget panel.''',
        '''The **Widgets** chip in the home bar opens the widget page — a home screen surface that
replaces the app grid while it is open.''')
r = sub(r, '''The panel is deliberately a
panel rather than free placement on the wallpaper, so the home layout stays fixed.''',
        '''Every widget is a floating
card: drag it by its name bar to place it anywhere on the page, and the position is
remembered as a fraction of the free space, so it survives rotation, resizes and updates.
Long-press style menu (tap the name bar) has resize, default size and remove. The page is a
separate surface rather than free placement over the app icons, so the home grid stays
usable.''')
r = r.replace('**v1.36**', '**v1.37**')
write(R, r)
print('README + version updated')
