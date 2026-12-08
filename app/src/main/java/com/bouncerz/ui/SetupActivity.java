package com.bouncerz.ui;

import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/**
 * First boot, built like a phone's own setup: a welcome that breathes, a live miniature of the
 * home screen that repaints with every choice, a permissions screen that only reports what
 * Android actually reports, and a summary before handing over.
 *
 * <p>Every option writes the same preferences the launcher itself reads, so what the preview
 * shows is what the home screen will be.</p>
 */
public class SetupActivity extends EpicActivity {

    public static final String EXTRA_STEP = "com.bouncerz.ui.extra.SETUP_STEP";
    public static final int STEP_WELCOME = 0;
    public static final int STEP_LANGUAGE = 1;
    public static final int STEP_THEME = 2;
    public static final int STEP_STYLE = 3;
    public static final int STEP_HOME = 4;
    public static final int STEP_GESTURES = 5;
    public static final int STEP_QUICK = 6;
    public static final int STEP_DONE = 7;
    private static final int STEP_COUNT = 8;
    private static final String STATE_STEP = "setupStep";

    /** Empty tag means "follow the phone's language". */
    private static final String[] LANGUAGE_TAGS = {"", "en", "es", "fr", "de"};
    private static final int[] LANGUAGE_LABELS = {
            R.string.setup_language_system, R.string.language_english, R.string.language_spanish,
            R.string.language_french, R.string.language_german
    };

    /** Curated starting points: accent, mode, icon shape. Every part is a real setting. */
    private static final int[][] PRESETS = {
            {Theme.ACCENTS[2], 0, 2},
            {Theme.ACCENTS[5], 0, 1},
            {Theme.ACCENTS[1], 0, 0},
            {Theme.ACCENTS[3], 0, 0},
            {Theme.ACCENTS[5], 1, 0},
            {Theme.ACCENTS[0], 1, 1}
    };
    private static final int[] PRESET_NAMES = {
            R.string.setup_theme_1, R.string.setup_theme_2, R.string.setup_theme_3,
            R.string.setup_theme_4, R.string.setup_theme_5, R.string.setup_theme_6
    };
    private static final int[] ACCENT_NAMES = {
            R.string.setup_accent_1, R.string.setup_accent_2, R.string.setup_accent_3,
            R.string.setup_accent_4, R.string.setup_accent_5, R.string.setup_accent_6
    };
    private static final int[] SHAPE_NAMES = {
            R.string.setup_shape_rounded, R.string.setup_shape_circle, R.string.setup_shape_squircle
    };
    private static final int[] DENSITY_NAMES = {
            R.string.setup_layout_compact, R.string.setup_layout_balanced,
            R.string.setup_layout_roomy
    };
    private static final int[] DENSITY_BODIES = {
            R.string.setup_layout_compact_body, R.string.setup_layout_balanced_body,
            R.string.setup_layout_roomy_body
    };

    private Prefs prefs;
    private Palette pal;
    private int step = STEP_WELCOME;
    private int direction = 1;
    private boolean animateStep = true;
    private FrameLayout container;
    private LinearLayout column;
    private ScrollView scroll;
    private LinearLayout page;
    private SetupPreviewView preview;
    private int savedScroll = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        pal = Palette.of(prefs.accentColor(), prefs.light());
        getWindow().setBackgroundDrawable(new ColorDrawable(pal.bgTop));
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);

        Intent intent = getIntent();
        boolean askedForStep = intent != null && intent.hasExtra(EXTRA_STEP);
        step = askedForStep ? intent.getIntExtra(EXTRA_STEP, STEP_WELCOME) : STEP_WELCOME;
        if (savedInstanceState != null) {
            step = savedInstanceState.getInt(STATE_STEP, step);
        } else if (!askedForStep) {
            // Granting a permission opens the phone's own Settings, and coming back can
            // rebuild the launcher's task from scratch. Resume where setup was left.
            step = prefs.setupStep();
        }
        step = Math.max(STEP_WELCOME, Math.min(STEP_DONE, step));
        prefs.setSetupStep(step);

        preview = new SetupPreviewView(this);
        render();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_STEP, step);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // A permission can only change in the phone's own settings, so re-read it on return
        // rather than trusting what the screen showed before.
        if (step == STEP_HOME) {
            refresh();
        }
    }

    @Override
    public void onBackPressed() {
        if (step > STEP_WELCOME) {
            goTo(prevStep());
            return;
        }
        if (prefs.setupDone()) {
            finish();
        } else {
            finishSetup();
        }
    }

    // ---------------------------------------------------------------- skeleton

    /** Keeps setup copy in a readable column on a tablet instead of across the whole panel. */
    private int setupSide(int baseDp) {
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        return Math.max(Ui.dp(this, baseDp),
                (metrics.widthPixels - Ui.dp(this, 720)) / 2);
    }

    private void render() {
        pal = Palette.of(prefs.accentColor(), prefs.light());
        getWindow().setBackgroundDrawable(new ColorDrawable(pal.bgTop));

        container = new FrameLayout(this);
        container.setBackground(Ui.gradient(pal.bgTop, pal.bgBottom, 0));
        addOrbs(container);

        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        if (showsChrome()) {
            column.addView(buildHeader(), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int side = setupSide(22);
        page.setPadding(side, Ui.dp(this, 6), side, Ui.dp(this, 24));
        scroll.addView(page, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        column.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        if (showsChrome()) {
            column.addView(buildFooter(), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        container.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(container);

        buildStep();
        scroll.scrollTo(0, savedScroll);

        if (animateStep) {
            animateStep = false;
            int travel = Ui.dp(this, 26) * direction;
            column.setAlpha(0f);
            column.setTranslationX(travel);
            column.animate().alpha(1f).translationX(0f).setDuration(340L)
                    .setInterpolator(new DecelerateInterpolator(1.6f)).start();
        }
    }

    /** Rebuilds the current step in place, keeping the reader where they were. */
    private void refresh() {
        savedScroll = scroll == null ? 0 : scroll.getScrollY();
        render();
    }

    private void goTo(int next) {
        direction = next >= step ? 1 : -1;
        step = Math.max(STEP_WELCOME, Math.min(STEP_DONE, next));
        prefs.setSetupStep(step);
        animateStep = true;
        savedScroll = 0;
        render();
    }

    /**
     * A relaunch without a step (the home screen claiming Epic while Settings was open) leaves
     * the reader on their step; only an explicit request jumps somewhere.
     */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.hasExtra(EXTRA_STEP)) {
            goTo(intent.getIntExtra(EXTRA_STEP, step));
        }
    }

    /** Welcome and the summary own their buttons; the wizard steps share one footer. */
    private boolean showsChrome() {
        return step != STEP_WELCOME && step != STEP_DONE;
    }

    /** The steps the progress bar counts, shortened when the tour is switched off. */
    private int[] navSteps() {
        if (prefs.tutorialOn()) {
            return new int[]{STEP_LANGUAGE, STEP_THEME, STEP_STYLE, STEP_HOME,
                    STEP_GESTURES, STEP_QUICK};
        }
        return new int[]{STEP_LANGUAGE, STEP_THEME, STEP_STYLE, STEP_HOME};
    }

    private int navIndex() {
        int[] steps = navSteps();
        for (int i = 0; i < steps.length; i++) {
            if (steps[i] == step) {
                return i;
            }
        }
        return 0;
    }

    private int nextStep() {
        int next = step + 1;
        if (next == STEP_GESTURES && !prefs.tutorialOn()) {
            next = STEP_DONE;
        }
        return Math.min(STEP_DONE, next);
    }

    private int prevStep() {
        int prev = step - 1;
        if (prev == STEP_QUICK && !prefs.tutorialOn()) {
            prev = STEP_HOME;
        }
        return Math.max(STEP_WELCOME, prev);
    }

    private void buildStep() {
        switch (step) {
            case STEP_LANGUAGE:
                buildLanguage();
                break;
            case STEP_THEME:
                buildTheme();
                break;
            case STEP_STYLE:
                buildStyle();
                break;
            case STEP_HOME:
                buildHome();
                break;
            case STEP_GESTURES:
                buildGestures();
                break;
            case STEP_QUICK:
                buildQuick();
                break;
            case STEP_DONE:
                buildDone();
                break;
            default:
                buildWelcome();
                break;
        }
    }

    private View buildHeader() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 20), Ui.dp(this, 2));

        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_chevron_up);
        back.setRotation(270f);
        back.setColorFilter(pal.textDim);
        back.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        back.setBackground(Ui.ripple(Color.TRANSPARENT, Ui.dp(this, 20), pal.ripple));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goTo(prevStep());
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 42), Ui.dp(this, 42)));

        final LinearLayout track = new LinearLayout(this);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setGravity(Gravity.CENTER_VERTICAL);
        int[] steps = navSteps();
        int active = navIndex();
        for (int i = 0; i < steps.length; i++) {
            View segment = new View(this);
            segment.setBackground(Ui.round(i <= active ? pal.accent : pal.stroke, Ui.dp(this, 3)));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, Ui.dp(this, 4), 1f);
            params.leftMargin = i == 0 ? Ui.dp(this, 6) : Ui.dp(this, 3);
            params.rightMargin = Ui.dp(this, 3);
            track.addView(segment, params);
            if (i <= active) {
                segment.setPivotX(0f);
                segment.setScaleX(0.15f);
                segment.animate().scaleX(1f).setStartDelay(40L * i).setDuration(320L)
                        .setInterpolator(new DecelerateInterpolator(1.8f)).start();
            }
        }
        bar.addView(track, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView counter = new TextView(this);
        counter.setText(getString(R.string.setup_step, active + 1, steps.length));
        counter.setTextSize(10.5f);
        counter.setLetterSpacing(0.1f);
        counter.setTextColor(pal.textFaint);
        counter.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams counterParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        counterParams.leftMargin = Ui.dp(this, 12);
        bar.addView(counter, counterParams);
        return bar;
    }

    private View buildFooter() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.HORIZONTAL);
        wrap.setGravity(Gravity.CENTER_VERTICAL);
        wrap.setPadding(Ui.dp(this, 22), Ui.dp(this, 8), Ui.dp(this, 22), Ui.dp(this, 20));

        TextView back = new TextView(this);
        back.setText(R.string.setup_back);
        back.setTextSize(14f);
        back.setTextColor(pal.textDim);
        back.setGravity(Gravity.CENTER);
        back.setPadding(Ui.dp(this, 18), Ui.dp(this, 15), Ui.dp(this, 18), Ui.dp(this, 15));
        back.setBackground(Ui.ripple(Color.TRANSPARENT, Ui.dp(this, 18), pal.ripple));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goTo(prevStep());
            }
        });
        wrap.addView(back, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView next = new TextView(this);
        next.setText(R.string.setup_next);
        next.setTextSize(15f);
        next.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        next.setTextColor(pal.onAccent);
        next.setGravity(Gravity.CENTER);
        next.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16));
        next.setBackground(Ui.ripple(pal.accent, Ui.dp(this, 20), Theme.alpha(pal.onAccent, 60)));
        next.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Fx.pop(v);
                goTo(nextStep());
            }
        });
        LinearLayout.LayoutParams nextParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nextParams.leftMargin = Ui.dp(this, 8);
        wrap.addView(next, nextParams);
        return wrap;
    }

    // ----------------------------------------------------------------- welcome

    private void buildWelcome() {
        int side = setupSide(26);
        page.setPadding(side, Ui.dp(this, 40), side, Ui.dp(this, 28));

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        page.addView(hero, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View logo = welcomeLogo();
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(
                Ui.dp(this, 124), Ui.dp(this, 124));
        logoParams.topMargin = Ui.dp(this, 18);
        hero.addView(logo, logoParams);

        TextView brand = new TextView(this);
        brand.setText(R.string.brand);
        brand.setTextSize(11.5f);
        brand.setLetterSpacing(0.42f);
        brand.setGravity(Gravity.CENTER);
        brand.setTextColor(pal.accent);
        brand.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams brandParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brandParams.topMargin = Ui.dp(this, 20);
        hero.addView(brand, brandParams);

        TextView title = heroText(getString(R.string.setup_welcome_title), 36f, pal.text, 12);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        title.setLineSpacing(Ui.dp(this, 2), 1f);
        hero.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView body = heroText(getString(R.string.setup_welcome_body), 14.5f, pal.textDim, 14);
        body.setLineSpacing(Ui.dp(this, 4), 1f);
        hero.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams chipsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipsParams.topMargin = Ui.dp(this, 22);
        hero.addView(chips, chipsParams);
        chips.addView(welcomeChip(R.string.setup_chip_preview));
        chips.addView(welcomeChip(R.string.setup_chip_themes));
        chips.addView(welcomeChip(R.string.setup_chip_tour));

        final TextView start = new TextView(this);
        start.setText(R.string.setup_start);
        start.setTextSize(16f);
        start.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        start.setTextColor(pal.onAccent);
        start.setGravity(Gravity.CENTER);
        start.setPadding(Ui.dp(this, 22), Ui.dp(this, 18), Ui.dp(this, 22), Ui.dp(this, 18));
        start.setBackground(Ui.ripple(pal.accent, Ui.dp(this, 24), Theme.alpha(pal.onAccent, 70)));
        start.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Fx.pop(v);
                goTo(STEP_LANGUAGE);
            }
        });
        LinearLayout.LayoutParams startParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        startParams.topMargin = Ui.dp(this, 34);
        page.addView(start, startParams);
        pulse(start, 1.02f, 1700L);

        TextView note = new TextView(this);
        note.setText(R.string.setup_welcome_note);
        note.setTextSize(11.5f);
        note.setTextColor(pal.textFaint);
        note.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteParams.topMargin = Ui.dp(this, 16);
        page.addView(note, noteParams);

        // A short staggered arrival: mark, wordmark, title, body, chips, button.
        for (int i = 0; i < hero.getChildCount(); i++) {
            Fx.rise(hero.getChildAt(i), 70L * i, 18);
        }
        Fx.rise(start, 430L, 22);
        Fx.rise(note, 520L, 14);
    }

    /** The brand mark: the Epic OS icon, inside a breathing ring. */
    private View welcomeLogo() {
        FrameLayout holder = new FrameLayout(this);

        View ring = new View(this);
        ring.setBackground(Ui.roundStroke(Color.TRANSPARENT, Ui.dp(this, 999),
                Ui.dp(this, 1.5f), Theme.alpha(pal.accent, 110)));
        holder.addView(ring, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ImageView core = new ImageView(this);
        core.setImageResource(R.mipmap.ic_launcher);
        core.setContentDescription(getString(R.string.app_name));
        FrameLayout.LayoutParams coreParams = new FrameLayout.LayoutParams(
                Ui.dp(this, 88), Ui.dp(this, 88), Gravity.CENTER);
        holder.addView(core, coreParams);

        core.setScaleX(0.6f);
        core.setScaleY(0.6f);
        core.setAlpha(0f);
        core.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(680L)
                .setInterpolator(new OvershootInterpolator(1.6f)).start();
        breathe(ring, 3000L);
        return holder;
    }

    private View welcomeChip(int textRes) {
        TextView chip = new TextView(this);
        chip.setText(textRes);
        chip.setTextSize(11f);
        chip.setTextColor(pal.textDim);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        chip.setBackground(Ui.roundStroke(pal.card, Ui.dp(this, 14), Ui.dp(this, 1), pal.stroke));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = Ui.dp(this, 4);
        params.rightMargin = Ui.dp(this, 4);
        chip.setLayoutParams(params);
        return chip;
    }

    private TextView heroText(String text, float size, int color, int topDp) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, topDp);
        view.setLayoutParams(params);
        return view;
    }

    // ---------------------------------------------------------------- language

    private void buildLanguage() {
        addEyebrow(R.string.setup_progress_look);
        addTitle(getString(R.string.setup_language_title));
        addBody(getString(R.string.setup_language_body));

        final String current = prefs.language();
        for (int i = 0; i < LANGUAGE_TAGS.length; i++) {
            final String tag = LANGUAGE_TAGS[i];
            boolean selected = TextUtils.equals(current, tag);
            page.addView(choiceRow(getString(LANGUAGE_LABELS[i]), selected, -1, null,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            prefs.setLanguage(tag);
                            recreate();
                        }
                    }));
        }
    }

    // ------------------------------------------------------------------- theme

    private void buildTheme() {
        addEyebrow(R.string.setup_progress_theme);
        addTitle(getString(R.string.setup_theme_title));
        addBody(getString(R.string.setup_theme_body));

        addPreview();

        addSectionLabel(getString(R.string.setup_mode_label));
        LinearLayout modes = new LinearLayout(this);
        modes.setOrientation(LinearLayout.HORIZONTAL);
        modes.addView(segmented(getString(R.string.setup_mode_dark), !prefs.light(),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        prefs.setLight(false);
                        refresh();
                    }
                }), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams lightParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lightParams.leftMargin = Ui.dp(this, 8);
        modes.addView(segmented(getString(R.string.setup_mode_light), prefs.light(),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        prefs.setLight(true);
                        refresh();
                    }
                }), lightParams);
        LinearLayout.LayoutParams modeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        modeParams.topMargin = Ui.dp(this, 6);
        page.addView(modes, modeParams);

        addSectionLabel(getString(R.string.setup_theme_presets));
        HorizontalScrollView strip = new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setClipToPadding(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        int current = presetIndex();
        for (int i = 0; i < PRESETS.length; i++) {
            row.addView(presetCard(i, i == current));
        }
        strip.addView(row);
        LinearLayout.LayoutParams stripParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stripParams.topMargin = Ui.dp(this, 4);
        page.addView(strip, stripParams);

        addSectionLabel(getString(R.string.setup_accent_label));
        LinearLayout swatches = new LinearLayout(this);
        swatches.setOrientation(LinearLayout.HORIZONTAL);
        swatches.setGravity(Gravity.CENTER_VERTICAL);
        int accentNow = prefs.accentColor() & 0xFFFFFF;
        for (final int accent : Theme.ACCENTS) {
            boolean selected = (accent & 0xFFFFFF) == accentNow;
            View dot = new View(this);
            dot.setBackground(Ui.roundStroke(accent, Ui.dp(this, 999),
                    selected ? Ui.dp(this, 3) : 0, pal.text));
            dot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    prefs.setAccentColor(accent);
                    refresh();
                }
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                    Ui.dp(this, 44), 1f);
            params.rightMargin = Ui.dp(this, 8);
            swatches.addView(dot, params);
        }
        LinearLayout.LayoutParams swatchParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swatchParams.topMargin = Ui.dp(this, 8);
        page.addView(swatches, swatchParams);
    }

    private View presetCard(final int index, boolean selected) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        card.setBackground(Ui.roundStroke(selected ? pal.cardStrong : pal.card,
                Ui.dp(this, 18), selected ? Ui.dp(this, 2) : 0, pal.accent));

        View swatch = new View(this);
        int accent = PRESETS[index][0];
        swatch.setBackground(Ui.gradient(Theme.blend(accent, Color.WHITE, 0.16f),
                Theme.blend(accent, Color.BLACK, 0.3f), Ui.dp(this, 14)));
        card.addView(swatch, new LinearLayout.LayoutParams(
                Ui.dp(this, 52), Ui.dp(this, 52)));

        TextView name = new TextView(this);
        name.setText(PRESET_NAMES[index]);
        name.setTextSize(11.5f);
        name.setGravity(Gravity.CENTER);
        name.setMaxLines(1);
        name.setTextColor(selected ? pal.accent : pal.textDim);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nameParams.topMargin = Ui.dp(this, 8);
        card.addView(name, nameParams);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int[] preset = PRESETS[index];
                prefs.setAccentColor(preset[0]);
                prefs.setLight(preset[1] == 1);
                prefs.setTileShape(preset[2]);
                refresh();
            }
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                Ui.dp(this, 78), ViewGroup.LayoutParams.WRAP_CONTENT);
        params.rightMargin = Ui.dp(this, 8);
        card.setLayoutParams(params);
        return card;
    }

    private int presetIndex() {
        int accentNow = prefs.accentColor() & 0xFFFFFF;
        boolean light = prefs.light();
        int shape = prefs.tileShape();
        for (int i = 0; i < PRESETS.length; i++) {
            if ((PRESETS[i][0] & 0xFFFFFF) == accentNow && (PRESETS[i][1] == 1) == light
                    && PRESETS[i][2] == shape) {
                return i;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------- style

    private void buildStyle() {
        addEyebrow(R.string.setup_progress_icons);
        addTitle(getString(R.string.setup_style_title));
        addBody(getString(R.string.setup_style_body));

        addPreview();

        addSectionLabel(getString(R.string.setup_icons_label));
        LinearLayout shapes = new LinearLayout(this);
        shapes.setOrientation(LinearLayout.HORIZONTAL);
        int shapeNow = prefs.tileShape();
        for (int i = 0; i < 3; i++) {
            final int shape = i;
            boolean selected = shapeNow == shape;
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12));
            tile.setBackground(Ui.roundStroke(selected ? pal.cardStrong : pal.card,
                    Ui.dp(this, 18), selected ? Ui.dp(this, 2) : 0, pal.accent));

            View sample = new View(this);
            sample.setBackground(Ui.round(pal.accent,
                    Ui.tileRadius(this, shape, 40)));
            tile.addView(sample, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));

            TextView name = new TextView(this);
            name.setText(SHAPE_NAMES[shape]);
            name.setTextSize(11.5f);
            name.setTextColor(selected ? pal.accent : pal.textDim);
            name.setGravity(Gravity.CENTER);
            name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nameParams.topMargin = Ui.dp(this, 8);
            tile.addView(name, nameParams);

            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    prefs.setTileShape(shape);
                    refresh();
                }
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            params.rightMargin = i < 2 ? Ui.dp(this, 8) : 0;
            shapes.addView(tile, params);
        }
        LinearLayout.LayoutParams shapeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        shapeParams.topMargin = Ui.dp(this, 8);
        page.addView(shapes, shapeParams);

        addSectionLabel(getString(R.string.setup_layout_label));
        for (int i = 0; i < DENSITY_BODIES.length; i++) {
            final int density = i;
            page.addView(choiceRow(getString(DENSITY_NAMES[i]), prefs.homeDensity() == density,
                    density, getString(DENSITY_BODIES[i]), new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            prefs.setHomeDensity(density);
                            refresh();
                        }
                    }));
        }

        addSectionLabel(getString(R.string.setup_clock_label));
        addSwitchRow(getString(R.string.setting_24h), prefs.clock24(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        prefs.setClock24(isChecked);
                        if (preview != null) {
                            preview.apply(pal, prefs.tileShape(), prefs.homeDensity(),
                                    prefs.clock24(), prefs.showBattery());
                        }
                    }
                });
        addSwitchRow(getString(R.string.setting_battery), prefs.showBattery(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        prefs.setShowBattery(isChecked);
                        if (preview != null) {
                            preview.apply(pal, prefs.tileShape(), prefs.homeDensity(),
                                    prefs.clock24(), prefs.showBattery());
                        }
                    }
                });
    }

    // ------------------------------------------------------- permissions & home

    private void buildHome() {
        addEyebrow(R.string.setup_progress_system);
        addTitle(getString(R.string.setup_perm_title));
        addBody(getString(R.string.setup_perm_body));

        boolean home = isDefaultHome();
        page.addView(statusCard(getString(R.string.setup_perm_home_label),
                getString(R.string.setup_perm_home_body), home,
                home ? getString(R.string.setup_perm_home_on) : getString(R.string.setup_perm_home_off),
                home ? null : getString(R.string.setup_home_action),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openHomeSettings();
                    }
                }));

        boolean installs = canInstall();
        page.addView(statusCard(getString(R.string.setup_perm_install_label),
                getString(R.string.setup_perm_install_body), installs,
                installs ? getString(R.string.setup_perm_install_on)
                        : getString(R.string.setup_perm_install_off),
                installs ? null : getString(R.string.setup_perm_install_action),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openInstallSettings();
                    }
                }));

        TextView foot = new TextView(this);
        foot.setText(R.string.setup_perm_footnote);
        foot.setTextSize(12f);
        foot.setTextColor(pal.textFaint);
        foot.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams footParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footParams.topMargin = Ui.dp(this, 18);
        page.addView(foot, footParams);
    }

    private View statusCard(String label, String body, boolean on, String status, String action,
                            View.OnClickListener click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 15), Ui.dp(this, 16), Ui.dp(this, 13));
        card.setBackground(Ui.round(pal.card, Ui.dp(this, 18)));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(label);
        title.setTextSize(15f);
        title.setTextColor(pal.text);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        head.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView chip = new TextView(this);
        chip.setText(status);
        chip.setTextSize(10.5f);
        chip.setLetterSpacing(0.06f);
        chip.setTextColor(on ? pal.accent : pal.textDim);
        chip.setPadding(Ui.dp(this, 10), Ui.dp(this, 5), Ui.dp(this, 10), Ui.dp(this, 5));
        chip.setBackground(Ui.round(on ? Theme.alpha(pal.accent, 40) : pal.cardStrong,
                Ui.dp(this, 12)));
        head.addView(chip);
        card.addView(head);

        TextView sub = new TextView(this);
        sub.setText(body);
        sub.setTextSize(12.5f);
        sub.setTextColor(pal.textDim);
        sub.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subParams.topMargin = Ui.dp(this, 7);
        card.addView(sub, subParams);

        if (action != null) {
            TextView button = new TextView(this);
            button.setText(action);
            button.setTextSize(13f);
            button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            button.setTextColor(pal.onAccent);
            button.setGravity(Gravity.CENTER);
            button.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
            button.setBackground(Ui.ripple(pal.accent, Ui.dp(this, 14),
                    Theme.alpha(pal.onAccent, 60)));
            button.setOnClickListener(click);
            LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            buttonParams.topMargin = Ui.dp(this, 12);
            card.addView(button, buttonParams);
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 12);
        card.setLayoutParams(params);
        return card;
    }

    // -------------------------------------------------------------------- tour

    private void buildGestures() {
        addEyebrow(R.string.setup_progress_tour);
        addTitle(getString(R.string.setup_gestures_title));
        addBody(getString(R.string.setup_gestures_body));

        addTip(R.drawable.ic_chevron_up, 0, getString(R.string.setup_gestures_apps_title),
                getString(R.string.setup_gestures_apps_body));
        addTip(R.drawable.ic_chevron_up, 270, getString(R.string.setup_gestures_pages_title),
                getString(R.string.setup_gestures_pages_body));
        addTip(R.drawable.ic_lock, 0, getString(R.string.setup_gestures_organise_title),
                getString(R.string.setup_gestures_organise_body));
    }

    private void buildQuick() {
        addEyebrow(R.string.setup_progress_quick);
        addTitle(getString(R.string.setup_quick_title));
        addBody(getString(R.string.setup_quick_body));

        addTip(R.drawable.ic_quick, 0, getString(R.string.setup_quick_top_title),
                getString(R.string.setup_quick_top_body));
        addTip(R.drawable.ic_chevron_up, 180, getString(R.string.setup_quick_swipe_title),
                getString(R.string.setup_quick_swipe_body));
        addTip(R.drawable.ic_sliders, 0, getString(R.string.setup_quick_inside_title),
                getString(R.string.setup_quick_inside_body));
    }

    // -------------------------------------------------------------------- done

    private void buildDone() {
        page.setPadding(Ui.dp(this, 24), Ui.dp(this, 34), Ui.dp(this, 24), Ui.dp(this, 26));

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        page.addView(hero, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        hero.addView(doneMark(), new LinearLayout.LayoutParams(
                Ui.dp(this, 128), Ui.dp(this, 128)));

        TextView title = heroText(getString(R.string.setup_done_title), 32f, pal.text, 14);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        hero.addView(title);

        TextView body = heroText(getString(R.string.setup_done_body), 13.5f, pal.textDim, 10);
        body.setLineSpacing(Ui.dp(this, 3), 1f);
        hero.addView(body);

        LinearLayout summary = new LinearLayout(this);
        summary.setOrientation(LinearLayout.VERTICAL);
        summary.setPadding(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 6));
        summary.setBackground(Ui.round(pal.card, Ui.dp(this, 20)));
        summary.addView(summaryRow(getString(R.string.setup_summary_mode),
                getString(prefs.light() ? R.string.setup_mode_light : R.string.setup_mode_dark), 0));
        summary.addView(summaryRow(getString(R.string.setup_summary_accent), accentName(),
                prefs.accentColor()));
        summary.addView(summaryRow(getString(R.string.setup_summary_icons),
                getString(SHAPE_NAMES[Math.max(0, Math.min(2, prefs.tileShape()))]), 0));
        summary.addView(summaryRow(getString(R.string.setup_summary_layout),
                getString(DENSITY_NAMES[Math.max(0, Math.min(2, prefs.homeDensity()))]), 0));
        LinearLayout.LayoutParams summaryParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        summaryParams.topMargin = Ui.dp(this, 20);
        page.addView(summary, summaryParams);
        Fx.rise(summary, 220L, 16);

        TextView enter = new TextView(this);
        enter.setText(R.string.setup_finish);
        enter.setTextSize(16f);
        enter.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        enter.setTextColor(pal.onAccent);
        enter.setGravity(Gravity.CENTER);
        enter.setPadding(Ui.dp(this, 22), Ui.dp(this, 18), Ui.dp(this, 22), Ui.dp(this, 18));
        enter.setBackground(Ui.ripple(pal.accent, Ui.dp(this, 24), Theme.alpha(pal.onAccent, 70)));
        enter.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Fx.pop(v);
                finishSetup();
            }
        });
        LinearLayout.LayoutParams enterParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        enterParams.topMargin = Ui.dp(this, 22);
        page.addView(enter, enterParams);
        Fx.rise(enter, 300L, 22);

        TextView again = new TextView(this);
        again.setText(R.string.setup_done_again);
        again.setTextSize(13.5f);
        again.setTextColor(pal.textDim);
        again.setGravity(Gravity.CENTER);
        again.setPadding(Ui.dp(this, 20), Ui.dp(this, 13), Ui.dp(this, 20), Ui.dp(this, 13));
        again.setBackground(Ui.ripple(Color.TRANSPARENT, Ui.dp(this, 18), pal.ripple));
        again.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goTo(STEP_THEME);
            }
        });
        LinearLayout.LayoutParams againParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        againParams.topMargin = Ui.dp(this, 6);
        page.addView(again, againParams);

        for (int i = 0; i < hero.getChildCount(); i++) {
            Fx.rise(hero.getChildAt(i), 70L * i, 16);
        }
    }

    /** A tick that lands, with two rings leaving it. */
    private View doneMark() {
        FrameLayout holder = new FrameLayout(this);

        View ringA = new View(this);
        ringA.setBackground(Ui.roundStroke(Color.TRANSPARENT, Ui.dp(this, 999),
                Ui.dp(this, 1.5f), Theme.alpha(pal.accent, 150)));
        FrameLayout.LayoutParams ringParams = new FrameLayout.LayoutParams(
                Ui.dp(this, 76), Ui.dp(this, 76), Gravity.CENTER);
        holder.addView(ringA, ringParams);

        View ringB = new View(this);
        ringB.setBackground(Ui.roundStroke(Color.TRANSPARENT, Ui.dp(this, 999),
                Ui.dp(this, 1), Theme.alpha(pal.accent, 90)));
        holder.addView(ringB, new FrameLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 76),
                Gravity.CENTER));

        View core = new View(this);
        core.setBackground(Ui.gradient(Theme.blend(pal.accent, Color.WHITE, 0.16f),
                Theme.blend(pal.accent, Color.BLACK, 0.24f), Ui.dp(this, 999)));
        FrameLayout.LayoutParams coreParams = new FrameLayout.LayoutParams(
                Ui.dp(this, 76), Ui.dp(this, 76), Gravity.CENTER);
        holder.addView(core, coreParams);

        TextView tick = new TextView(this);
        tick.setText("\u2713");
        tick.setTextSize(34f);
        tick.setGravity(Gravity.CENTER);
        tick.setTextColor(pal.onAccent);
        holder.addView(tick, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        core.setScaleX(0f);
        core.setScaleY(0f);
        tick.setScaleX(0f);
        tick.setScaleY(0f);
        core.animate().scaleX(1f).scaleY(1f).setDuration(520L)
                .setInterpolator(new OvershootInterpolator(1.9f)).start();
        tick.animate().scaleX(1f).scaleY(1f).setStartDelay(120L).setDuration(420L)
                .setInterpolator(new OvershootInterpolator(2.4f)).start();
        orbit(ringA, 200L);
        orbit(ringB, 900L);
        return holder;
    }

    private View summaryRow(String label, String value, int dot) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));

        TextView left = new TextView(this);
        left.setText(label);
        left.setTextSize(13f);
        left.setTextColor(pal.textDim);
        row.addView(left, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (dot != 0) {
            View swatch = new View(this);
            swatch.setBackground(Ui.round(dot, Ui.dp(this, 999)));
            LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(
                    Ui.dp(this, 12), Ui.dp(this, 12));
            dotParams.rightMargin = Ui.dp(this, 7);
            row.addView(swatch, dotParams);
        }

        TextView right = new TextView(this);
        right.setText(value);
        right.setTextSize(13f);
        right.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        right.setTextColor(pal.text);
        row.addView(right);
        return row;
    }

    // ------------------------------------------------------------------- pieces

    private void addPreview() {
        FrameLayout box = new FrameLayout(this);
        box.setPadding(Ui.dp(this, 7), Ui.dp(this, 7), Ui.dp(this, 7), Ui.dp(this, 7));
        box.setBackground(Ui.round(pal.card, Ui.dp(this, 28)));
        if (preview.getParent() != null) {
            ((ViewGroup) preview.getParent()).removeView(preview);
        }
        preview.apply(pal, prefs.tileShape(), prefs.homeDensity(), prefs.clock24(),
                prefs.showBattery());
        box.addView(preview, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams boxParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        boxParams.topMargin = Ui.dp(this, 18);
        page.addView(box, boxParams);

        TextView hint = new TextView(this);
        hint.setText(R.string.setup_preview_hint);
        hint.setTextSize(11f);
        hint.setTextColor(pal.textFaint);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = Ui.dp(this, 8);
        page.addView(hint, hintParams);
    }

    /** A full-width option row: dot, label, optional explanation, accent ring when chosen. */
    private View choiceRow(String label, boolean selected, int density, String detail,
                           View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        row.setBackground(Ui.ripple(selected ? pal.cardStrong : pal.card, Ui.dp(this, 18),
                pal.ripple));
        if (selected) {
            row.setBackground(Ui.roundStroke(pal.cardStrong, Ui.dp(this, 18),
                    Ui.dp(this, 2), Theme.alpha(pal.accent, 190)));
        }

        if (density >= 0) {
            row.addView(densityGlyph(density, selected), new LinearLayout.LayoutParams(
                    Ui.dp(this, 34), Ui.dp(this, 34)));
        }

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText(label);
        name.setTextSize(14.5f);
        name.setTextColor(selected ? pal.accent : pal.text);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        texts.addView(name);
        if (detail != null) {
            TextView sub = new TextView(this);
            sub.setText(detail);
            sub.setTextSize(12f);
            sub.setTextColor(pal.textDim);
            sub.setLineSpacing(Ui.dp(this, 2), 1f);
            texts.addView(sub);
        }
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (density >= 0) {
            textParams.leftMargin = Ui.dp(this, 10);
        }
        row.addView(texts, textParams);

        TextView tick = new TextView(this);
        tick.setText(selected ? "\u2713" : "");
        tick.setTextSize(14f);
        tick.setTextColor(pal.accent);
        row.addView(tick);

        row.setOnClickListener(click);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 8);
        row.setLayoutParams(params);
        return row;
    }

    /** Three tiny bars that show how tightly the chosen layout packs its rows. */
    private View densityGlyph(int density, boolean selected) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER);
        int gap = density == 0 ? 4 : density == 1 ? 3 : 2;
        int barHeight = density == 2 ? 4 : 3;
        for (int i = 0; i < 3; i++) {
            View bar = new View(this);
            bar.setBackground(Ui.round(selected ? pal.accent : pal.textFaint, Ui.dp(this, 2)));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    Ui.dp(this, 22), Ui.dp(this, barHeight));
            params.topMargin = i == 0 ? 0 : Ui.dp(this, gap);
            column.addView(bar, params);
        }
        return column;
    }

    private View segmented(String text, boolean selected, View.OnClickListener click) {
        TextView chip = new TextView(this);
        chip.setText(text);
        chip.setTextSize(13.5f);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        chip.setTextColor(selected ? pal.onAccent : pal.textDim);
        chip.setBackground(Ui.ripple(selected ? pal.accent : pal.card, Ui.dp(this, 16),
                pal.ripple));
        chip.setOnClickListener(click);
        return chip;
    }

    private void addEyebrow(int textRes) {
        TextView eyebrow = new TextView(this);
        eyebrow.setText(textRes);
        eyebrow.setTextSize(10f);
        eyebrow.setLetterSpacing(0.18f);
        eyebrow.setTextColor(pal.accent);
        eyebrow.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 8);
        page.addView(eyebrow, params);
    }

    private void addTitle(String text) {
        TextView title = new TextView(this);
        title.setText(text);
        title.setTextSize(27f);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        title.setTextColor(pal.text);
        title.setLineSpacing(Ui.dp(this, 2), 1f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 8);
        page.addView(title, params);
    }

    private void addBody(String text) {
        TextView body = new TextView(this);
        body.setText(text);
        body.setTextSize(13.5f);
        body.setTextColor(pal.textDim);
        body.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 8);
        page.addView(body, params);
    }

    private void addSectionLabel(String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(10.5f);
        label.setLetterSpacing(0.14f);
        label.setTextColor(pal.textFaint);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 22);
        page.addView(label, params);
    }

    /** One idea with its glyph, so the tour reads at a glance instead of as a wall of text. */
    private void addTip(int icon, int rotation, String title, String body) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 13), Ui.dp(this, 14), Ui.dp(this, 13));
        card.setBackground(Ui.round(pal.card, Ui.dp(this, 18)));

        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(Ui.round(Theme.alpha(pal.accent, 40), Ui.dp(this, 999)));
        ImageView glyph = new ImageView(this);
        glyph.setImageResource(icon);
        glyph.setColorFilter(pal.accent);
        glyph.setRotation(rotation);
        int inset = Ui.dp(this, 9);
        glyph.setPadding(inset, inset, inset, inset);
        badge.addView(glyph, new FrameLayout.LayoutParams(
                Ui.dp(this, 34), Ui.dp(this, 34), Gravity.CENTER));
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                Ui.dp(this, 34), Ui.dp(this, 34));
        badgeParams.topMargin = Ui.dp(this, 1);
        badgeParams.rightMargin = Ui.dp(this, 12);
        card.addView(badge, badgeParams);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView head = new TextView(this);
        head.setText(title);
        head.setTextSize(14.5f);
        head.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        head.setTextColor(pal.text);
        texts.addView(head);
        TextView sub = new TextView(this);
        sub.setText(body);
        sub.setTextSize(12.5f);
        sub.setTextColor(pal.textDim);
        sub.setLineSpacing(Ui.dp(this, 2), 1f);
        texts.addView(sub);
        card.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 10);
        page.addView(card, params);
    }

    private void addSwitchRow(String text, boolean checked,
                              CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
        row.setBackground(Ui.round(pal.card, Ui.dp(this, 18)));

        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(14.5f);
        label.setTextColor(pal.text);
        row.addView(label, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch toggle = new Switch(this);
        toggle.setChecked(checked);
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{-android.R.attr.state_checked}
        };
        toggle.setThumbTintList(new ColorStateList(states, new int[]{pal.accent, pal.textFaint}));
        toggle.setTrackTintList(new ColorStateList(states,
                new int[]{Theme.alpha(pal.accent, 120), Theme.alpha(pal.textFaint, 60)}));
        toggle.setOnCheckedChangeListener(listener);
        row.addView(toggle);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 8);
        page.addView(row, params);
    }

    /** Two soft colour orbs that drift behind everything, like the launcher's own backdrop. */
    private void addOrbs(FrameLayout root) {
        View top = orb(300, 70, Gravity.TOP | Gravity.END, -110, -90);
        root.addView(top);
        View bottom = orb(260, 46, Gravity.BOTTOM | Gravity.START, -90, -70);
        root.addView(bottom);
        drift(top, 14, 3400L);
        drift(bottom, -12, 4200L);
    }

    private View orb(int sizeDp, int alpha, int gravity, int x, int y) {
        View view = new View(this);
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        drawable.setGradientRadius(Ui.dp(this, sizeDp) / 2f);
        drawable.setColors(new int[]{Theme.alpha(pal.accent, alpha), Theme.alpha(pal.accent, 0)});
        view.setBackground(drawable);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                Ui.dp(this, sizeDp), Ui.dp(this, sizeDp), gravity);
        params.leftMargin = Ui.dp(this, Math.max(0, x));
        params.rightMargin = Ui.dp(this, Math.max(0, -x));
        params.topMargin = Ui.dp(this, Math.max(0, y));
        params.bottomMargin = Ui.dp(this, Math.max(0, -y));
        view.setLayoutParams(params);
        return view;
    }

    private void drift(final View view, final float distanceDp, final long duration) {
        view.animate().translationY(Ui.dp(this, distanceDp)).setDuration(duration)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (view.getParent() != null) {
                            drift(view, -distanceDp, duration);
                        }
                    }
                }).start();
    }

    private void breathe(final View ring, long duration) {
        ring.setAlpha(0.5f);
        ring.animate().alpha(1f).setDuration(duration / 2)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (ring.getParent() != null) {
                            breatheOut(ring, 1500L);
                        }
                    }
                }).start();
    }

    private void breatheOut(final View ring, long duration) {
        ring.animate().alpha(0.45f).setDuration(duration)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (ring.getParent() != null) {
                            breathe(ring, duration);
                        }
                    }
                }).start();
    }

    private void pulse(final View view, final float scale, long duration) {
        view.animate().scaleX(scale).scaleY(scale).setDuration(duration)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (view.getParent() == null) {
                            return;
                        }
                        view.animate().scaleX(1f).scaleY(1f).setDuration(duration)
                                .setInterpolator(new AccelerateDecelerateInterpolator())
                                .withEndAction(new Runnable() {
                                    @Override
                                    public void run() {
                                        if (view.getParent() != null) {
                                            pulse(view, scale, 1700L);
                                        }
                                    }
                                }).start();
                    }
                }).start();
    }

    private void orbit(final View ring, long delay) {
        ring.setScaleX(0.62f);
        ring.setScaleY(0.62f);
        ring.setAlpha(0.5f);
        ring.animate().scaleX(2.4f).scaleY(2.4f).alpha(0f).setDuration(2400L)
                .setStartDelay(delay).setInterpolator(new DecelerateInterpolator(1.4f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (ring.getParent() != null) {
                            orbit(ring, 0L);
                        }
                    }
                }).start();
    }

    // ------------------------------------------------------------------- labels

    private String accentName() {
        int accent = prefs.accentColor() & 0xFFFFFF;
        for (int i = 0; i < Theme.ACCENTS.length; i++) {
            if ((Theme.ACCENTS[i] & 0xFFFFFF) == accent) {
                return getString(ACCENT_NAMES[i]);
            }
        }
        return getString(R.string.setup_summary_custom);
    }

    // -------------------------------------------------------------- persistence

    private void finishSetup() {
        prefs.setSetupDone(true);
        // Next time setup is run on purpose, it starts at the welcome screen again.
        prefs.setSetupStep(STEP_WELCOME);
        container.animate().alpha(0f).setDuration(180L).start();
        try {
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
        } catch (Throwable ignored) {
            // the launcher is most likely already underneath this screen
        }
        finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private boolean isDefaultHome() {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ResolveInfo info = getPackageManager()
                    .resolveActivity(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            return info != null && info.activityInfo != null
                    && getPackageName().equals(info.activityInfo.packageName);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Whether Android will let this app hand an update to the installer. */
    private boolean canInstall() {
        try {
            if (Build.VERSION.SDK_INT < 26) {
                return true;
            }
            return getPackageManager().canRequestPackageInstalls();
        } catch (Throwable t) {
            return false;
        }
    }

    private void openHomeSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable first) {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Throwable second) {
                // Nothing to open: the status line keeps saying "not yet", never "granted".
            }
        }
    }

    private void openInstallSettings() {
        try {
            Intent intent;
            if (Build.VERSION.SDK_INT >= 26) {
                intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName()));
            } else {
                intent = new Intent(Settings.ACTION_SECURITY_SETTINGS);
            }
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable ignored) {
            openHomeSettings();
        }
    }
}
