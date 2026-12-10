package com.bouncerz.ui;

import android.app.Dialog;
import android.app.KeyguardManager;
import android.app.WallpaperManager;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.text.method.PasswordTransformationMethod;
import android.util.DisplayMetrics;
import android.view.GestureDetector;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import android.app.DownloadManager;
import android.database.Cursor;
import android.os.Environment;
import android.provider.Settings;

/** Epic OS: a home screen with clock, favourites, dock and an app drawer. */
public class MainActivity extends EpicActivity {

    private static final int WHERE_HOME = 0;
    private static final int WHERE_DOCK = 1;
    private static final int WHERE_DRAWER = 2;
    private static final int WHERE_FOLDER = 3;

    private Prefs prefs;
    private AppRepo repo;
    private Palette pal;
    private AppGridAdapter adapter;
    private GestureDetector gestures;

    private View root;
    private ImageView wallpaperView;
    private View wallpaperScrim;
    private View wallpaperTintView;
    private View drawerScrim;
    private View drawerPanel;
    private LinearLayout homeContainer;
    private LinearLayout topBar;
    private LinearLayout clockBlock;
    /** The short accent rule that heads the clock block. */
    private View heroRule;
    private LinearLayout favoritesGrid;
    private LinearLayout favRowTop;
    private LinearLayout favRow0;
    private LinearLayout favRow1;
    private LinearLayout favRow2;
    private LinearLayout dockRow;
    private LinearLayout dockShelf;
    private View dockHandle;
    private LinearLayout commandRow;
    private LinearLayout searchPill;
    private LinearLayout allAppsButton;
    private LinearLayout defaultBanner;
    private View brandDot;
    private View greetDot;
    private ImageView searchIcon;
    private TextView brand;
    private TextView clockView;
    private TextView clockSuffix;
    private TextView dateView;
    private TextView greetView;
    private TextView batteryChip;
    /** The update status strip under the top row; hidden unless an update is in flight. */
    private LinearLayout updateStatusBar;
    private TextView updateStatusText;
    private TextView updateStatusAction;
    private int updatePct = -1;
    private TextView searchHint;
    private TextView allAppsLabel;
    private TextView bannerText;
    private TextView bannerAction;
    private TextView drawerCount;
    private TextView drawerEmpty;
    private LinearLayout drawerFilters;
    private TextView filterApps;
    private TextView filterLocked;
    private TextView filterHidden;
    private ImageButton settingsButton;
    private ImageButton quickButton;
    private ImageButton drawerClose;
    private ImageButton bannerClose;
    private GridView appsGrid;
    private EditText drawerSearch;

    private static final int REQUEST_PICK_WALLPAPER = 2101;
    private static final int REQUEST_PICK_ICON = 2102;
    private static final int REQUEST_CROP_WALLPAPER = 2103;
    private static final int REQUEST_CROP_ICON = 2104;
    private static final int REQUEST_UNLOCK_RECOVERY = 2105;
    private static final int DRAG_NONE = 0;
    private static final int DRAG_HOME = 1;
    private static final int DRAG_DOCK = 2;

    private static final int FILTER_APPS = 0;
    private static final int FILTER_LOCKED = 1;
    private static final int FILTER_HIDDEN = 2;

    private boolean drawerOpen;
    /** Hidden apps are only shown for the drawer session that asked for the PIN. */
    private boolean hiddenRevealed;
    /** Which of the three drawer lists is on screen: apps, locked or hidden. */
    private int drawerFilter = FILTER_APPS;
    private boolean bannerDismissed;
    private int batteryPct = -1;
    private boolean batteryCharging;
    /** Cache key for the wallpaper Epic ships with; no URI belongs to it. */
    private static final String BUNDLED_WALLPAPER = "bundled:default";

    private Bitmap wallpaperBitmap;
    private String wallpaperBitmapUri;
    private Bitmap wallpaperPreview;
    private String wallpaperPreviewKey;
    private Dialog settingsDialog;
    /** The pull-down quick controls panel; null when it is closed. */
    private Dialog quickDialog;
    /** Guards the torch switch while it is being put back after a failed toggle. */
    private boolean torchSyncing;
    /** Camera id with a torch, looked up once the first time it is needed. */
    private String flashlightCamera;
    /** What the last theme pass drew, so an unchanged home can skip the next one. */
    private String appliedThemeKey;
    /** False until home has animated in once in this process. */
    private boolean homeShown;
    private View accentDot;
    private String pendingIconPackage;
    private AppEntry dragEntry;
    private AppRepo.Folder dragFolder;
    private int dragFromZone = DRAG_NONE;
    private int dragFromIndex = -1;
    private boolean dragMoved;
    private boolean dragEnded;
    /** True once the drop has been handed to the layout, so it never runs twice. */
    private boolean dragDropped;
    private View dragSourceView;
    /** True once the system has delivered any event for the drag in progress. */
    private boolean dragEventsSeen;
    /** Where the finger first sat during a drag, in screen pixels; NaN until known. */
    private float dragOriginX = Float.NaN;
    private float dragOriginY = Float.NaN;
    private int dragFromPage = 0;
    private int currentPage = -1;
    private LinearLayout pageDots;
    private static final String CHROME_PACKAGE = "com.android.chrome";
    /** How often the launcher re-reads the update feed on its own. */
    private static final long UPDATE_CHECK_INTERVAL = 30L * 60L * 1000L;
    /** After a failed check, try again this soon instead of waiting a whole interval. */
    private static final long UPDATE_RETRY_INTERVAL = 10L * 60L * 1000L;
    private boolean updateChecking;
    /** True while this activity is on screen; package broadcasts wait for it otherwise. */
    private boolean resumed;
    private boolean hexSyncing;
    /** One folder card is open at most; this rebuilds its grid without closing it. */
    private Runnable folderRefresh;
    private AppRepo.Folder folderDragFolder;
    private AppEntry folderDragEntry;
    private int folderDragFrom = -1;
    private int folderDragTarget = -1;
    private boolean folderDragMoved;
    private boolean folderDragEnded;
    private View folderDragSource;

    /** A tile held against an edge of the home grid turns the page after a short pause. */
    private static final long DRAG_TURN_MS = 260L;

    /** 0 small phone, 1 phone, 2 large, 3 extra large. Drives tile and dialog sizing. */
    private int widthClass = 1;
    /** Slots per home row; phones keep four, tablets spread one page over more columns. */
    private int homeColumns = AppRepo.PAGE_COLUMNS;
    private int tileDp = 48;
    /** Density the tile sizes were last built for, so a change from setup is picked up. */
    private int appliedDensity = 1;
    private int dockTileDp = 50;
    private float labelSp = 10.5f;
    private int drawerIconDp = 52;
    private float drawerLabelSp = 11f;
    private int drawerColumns = 4;
    private int dragTurnDir;
    private boolean dragTurnLocked;
    private final Runnable dragTurn = new Runnable() {
        @Override
        public void run() {
            turnPageForDrag();
        }
    };


    /** Asks the installer to open an update the moment its download finishes. */
    private final BroadcastReceiver downloadReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L);
            if (id >= 0 && id == prefs.pendingDownload()) {
                markUpdateReady(id);
            }
        }
    };

    private String appliedLanguage = "";
    private boolean layoutDirty = true;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat format24 = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private final SimpleDateFormat format12 = new SimpleDateFormat("h:mm", Locale.getDefault());
    private final SimpleDateFormat formatAmPm = new SimpleDateFormat("a", Locale.getDefault());
    private final SimpleDateFormat formatDate = new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault());
    private final SimpleDateFormat formatHour = new SimpleDateFormat("H", Locale.US);

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            updateClock();
            handler.postDelayed(this, 1000L);
        }
    };

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            int pct = (level >= 0 && scale > 0) ? Math.round(level * 100f / scale) : -1;
            batteryCharging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL;
            batteryPct = pct;
            updateBattery();
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            layoutDirty = true;
            if (!resumed) {
                // The install finished while another app was in front; onResume rescans.
                return;
            }
            handler.removeCallbacks(refreshApps);
            handler.postDelayed(refreshApps, 400L);
        }
    };

    private final Runnable refreshApps = new Runnable() {
        @Override
        public void run() {
            if (!resumed) {
                // Leave layoutDirty set so coming home does the work.
                return;
            }
            repo.load();
            layoutDirty = false;
            applyTheme(true);
            refreshDrawer();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        repo = AppRepo.get(this);
        pal = Palette.of(prefs.accentColor(), prefs.light());
        getWindow().setBackgroundDrawable(new ColorDrawable(pal.bgTop));
        setContentView(R.layout.activity_main);

        adapter = new AppGridAdapter(this);
        bindViews();
        appsGrid.setAdapter(adapter);
        setupWindow();
        wireListeners();
        resumed = true;
        // Registered for the activity's whole life: a download+install happens while a
        // store or browser is on screen, when a resume-only receiver would miss it.
        try {
            registerReceiver(packageReceiver, packageFilter());
        } catch (Throwable ignored) {
            // already registered
        }

        applyTheme(true);
        appliedLanguage = prefs.language();
        if (!prefs.setupDone()) {
            // First run: walk through language, colour and the home-button choice. Reuse a
            // setup screen that is already open instead of stacking a second one at step one.
            startActivity(new Intent(this, SetupActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        } else if (isDeliberateLaunch(getIntent())) {
            // Opening the app on purpose (its icon rather than the home button) shows options.
            handler.postDelayed(optionsSheet, 350L);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        // Re-enumerating every installed app (and decoding its icon) is the expensive part
        // of showing home again. Only do it when something actually changed.
        // A tile can be caught mid-press when another app takes the screen; put it back.
        Fx.restore(homeContainer);
        if (!layoutDirty && packagesChangedSinceScan()) {
            layoutDirty = true;
        }
        if (layoutDirty || repo.all().isEmpty()) {
            repo.load();
            layoutDirty = false;
            applyTheme(true);
            refreshDrawer();
            // Coming back from another app is not a launch: replaying the entrance animation
            // was what made home look like it was still loading.
            if (!homeShown) {
                homeShown = true;
                playHomeEntrance();
            }
        } else if (!themeKey().equals(appliedThemeKey)) {
            // Nothing visible changed while another app was in front, so there is no theme
            // pass to run; only a real change (accent, wallpaper, shape) costs one.
            applyTheme(false);
        } else {
            updateBattery();
        }
        if (!TextUtils.equals(prefs.language(), appliedLanguage)) {
            // The setup screens can change the language while home sits underneath them.
            appliedLanguage = prefs.language();
            recreate();
            return;
        }
        updateClock();
        if (prefs.homeDensity() != appliedDensity) {
            // Setup (or Settings) changed the home layout while another screen was on top.
            scheduleFit();
        }
        refreshDefaultBanner();
        checkForUpdates(false);
        checkDownloadedUpdate();
        refreshUpdateStatus();

        try {
            registerReceiver(downloadReceiver,
                    new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE));
        } catch (Throwable ignored) {
            // already registered
        }

        registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));

        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        handler.removeCallbacks(ticker);
        handler.removeCallbacks(updatePoll);
        try {
            unregisterReceiver(batteryReceiver);
        } catch (Throwable ignored) {
            // not registered
        }
        try {
            unregisterReceiver(downloadReceiver);
        } catch (Throwable ignored) {
            // not registered
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            unregisterReceiver(packageReceiver);
        } catch (Throwable ignored) {
            // not registered
        }
    }

    private IntentFilter packageFilter() {
        IntentFilter packages = new IntentFilter();
        packages.addAction(Intent.ACTION_PACKAGE_ADDED);
        packages.addAction(Intent.ACTION_PACKAGE_REMOVED);
        packages.addAction(Intent.ACTION_PACKAGE_CHANGED);
        packages.addAction(Intent.ACTION_PACKAGE_REPLACED);
        packages.addDataScheme("package");
        return packages;
    }

    /**
     * True when something was installed, removed or replaced since the last app scan.
     * This survives this process being killed while an install was running.
     */
    private boolean packagesChangedSinceScan() {
        if (Build.VERSION.SDK_INT < 26) {
            return false;
        }
        return AppRepo.changedSince(getPackageManager(), prefs.scanSequence());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (drawerOpen) {
            closeDrawer();
        }
        if (prefs.setupDone() && isDeliberateLaunch(intent)) {
            handler.postDelayed(optionsSheet, 250L);
        }
    }

    /** True when the app was opened as an app; the home button sends CATEGORY_HOME instead. */
    private boolean isDeliberateLaunch(Intent intent) {
        if (intent == null) {
            return false;
        }
        return intent.hasCategory(Intent.CATEGORY_LAUNCHER)
                && !intent.hasCategory(Intent.CATEGORY_HOME);
    }

    private final Runnable optionsSheet = new Runnable() {
        @Override
        public void run() {
            showOptionsSheet();
        }
    };

    @Override
    public void onBackPressed() {
        if (drawerOpen) {
            closeDrawer();
            return;
        }
        // On the home screen back does nothing, like every launcher.
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (gestures != null) {
            gestures.onTouchEvent(event);
        }
        return super.dispatchTouchEvent(event);
    }

    // ---------------------------------------------------------------- setup

    private void bindViews() {
        root = findViewById(R.id.root);
        wallpaperView = (ImageView) findViewById(R.id.wallpaperView);
        wallpaperScrim = findViewById(R.id.wallpaperScrim);
        wallpaperTintView = findViewById(R.id.wallpaperTint);
        pageDots = (LinearLayout) findViewById(R.id.pageDots);
        drawerScrim = findViewById(R.id.drawerScrim);
        drawerPanel = findViewById(R.id.drawerPanel);
        homeContainer = (LinearLayout) findViewById(R.id.homeContainer);
        topBar = (LinearLayout) findViewById(R.id.topBar);
        clockBlock = (LinearLayout) findViewById(R.id.clockBlock);
        heroRule = findViewById(R.id.heroRule);
        favoritesGrid = (LinearLayout) findViewById(R.id.favoritesGrid);
        favRowTop = (LinearLayout) findViewById(R.id.favRowTop);
        favRow0 = (LinearLayout) findViewById(R.id.favRow0);
        favRow1 = (LinearLayout) findViewById(R.id.favRow1);
        favRow2 = (LinearLayout) findViewById(R.id.favRow2);
        dockRow = (LinearLayout) findViewById(R.id.dockRow);
        dockShelf = (LinearLayout) findViewById(R.id.dockShelf);
        dockHandle = findViewById(R.id.dockHandle);
        commandRow = (LinearLayout) findViewById(R.id.commandRow);
        searchPill = (LinearLayout) findViewById(R.id.searchPill);
        allAppsButton = (LinearLayout) findViewById(R.id.allAppsButton);
        defaultBanner = (LinearLayout) findViewById(R.id.defaultBanner);
        brandDot = findViewById(R.id.brandDot);
        greetDot = findViewById(R.id.greetDot);
        searchIcon = (ImageView) findViewById(R.id.searchIcon);
        brand = (TextView) findViewById(R.id.brand);
        clockView = (TextView) findViewById(R.id.clockView);
        clockSuffix = (TextView) findViewById(R.id.clockSuffix);
        dateView = (TextView) findViewById(R.id.dateView);
        greetView = (TextView) findViewById(R.id.greetView);
        batteryChip = (TextView) findViewById(R.id.batteryChip);
        searchHint = (TextView) findViewById(R.id.searchHint);
        allAppsLabel = (TextView) findViewById(R.id.allAppsLabel);
        bannerText = (TextView) findViewById(R.id.bannerText);
        bannerAction = (TextView) findViewById(R.id.bannerAction);
        drawerCount = (TextView) findViewById(R.id.drawerCount);
        drawerEmpty = (TextView) findViewById(R.id.drawerEmpty);
        drawerFilters = (LinearLayout) findViewById(R.id.drawerFilters);
        filterApps = (TextView) findViewById(R.id.filterApps);
        filterLocked = (TextView) findViewById(R.id.filterLocked);
        filterHidden = (TextView) findViewById(R.id.filterHidden);
        filterApps.setText(R.string.filter_apps);
        filterLocked.setText(R.string.filter_locked);
        filterHidden.setText(R.string.filter_hidden);
        settingsButton = (ImageButton) findViewById(R.id.settingsButton);
        quickButton = (ImageButton) findViewById(R.id.quickButton);
        drawerClose = (ImageButton) findViewById(R.id.drawerClose);
        bannerClose = (ImageButton) findViewById(R.id.bannerClose);
        appsGrid = (GridView) findViewById(R.id.appsGrid);
        drawerSearch = (EditText) findViewById(R.id.drawerSearch);
        updateStatusBar = (LinearLayout) findViewById(R.id.updateStatus);
        updateStatusText = (TextView) findViewById(R.id.updateStatusText);
        updateStatusAction = (TextView) findViewById(R.id.updateStatusAction);
    }

    private void setupWindow() {
        Window window = getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View view, WindowInsets insets) {
                int top = insets.getSystemWindowInsetTop();
                int bottom = insets.getSystemWindowInsetBottom();
                int horizontal = Ui.dp(MainActivity.this, 20);
                homeContainer.setPadding(horizontal, top + Ui.dp(MainActivity.this, 14), horizontal,
                        bottom + Ui.dp(MainActivity.this, 12));
                drawerPanel.setPadding(horizontal, top + Ui.dp(MainActivity.this, 16), horizontal,
                        bottom + Ui.dp(MainActivity.this, 10));
                scheduleFit();
                return insets;
            }
        });
    }

    private void wireListeners() {
        searchPill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openDrawer(true);
            }
        });

        allAppsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openDrawer(false);
            }
        });

        settingsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSettings();
            }
        });

        // One tap on the strip, or on the battery chip, gets to quick controls. The
        // swipe-down gesture still works for people who already use it.
        quickButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Fx.pop(v);
                openQuickControls();
            }
        });

        batteryChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openQuickControls();
            }
        });

        updateStatusBar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showUpdateStatusSheet();
            }
        });

        drawerClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeDrawer();
            }
        });

        filterApps.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setDrawerFilter(FILTER_APPS);
            }
        });
        filterLocked.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setDrawerFilter(FILTER_LOCKED);
            }
        });
        filterHidden.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestHiddenFilter();
            }
        });

        drawerScrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeDrawer();
            }
        });

        drawerEmpty.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                repo.load();
                applyTheme(true);
                refreshDrawer();
                Toast.makeText(MainActivity.this, R.string.apps_reloaded, Toast.LENGTH_SHORT).show();
            }
        });

        bannerAction.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openHomeSettings();
            }
        });

        bannerClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                bannerDismissed = true;
                refreshDefaultBanner();
            }
        });

        // Rotation, split-screen and freeform resizes change the container's bounds without
        // touching the insets, so the density pass has to listen to the layout itself.
        homeContainer.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                int width = right - left;
                int height = bottom - top;
                if (width == lastHomeWidth && height == lastHomeHeight) {
                    return;
                }
                lastHomeWidth = width;
                lastHomeHeight = height;
                scheduleFit();
            }
        });

        homeContainer.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                showSettings();
                return true;
            }
        });

        drawerSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                refreshDrawer();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        drawerSearch.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_SEARCH
                        || actionId == EditorInfo.IME_ACTION_DONE) {
                    String query = drawerSearch.getText().toString().trim();
                    if (!query.isEmpty()) {
                        showSearchOptions(query);
                        return true;
                    }
                }
                return false;
            }
        });

        appsGrid.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void                onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                Fx.pop(view);
                launch(adapter.getItem(position));
            }
        });

        appsGrid.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                showAppMenu(adapter.getItem(position), WHERE_DRAWER, -1);
                return true;
            }
        });

        setupDropTargets();

        gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent first, MotionEvent second, float velocityX, float velocityY) {
                if (first == null || second == null) {
                    return false;
                }
                float deltaY = second.getY() - first.getY();
                float deltaX = second.getX() - first.getX();
                int threshold = Ui.dp(MainActivity.this, 64);
                if (!drawerOpen && Math.abs(deltaX) > threshold
                        && Math.abs(deltaX) > Math.abs(deltaY) && Math.abs(velocityX) > 700) {
                    goToPage(deltaX < 0 ? currentPage + 1 : currentPage - 1);
                    return true;
                }
                if (deltaY < -threshold && velocityY < -650 && !drawerOpen) {
                    openDrawer(false);
                    return true;
                }
                if (deltaY > threshold / 2 && velocityY > 400 && !drawerOpen) {
                    openQuickControls();
                    return true;
                }
                // Swiping down closes the drawer, but only from the top of the list: a
                // downward flick that is just scrolling back up through the apps must not
                // take the drawer away.
                if (deltaY > threshold && velocityY > 650 && drawerOpen
                        && !appsGrid.canScrollVertically(-1)) {
                    closeDrawer();
                    return true;
                }
                return false;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (!drawerOpen) {
                    openDrawer(false);
                    return true;
                }
                return false;
            }
        });
    }

    // --------------------------------------------------------------- theme

    private void applyTheme(boolean rebuild) {
        pal = Palette.of(prefs.accentColor(), prefs.light());
        getWindow().setBackgroundDrawable(new ColorDrawable(pal.bgTop));
        applySystemBars();

        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{pal.bgTop, pal.bgBottom}));

        applyWallpaper();

        brand.setTextColor(pal.textDim);
        brandDot.setBackground(Ui.round(pal.accent, Ui.dp(this, 4)));
        greetDot.setBackground(Ui.round(pal.accent, Ui.dp(this, 4)));
        clockView.setTextColor(pal.text);
        clockSuffix.setTextColor(pal.textDim);
        heroRule.setBackground(Ui.round(pal.accent, Ui.dp(this, 2)));
        dateView.setTextColor(pal.textDim);
        greetView.setTextColor(pal.textFaint);
        searchHint.setTextColor(pal.textFaint);
        allAppsLabel.setTextColor(pal.textDim);
        bannerText.setTextColor(pal.textDim);
        bannerAction.setTextColor(pal.onAccent);
        bannerAction.setBackground(Ui.ripple(pal.accent, Ui.dp(this, 14), pal.ripple));
        batteryChip.setTextColor(pal.textDim);
        batteryChip.setBackground(Ui.round(pal.card, Ui.dp(this, 18)));

        searchIcon.setColorFilter(pal.textDim);
        settingsButton.setColorFilter(pal.textDim);
        quickButton.setColorFilter(pal.textDim);
        drawerClose.setColorFilter(pal.textDim);
        bannerClose.setColorFilter(pal.textFaint);

        searchPill.setBackground(Ui.ripple(pal.card, Ui.dp(this, 27), pal.ripple));
        allAppsButton.setBackground(Ui.ripple(pal.card, Ui.dp(this, 22), pal.ripple));
        defaultBanner.setBackground(Ui.roundStroke(pal.card, Ui.dp(this, 20), Ui.dp(this, 1), pal.stroke));
        // The shelf is a tinted tray with a handle; the tile row itself stays transparent so
        // the tint reads as one surface behind the icons.
        dockShelf.setBackground(Ui.gradient(Theme.alpha(pal.accent, 10),
                Theme.alpha(pal.accent, 26), Ui.dp(this, 30)));
        dockHandle.setBackground(Ui.round(Theme.alpha(pal.text, 28), Ui.dp(this, 2)));
        dockRow.setBackground(null);
        pageDots.setBackground(Ui.round(pal.card, Ui.dp(this, 14)));

        drawerPanel.setBackground(Ui.gradient(pal.bgTop, pal.bgBottom, 0f));
        drawerScrim.setBackgroundColor(pal.light ? 0x66000000 : 0xB3000000);
        drawerSearch.setTextColor(pal.text);
        drawerSearch.setHintTextColor(pal.textFaint);
        ((View) drawerSearch.getParent()).setBackground(Ui.round(pal.card, Ui.dp(this, 25)));
        drawerCount.setTextColor(pal.textFaint);
        drawerEmpty.setTextColor(pal.textDim);

        adapter.setStyle(pal, prefs.tileShape());

        if (rebuild) {
            rebuildHome();
            rebuildDock();
        }
        refreshUpdateStatus();
        updateBattery();
        appliedThemeKey = themeKey();
    }

    /** Everything a theme pass depends on; equal keys mean the pass would change nothing. */
    private String themeKey() {
        return prefs.accentColor() + "|" + prefs.light() + "|" + prefs.tileShape() + "|"
                + prefs.wallpaperMode() + "|" + prefs.wallpaperUri() + "|" + prefs.wallpaperTint();
    }

    private void applyWallpaper() {
        int mode = prefs.wallpaperMode();
        if (mode == Prefs.BG_SYSTEM) {
            // The window manager draws the phone's own wallpaper behind the launcher, so live
            // wallpapers work too. Reading it as a bitmap needs READ_EXTERNAL_STORAGE, which a
            // home app has no business asking for, and silently fails without it.
            hideWallpaperLayer();
            showWindowWallpaper(true);
            wallpaperScrim.setBackgroundColor(scrimColor());
            int tint = Math.max(0, Math.min(85, prefs.wallpaperTint()));
            if (tint <= 0) {
                wallpaperTintView.setVisibility(View.GONE);
            } else {
                wallpaperTintView.setVisibility(View.VISIBLE);
                wallpaperTintView.setBackgroundColor(Theme.alpha(pal.accent,
                        Math.round(255f * tint / 100f)));
            }
            return;
        }
        // Every other mode paints its own background, so stop letting the window show through.
        showWindowWallpaper(false);
        if (mode == Prefs.BG_DEFAULT) {
            if (wallpaperBitmap == null || !BUNDLED_WALLPAPER.equals(wallpaperBitmapUri)) {
                wallpaperBitmap = decodeBundledWallpaper();
                wallpaperBitmapUri = BUNDLED_WALLPAPER;
            }
            if (wallpaperBitmap == null) {
                hideWallpaperLayer();
                return;
            }
            if (wallpaperPreview == null || !BUNDLED_WALLPAPER.equals(wallpaperPreviewKey)) {
                // The shipped art is already composed for one screenful, so it ignores whatever
                // crop a custom image left behind.
                wallpaperPreview = fitToScreen(wallpaperBitmap, 1f, 0f, 0f);
                wallpaperPreviewKey = BUNDLED_WALLPAPER;
            }
            wallpaperView.setImageBitmap(wallpaperPreview);
            showWallpaperLayer();
            claimSystemWallpaper();
            return;
        }
        if (mode == Prefs.BG_CUSTOM) {
            String uriString = prefs.wallpaperUri();
            if (TextUtils.isEmpty(uriString)) {
                hideWallpaperLayer();
                return;
            }
            if (wallpaperBitmap == null || !uriString.equals(wallpaperBitmapUri)) {
                wallpaperBitmap = decodeWallpaper(Uri.parse(uriString));
                wallpaperBitmapUri = uriString;
            }
            if (wallpaperBitmap == null) {
                hideWallpaperLayer();
                return;
            }
            String key = uriString + "|" + prefs.cropZoom() + "|" + prefs.cropOffsetX()
                    + "|" + prefs.cropOffsetY();
            if (wallpaperPreview == null || !key.equals(wallpaperPreviewKey)) {
                wallpaperPreview = screenSizedBitmap(wallpaperBitmap);
                wallpaperPreviewKey = key;
            }
            wallpaperView.setImageBitmap(wallpaperPreview);
            showWallpaperLayer();
            return;
        }
        hideWallpaperLayer();
    }

    /** The scrim that keeps home text readable over any wallpaper. */
    private int scrimColor() {
        if (prefs.wallpaperMode() == Prefs.BG_DEFAULT) {
            // The shipped art is the launcher's own backdrop, so it keeps more of its colour
            // than a photo would: dark enough for white text, bright enough to read the drawing.
            return pal.light ? 0x99F4F6FA : 0x80070A0E;
        }
        return pal.light ? 0xC2F4F6FA : 0xB3070A0E;
    }

    /**
     * Hands the launcher's background to the window manager so the real wallpaper shows behind
     * home, and takes it back when home paints its own gradient instead.
     */
    private void showWindowWallpaper(boolean on) {
        Window window = getWindow();
        if (window == null) {
            return;
        }
        if (on) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Color.TRANSPARENT);
            root.setBackgroundColor(Color.TRANSPARENT);
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
            window.setBackgroundDrawable(new ColorDrawable(pal.bgTop));
            root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{pal.bgTop, pal.bgBottom}));
        }
    }

    private void showWallpaperLayer() {
        wallpaperView.setVisibility(View.VISIBLE);
        wallpaperScrim.setBackgroundColor(scrimColor());
        int tint = Math.max(0, Math.min(85, prefs.wallpaperTint()));
        if (tint <= 0) {
            wallpaperTintView.setVisibility(View.GONE);
        } else {
            wallpaperTintView.setVisibility(View.VISIBLE);
            wallpaperTintView.setBackgroundColor(Theme.alpha(pal.accent, Math.round(255f * tint / 100f)));
        }
    }

    private void hideWallpaperLayer() {
        wallpaperView.setVisibility(View.GONE);
        wallpaperView.setImageDrawable(null);
        wallpaperScrim.setBackgroundColor(Color.TRANSPARENT);
        wallpaperTintView.setVisibility(View.GONE);
    }

    private void applySystemBars() {
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (pal.light) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    // ---------------------------------------------------------------- home

    /** Home settles in with a short stagger after a rebuild instead of snapping into place. */
    private void playHomeEntrance() {
        Fx.rise(topBar, 0L, 6);
        Fx.rise(clockBlock, 40L, 14);
        Fx.rise(searchPill, 90L, 12);
        Fx.rise(favoritesGrid, 140L, 12);
        Fx.rise(dockRow, 190L, 10);
        Fx.rise(allAppsButton, 230L, 8);
    }

    /** The home canvas, top row first; each row owns homeColumns slots. */
    private LinearLayout[] homeRows() {
        return new LinearLayout[]{favRowTop, favRow0, favRow1, favRow2};
    }

    /** Rows a page needs at the current column count: four on a phone, two on a wide tablet. */
    private int homeRowCount() {
        return (AppRepo.PAGE_SLOTS + homeColumns - 1) / homeColumns;
    }

    private void rebuildHome() {
        if (currentPage < 0) {
            currentPage = prefs.homePage();
        }
        int pageCount = repo.pages().size();
        if (currentPage >= pageCount) {
            currentPage = pageCount - 1;
        }
        if (currentPage < 0) {
            currentPage = 0;
        }

        LinearLayout[] rows = homeRows();
        int usedRows = Math.min(rows.length, homeRowCount());
        for (int i = 0; i < rows.length; i++) {
            rows[i].removeAllViews();
            // A tablet needs fewer, wider rows; the unused ones step out of the stack.
            rows[i].setVisibility(i < usedRows ? View.VISIBLE : View.GONE);
        }
        AppRepo.Page page = repo.page(currentPage);
        for (int i = 0; i < AppRepo.PAGE_SLOTS; i++) {
            // Filled top down, row by row: one row sits above where the canvas used to start
            // and two more below it, so a tile can be dragged a row higher or lower.
            LinearLayout row = rows[Math.min(rows.length - 1, i / homeColumns)];
            View slot;
            if (i < page.slots.size()) {
                AppRepo.Slot homeSlot = page.slots.get(i);
                if (homeSlot.folder != null) {
                    slot = buildFolderTile(homeSlot.folder, i);
                } else if (homeSlot.app != null) {
                    slot = buildTile(homeSlot.app, true, false, i);
                } else {
                    slot = new View(this);
                    slot.setVisibility(View.INVISIBLE);
                }
            } else {
                slot = new View(this);
                slot.setVisibility(View.INVISIBLE);
            }
            row.addView(slot, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        updatePageDots();
    }

    private void rebuildDock() {
        dockRow.removeAllViews();
        List<AppEntry> dock = repo.dock();
        for (int i = 0; i < AppRepo.DOCK_SLOTS; i++) {
            View slot;
            if (i < dock.size()) {
                slot = buildTile(dock.get(i), false, true, i);
            } else {
                slot = new View(this);
                slot.setVisibility(View.INVISIBLE);
            }
            dockRow.addView(slot, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
    }

    // ------------------------------------------------------- home density

    /**
     * Fixed heights per density level, comfy to minimal. Each number is the whole home's fixed
     * stack in dp: status strip, clock block, command row, grid, pager and shelf.
     */
    private static final int[] FIT_BUDGET = {544, 497, 461, 431, 413, 374, 359, 336, 316, 300, 286};
    private static final int[] FIT_ROW = {70, 66, 62, 60, 60, 62, 62, 56, 52, 48, 44};
    private static final int[] FIT_GAP = {5, 4, 4, 3, 3, 3, 3, 3, 2, 2, 2};
    private static final int[] FIT_GRID_TOP = {12, 10, 8, 6, 5, 4, 4, 2, 2, 2, 2};
    private static final int[] FIT_DOCK = {80, 76, 72, 68, 62, 62, 62, 56, 54, 52, 50};
    private static final int[] FIT_PAGER = {12, 8, 6, 4, 4, 2, 2, 2, 2, 2, 2};
    private static final int[] FIT_TOP_BAR = {44, 44, 42, 40, 38, 36, 36, 34, 32, 30, 30};
    private static final int[] FIT_COMMAND = {54, 50, 50, 48, 46, 44, 44, 42, 40, 38, 38};
    private static final float[] FIT_CLOCK = {60f, 52f, 44f, 38f, 34f, 30f, 30f, 28f, 26f, 24f, 22f};
    private int homeLevel = -1;
    /** Extra levels taken because the measured stack still did not fit. */
    private int overflowStep;
    private int lastHomeHeight = -1;
    private int lastHomeWidth = -1;

    private final Runnable homeFit = new Runnable() {
        @Override
        public void run() {
            fitHome();
        }
    };

    private final Runnable verifyFit = new Runnable() {
        @Override
        public void run() {
            stepDownIfOverflowing();
        }
    };

    private void scheduleFit() {
        if (homeContainer == null) {
            return;
        }
        homeContainer.removeCallbacks(homeFit);
        homeContainer.post(homeFit);
    }

    /**
     * Chooses one of four densities for the current window, so the pager pill and the dock
     * always stay on screen: on a short phone, with the default-launcher banner open, and
     * with the update status chip showing.
     */
    private void fitHome() {
        if (homeContainer == null || dockShelf == null || favRowTop == null
                || favRow0 == null || favRow2 == null) {
            return;
        }
        int content = homeContainer.getHeight() - homeContainer.getPaddingTop()
                - homeContainer.getPaddingBottom();
        int widthPx = homeContainer.getWidth();
        if (content <= 0 || widthPx <= 0) {
            return;
        }
        // Classify by the shortest side: a phone rotated to landscape is still a phone, not
        // a tablet, so it keeps phone tile sizes and only gains horizontal room.
        int widthDp = Math.round(widthPx / getResources().getDisplayMetrics().density);
        int heightDp = Math.round(homeContainer.getHeight()
                / getResources().getDisplayMetrics().density);
        applyWidthClass(Math.min(widthDp, heightDp));
        // On a tablet the launcher widens its canvas so eight tiles have room; a phone keeps
        // its normal 22dp inset and a 520dp rim.
        int maxContent = Ui.dp(this, widthClass >= 3 ? 820 : widthClass == 2 ? 700 : 520);
        int side = Math.max(Ui.dp(this, widthClass == 0 ? 16 : 22), (widthPx - maxContent) / 2);
        if (homeContainer.getPaddingLeft() != side) {
            homeContainer.setPadding(side, homeContainer.getPaddingTop(), side,
                    homeContainer.getPaddingBottom());
            content = homeContainer.getHeight() - homeContainer.getPaddingTop()
                    - homeContainer.getPaddingBottom();
        }
        // The drawer is about width, not device class: a landscape phone can take six
        // columns too, and a portrait phone keeps four.
        if (drawerPanel != null) {
            int drawerSide = Math.max(Ui.dp(this, 20),
                    (widthPx - Ui.dp(this, widthClass >= 3 ? 900 : 720)) / 2);
            drawerPanel.setPadding(drawerSide, drawerPanel.getPaddingTop(), drawerSide,
                    drawerPanel.getPaddingBottom());
            int drawerDp = Math.round((widthPx - 2 * drawerSide)
                    / getResources().getDisplayMetrics().density);
            setDrawerColumns(Math.max(4, Math.min(8, Math.round(drawerDp / 120f))));
        }
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        int dp = Math.round(content / metrics.density);
        int reserved = 0;
        if (defaultBanner != null && defaultBanner.getVisibility() == View.VISIBLE) {
            reserved += 58;
        }
        if (updateStatusBar != null && updateStatusBar.getVisibility() == View.VISIBLE) {
            reserved += 52;
        }
        if (metrics.scaledDensity > metrics.density) {
            // Larger system text makes the clock block taller than its nominal budget.
            reserved += Math.round((metrics.scaledDensity / metrics.density - 1f) * 60f);
        }
        overflowStep = 0;
        int level = FIT_BUDGET.length - 1;
        for (int i = 0; i < FIT_BUDGET.length; i++) {
            // Bigger tiles (tablets) need taller rows than the table assumes. The table
            // budgets three rows; a page can show more or fewer, so pay for the rows and gaps
            // it does not know about, plus any tile growth over its row height.
            int pageRows = homeRowCount();
            int extraRows = pageRows - 3;
            int tileExtra = pageRows * Math.max(0, (tileDp + 19) - FIT_ROW[i])
                    + extraRows * (FIT_ROW[i] + FIT_GAP[i])
                    + FIT_ROW[i] + FIT_GAP[i];
            int dockExtra = Math.max(0, (dockTileDp + 12) - FIT_DOCK[i]);
            if (dp - reserved >= FIT_BUDGET[i] + tileExtra + dockExtra + 12) {
                level = i;
                break;
            }
        }
        applyHomeLevel(level);
        // The table is an estimate: measure what actually landed and correct it if needed.
        homeContainer.removeCallbacks(verifyFit);
        homeContainer.post(verifyFit);
    }

    /**
     * Measures the laid-out home after a density change. Weighted spacers are ignored because
     * they only ever take left-over space; everything else is real content the window has to
     * hold. If it still does not fit, take one more level and measure again, down to the floor.
     */
    private void stepDownIfOverflowing() {
        if (homeContainer == null || homeLevel < 0 || homeContainer.getHeight() <= 0) {
            return;
        }
        int content = homeContainer.getHeight() - homeContainer.getPaddingTop()
                - homeContainer.getPaddingBottom();
        if (homeStackHeight() <= content + 1) {
            return;
        }
        int next = homeLevel + 1;
        if (next >= FIT_BUDGET.length) {
            return;
        }
        overflowStep++;
        applyHomeLevel(next);
        homeContainer.post(verifyFit);
    }

    private int homeStackHeight() {
        int needed = 0;
        for (int i = 0; i < homeContainer.getChildCount(); i++) {
            View child = homeContainer.getChildAt(i);
            if (child.getVisibility() == View.GONE) {
                continue;
            }
            ViewGroup.LayoutParams params = child.getLayoutParams();
            int weight = params instanceof LinearLayout.LayoutParams
                    ? (int) ((LinearLayout.LayoutParams) params).weight : 0;
            if (weight > 0) {
                continue;
            }
            needed += child.getHeight();
            if (params instanceof LinearLayout.LayoutParams) {
                needed += ((LinearLayout.LayoutParams) params).topMargin
                        + ((LinearLayout.LayoutParams) params).bottomMargin;
            }
        }
        return needed;
    }

    /**
     * Small phones get smaller tiles and tighter insets, tablets bigger tiles and a sixth
     * column in the drawer, so the same build feels native on a 4.7" phone and a 10" tablet.
     */
    private void applyWidthClass(int widthDp) {
        int next = widthDp < 340 ? 0 : widthDp < 600 ? 1 : widthDp < 720 ? 2 : 3;
        int density = prefs.homeDensity();
        if (next == widthClass && density == appliedDensity) {
            return;
        }
        widthClass = next;
        appliedDensity = density;
        // One page still holds PAGE_SLOTS tiles; a tablet only lays them out over more columns
        // and fewer rows, so a saved home keeps its order on every screen size.
        int nextColumns = next >= 3 ? 8 : next == 2 ? 6 : AppRepo.PAGE_COLUMNS;
        boolean columnsChanged = nextColumns != homeColumns;
        homeColumns = nextColumns;
        if (next == 0) {
            tileDp = 44;
            dockTileDp = 46;
            labelSp = 9.5f;
            drawerIconDp = 48;
            drawerLabelSp = 10f;
        } else if (next == 1) {
            tileDp = 48;
            dockTileDp = 50;
            labelSp = 10.5f;
            drawerIconDp = 52;
            drawerLabelSp = 11f;
        } else if (next == 2) {
            tileDp = 56;
            dockTileDp = 58;
            labelSp = 11.5f;
            drawerIconDp = 60;
            drawerLabelSp = 12f;
        } else {
            // Eight columns leave room for fuller tiles than the old four-column canvas.
            tileDp = 64;
            dockTileDp = 66;
            labelSp = 12f;
            drawerIconDp = 64;
            drawerLabelSp = 12.5f;
        }
        // The home layout choice from setup: the same tiles, a little larger or smaller.
        if (density == 0) {
            tileDp = Math.max(38, Math.round(tileDp * 0.88f));
            dockTileDp = Math.max(40, Math.round(dockTileDp * 0.9f));
        } else if (density == 2) {
            tileDp = Math.round(tileDp * 1.12f);
            dockTileDp = Math.round(dockTileDp * 1.08f);
        }
        syncDrawerStyle();
        if (favRowTop != null && favRow0 != null && favRow2 != null) {
            int keep = homeLevel;
            homeLevel = -1;
            rebuildHome();
            rebuildDock();
            if (columnsChanged) {
                setupDropTargets();
            }
            if (keep >= 0) {
                applyHomeLevel(keep);
            }
        }
    }

    /** Keeps the drawer's tile and label sizes in step with the current width class. */
    private void syncDrawerStyle() {
        if (adapter != null) {
            adapter.setIconDp(drawerIconDp);
            adapter.setLabelSp(drawerLabelSp);
        }
    }

    private void setDrawerColumns(int columns) {
        if (appsGrid == null || columns == drawerColumns) {
            return;
        }
        drawerColumns = columns;
        appsGrid.setNumColumns(columns);
    }

    private void applyHomeLevel(int level) {
        if (level == homeLevel) {
            return;
        }
        homeLevel = level;
        int row = Math.max(Ui.dp(this, FIT_ROW[level]), Ui.dp(this, tileDp + 19));
        LinearLayout[] rows = homeRows();
        for (int i = 0; i < rows.length; i++) {
            setHeight(rows[i], row);
            setTopMargin(rows[i], i == 0 ? 0 : Ui.dp(this, FIT_GAP[level]));
        }
        setTopMargin(favoritesGrid, Ui.dp(this, FIT_GRID_TOP[level]));
        setHeight(dockRow, Math.max(Ui.dp(this, FIT_DOCK[level]),
                Ui.dp(this, dockTileDp + 12)));
        setTopMargin(pageDots, Ui.dp(this, FIT_PAGER[level]));
        setHeight(commandRow, Ui.dp(this, FIT_COMMAND[level]));
        setHeight(searchPill, Ui.dp(this, FIT_COMMAND[level]));
        setHeight(allAppsButton, Ui.dp(this, FIT_COMMAND[level]));
        clockView.setTextSize(FIT_CLOCK[level]);
        // On the tightest levels the date and then the greeting step aside, so the dock keeps
        // a height that still fits its icons and the pager pill stays whole.
        dateView.setVisibility(level >= 5 ? View.GONE : View.VISIBLE);
        int greet = level >= 7 ? View.GONE : View.VISIBLE;
        greetDot.setVisibility(greet);
        greetView.setVisibility(greet);
        // A wide, short window (landscape phone) cannot hold the clock and the canvas both.
        clockBlock.setVisibility(level >= 8 ? View.GONE : View.VISIBLE);
        setHeight(topBar, Ui.dp(this, FIT_TOP_BAR[level]));
        homeContainer.requestLayout();
    }

    private void setHeight(View view, int height) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params == null) {
            return;
        }
        params.height = height;
        view.setLayoutParams(params);
    }

    private void setTopMargin(View view, int margin) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params instanceof LinearLayout.LayoutParams) {
            ((LinearLayout.LayoutParams) params).topMargin = margin;
            view.setLayoutParams(params);
        }
    }

    private View buildTile(final AppEntry entry, final boolean withLabel, final boolean isDock, final int index) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setBackground(Ui.ripple(Color.TRANSPARENT, Ui.dp(this, 20), pal.ripple));
        tile.setContentDescription(entry.label);

        int sizeDp = isDock ? dockTileDp : tileDp;
        int sizePx = Ui.dp(this, sizeDp);
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(entry.icon());
        int padding = Ui.dp(this, sizeDp >= 56 ? 9 : 7);
        icon.setPadding(padding, padding, padding, padding);
        icon.setBackground(Ui.round(pal.tileBg, Ui.tileRadius(this, prefs.tileShape(), sizeDp)));
        // A locked app wears a small padlock, so the password is never a surprise after a tap.
        FrameLayout iconBox = new FrameLayout(this);
        iconBox.addView(icon, new FrameLayout.LayoutParams(sizePx, sizePx));
        if (prefs.locked(entry.pkg)) {
            iconBox.addView(lockBadge(), lockBadgeParams(Gravity.BOTTOM | Gravity.END));
        }
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(sizePx, sizePx);
        if (isDock) {
            iconParams.topMargin = Ui.dp(this, 11);
        }
        tile.addView(iconBox, iconParams);

        if (withLabel) {
            TextView label = new TextView(this);
            label.setText(entry.label);
            label.setTextSize(labelSp);
            label.setTextColor(pal.textDim);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setGravity(Gravity.CENTER);
            label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            labelParams.topMargin = Ui.dp(this, 5);
            tile.addView(label, labelParams);
        }

        tile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Fx.pop(v);
                launch(entry);
            }
        });
        tile.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                beginDrag(v, entry, isDock ? DRAG_DOCK : DRAG_HOME, index);
                return true;
            }
        });
        return tile;
    }

    private void launch(AppEntry entry) {
        launch(entry, false);
    }

    /**
     * Every tap that opens an app comes through here — home, dock, drawer, folders and the
     * options menu — so a locked app asks for its password in exactly one place.
     */
    private void launch(final AppEntry entry, boolean alreadyUnlocked) {
        if (entry == null) {
            return;
        }
        if (!alreadyUnlocked && prefs.locked(entry.pkg)) {
            askPassword(getString(R.string.lock_title_app, entry.label), R.string.lock_body,
                    new Runnable() {
                        @Override
                        public void run() {
                            launch(entry, true);
                        }
                    }, true);
            return;
        }
        prefs.touchApp(entry.pkg);
        // The notepad is the one app that lives inside this APK: start it exactly the
        // way the Settings shortcut does, so nothing about task handling can interfere.
        if (entry.component != null
                && NotesActivity.class.getName().equals(entry.component.getClassName())) {
            openNotepad();
            if (drawerOpen) {
                closeDrawer();
            }
            return;
        }
        if (entry.component != null
                && getPackageName().equals(entry.component.getPackageName())
                && MainActivity.class.getName().equals(entry.component.getClassName())) {
            // Tapping Epic's own tile opens its options instead of doing nothing.
            if (drawerOpen) {
                closeDrawer();
            }
            if (prefs.setupDone()) {
                handler.postDelayed(optionsSheet, 220L);
            }
            return;
        }
        try {
            Intent intent;
            boolean ownScreen = entry.component != null
                    && getPackageName().equals(entry.component.getPackageName());
            if (ownScreen) {
                // Notepad and any other screen inside this APK: start it plainly. A
                // launcher-style intent with RESET_TASK_IF_NEEDED would reset the task
                // and drop the user back on the home screen instead of opening it.
                intent = new Intent().setComponent(entry.component);
            } else {
                intent = new Intent(Intent.ACTION_MAIN);
                intent.addCategory(Intent.CATEGORY_LAUNCHER);
                intent.setComponent(entry.component);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            }
            startActivity(intent);
            if (drawerOpen) {
                closeDrawer();
            }
            return;
        } catch (Throwable ignored) {
            // try the package launch intent below
        }
        try {
            Intent fallback = getPackageManager().getLaunchIntentForPackage(entry.pkg);
            if (fallback != null) {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(fallback);
                if (drawerOpen) {
                    closeDrawer();
                }
                return;
            }
        } catch (Throwable ignored) {
            // reported below
        }
        Toast.makeText(this, getString(R.string.could_not_open, entry.label), Toast.LENGTH_SHORT).show();
    }

    // --------------------------------------------------------------- clock

    private void updateClock() {
        Date now = new Date();
        boolean use24 = prefs.clock24();
        String timeText = (use24 ? format24 : format12).format(now);
        if (!timeText.contentEquals(clockView.getText())) {
            clockView.setText(timeText);
            Fx.tick(clockView);
        }
        clockSuffix.setText(use24 ? "" : formatAmPm.format(now));
        clockSuffix.setVisibility(use24 ? View.GONE : View.VISIBLE);

        String dateText = formatDate.format(now);
        if (!dateText.contentEquals(dateView.getText())) {
            dateView.setText(dateText);
            Fx.tick(dateView);
        }

        int hour;
        try {
            hour = Integer.parseInt(formatHour.format(now));
        } catch (Throwable t) {
            hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        }
        String greeting;
        if (hour < 5) {
            greeting = getString(R.string.greeting_night);
        } else if (hour < 12) {
            greeting = getString(R.string.greeting_morning);
        } else if (hour < 17) {
            greeting = getString(R.string.greeting_afternoon);
        } else if (hour < 22) {
            greeting = getString(R.string.greeting_evening);
        } else {
            greeting = getString(R.string.greeting_late);
        }
        if (!greeting.contentEquals(greetView.getText())) {
            greetView.setText(greeting);
        }
    }

    private void updateBattery() {
        if (batteryChip == null) {
            return;
        }
        if (!prefs.showBattery() || batteryPct < 0) {
            batteryChip.setVisibility(View.GONE);
            return;
        }
        Fx.reveal(batteryChip);
        batteryChip.setText(batteryCharging ? batteryPct + "% \u26A1" : batteryPct + "%");
    }

    // -------------------------------------------------------------- drawer

    private void openDrawer(boolean focusSearch) {
        if (drawerOpen) {
            if (focusSearch) {
                drawerSearch.requestFocus();
                showKeyboard();
            }
            return;
        }
        drawerOpen = true;
        refreshDrawer();
        adapter.animateIn();

        int travel = drawerPanel.getHeight() > 0 ? drawerPanel.getHeight() : Ui.dp(this, 800);
        drawerPanel.setVisibility(View.VISIBLE);
        drawerPanel.setTranslationY(travel);
        drawerPanel.animate().translationY(0f).setDuration(240)
                .setInterpolator(new DecelerateInterpolator()).start();

        drawerScrim.setVisibility(View.VISIBLE);
        drawerScrim.setAlpha(0f);
        drawerScrim.animate().alpha(1f).setDuration(240).start();

        if (focusSearch) {
            drawerSearch.requestFocus();
            showKeyboard();
        }
    }

    private void closeDrawer() {
        if (!drawerOpen) {
            return;
        }
        drawerOpen = false;
        // The unlock lasts for this drawer only: once it closes, the apps are out of sight
        // again until the PIN is typed once more.
        hiddenRevealed = false;
        drawerFilter = FILTER_APPS;
        hideKeyboard();
        drawerSearch.setText("");

        drawerPanel.animate().translationY(drawerPanel.getHeight())
                .setDuration(200).setInterpolator(new AccelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        drawerPanel.setVisibility(View.GONE);
                    }
                }).start();
        drawerScrim.animate().alpha(0f).setDuration(200)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        drawerScrim.setVisibility(View.GONE);
                    }
                }).start();
    }

    /** Switches the drawer between its app, locked and hidden lists. */
    private void setDrawerFilter(int filter) {
        if (drawerFilter == filter) {
            return;
        }
        drawerFilter = filter;
        refreshDrawer();
    }

    /**
     * Hidden apps stay out of the drawer until the launcher PIN is typed. The unlock lasts
     * for the drawer that asked for it, so closing the drawer hides them again.
     */
    private void showHiddenFilter() {
        hiddenRevealed = true;
        drawerFilter = FILTER_HIDDEN;
        refreshDrawer();
    }

    private void requestHiddenFilter() {
        if (hiddenRevealed || !prefs.hasLockPassword()) {
            showHiddenFilter();
            return;
        }
        askPassword(getString(R.string.lock_title_hidden), R.string.lock_body_hidden,
                new Runnable() {
                    @Override
                    public void run() {
                        showHiddenFilter();
                    }
                }, false);
    }

    private void toggleHiddenApps() {
        if (hiddenRevealed) {
            hiddenRevealed = false;
            drawerFilter = FILTER_APPS;
            refreshDrawer();
            return;
        }
        requestHiddenFilter();
    }

    private void refreshDrawer() {
        if (adapter == null) {
            return;
        }
        if (appsGrid.getAdapter() == null) {
            appsGrid.setAdapter(adapter);
        }
        pal = Palette.of(prefs.accentColor(), prefs.light());
        styleDrawerFilters();

        String query = drawerSearch.getText().toString().trim();
        List<AppEntry> visible = drawerItems(query);
        adapter.setItems(visible);

        int count = visible.size();
        if (drawerFilter == FILTER_LOCKED) {
            drawerCount.setText(getString(R.string.app_count_locked, count));
        } else if (drawerFilter == FILTER_HIDDEN) {
            drawerCount.setText(getString(R.string.app_count_revealed, count));
        } else if (count == 1) {
            drawerCount.setText(getString(R.string.app_count_one));
        } else {
            drawerCount.setText(getString(R.string.app_count_many, count));
        }
        boolean empty = count == 0;
        appsGrid.setVisibility(empty ? View.GONE : View.VISIBLE);
        drawerEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            if (!query.isEmpty()) {
                drawerEmpty.setText(getString(R.string.no_match, query));
            } else if (drawerFilter == FILTER_LOCKED) {
                drawerEmpty.setText(getString(R.string.no_locked_apps));
            } else if (drawerFilter == FILTER_HIDDEN) {
                drawerEmpty.setText(getString(R.string.no_hidden_apps));
            } else {
                drawerEmpty.setText(getString(R.string.no_apps));
            }
        }
        adapter.setStyle(pal, prefs.tileShape());
        adapter.setLockedApps(prefs.lockedApps());
    }

    /** Paints the filter row and marks which of the three lists is on screen. */
    private void styleDrawerFilters() {
        if (drawerFilters == null) {
            return;
        }
        TextView[] chips = {filterApps, filterLocked, filterHidden};
        int[] filters = {FILTER_APPS, FILTER_LOCKED, FILTER_HIDDEN};
        for (int i = 0; i < chips.length; i++) {
            boolean selected = drawerFilter == filters[i];
            chips[i].setTextColor(selected ? pal.onAccent : pal.textDim);
            chips[i].setBackground(Ui.ripple(selected ? pal.accent : pal.card,
                    Ui.dp(this, 14), pal.ripple));
        }
    }

    /**
     * The drawer contents: hidden apps are dropped, and a search ranks what is left so
     * the app you meant is the first one in the grid instead of wherever the alphabet
     * puts it.
     */
    private List<AppEntry> drawerItems(String query) {
        final boolean wantHidden = drawerFilter == FILTER_HIDDEN;
        final boolean wantLocked = drawerFilter == FILTER_LOCKED;
        List<AppEntry> inFilter = new ArrayList<>();

        for (AppEntry entry : repo.all()) {
            boolean hidden = prefs.hidden(entry.pkg);
            if (wantHidden) {
                if (!hidden) {
                    continue;
                }
            } else if (hidden) {
                // Hidden apps only ever turn up in their own list, behind the PIN.
                continue;
            } else if (wantLocked && !prefs.locked(entry.pkg)) {
                continue;
            }
            inFilter.add(entry);
        }

        if (query.isEmpty()) {
            if (drawerFilter == FILTER_APPS && prefs.drawerSort() == 1) {
                sortByRecent(inFilter);
            }
            return inFilter;
        }

        String needle = query.toLowerCase(Locale.getDefault());
        final Map<String, Integer> rank = new HashMap<>();
        List<AppEntry> visible = new ArrayList<>();
        for (AppEntry entry : inFilter) {
            int score = matchRank(entry, needle);
            if (score < 0) {
                continue;
            }
            rank.put(entry.pkg, score);
            visible.add(entry);
        }
        Collections.sort(visible, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                Integer left = rank.get(a.pkg);
                Integer right = rank.get(b.pkg);
                int la = left == null ? Integer.MAX_VALUE : left;
                int rb = right == null ? Integer.MAX_VALUE : right;
                if (la != rb) {
                    return la < rb ? -1 : 1;
                }
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return visible;
    }

    /** Most recently opened first; apps never opened keep their alphabetical order. */
    private void sortByRecent(List<AppEntry> list) {
        Collections.sort(list, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                long left = prefs.appUsedAt(a.pkg);
                long right = prefs.appUsedAt(b.pkg);
                if (left != right) {
                    return left > right ? -1 : 1;
                }
                return a.label.compareToIgnoreCase(b.label);
            }
        });
    }

    /** How well an app matches a query; lower is better, -1 means it does not match. */
    static int matchRank(AppEntry entry, String needle) {
        return SearchRank.rank(entry.label, entry.pkg, needle);
    }

    private void showKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(drawerSearch, InputMethodManager.SHOW_IMPLICIT);
            }
        } catch (Throwable ignored) {
            // keyboard is optional
        }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(drawerSearch.getWindowToken(), 0);
            }
        } catch (Throwable ignored) {
            // keyboard is optional
        }
    }

    /** Enter asks where to search, instead of throwing the query straight at a browser. */
    private void showSearchOptions(final String query) {
        hideKeyboard();
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = sheetBox();

        TextView header = new TextView(this);
        header.setText(getString(R.string.search_options_title, query));
        header.setTextSize(14f);
        header.setTextColor(pal.textDim);
        header.setSingleLine(true);
        header.setEllipsize(TextUtils.TruncateAt.END);
        header.setPadding(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 16), Ui.dp(this, 2));
        box.addView(header);

        addSheetRow(box, getString(R.string.search_here), true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                openWebSearch(query);
            }
        });
        addSheetRow(box, hasChrome() ? getString(R.string.search_on_chrome)
                : getString(R.string.search_in_browser), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                openInChrome(query);
            }
        });
        addSheetRow(box, getString(R.string.action_cancel), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        showSheet(dialog, box, false);
    }

    // -------------------------------------------------------------- updates

    /** What the strip under the top row is saying; also kept in prefs across restarts. */
    private static final int UPDATE_IDLE = 0;
    private static final int UPDATE_DOWNLOADING = 1;
    private static final int UPDATE_READY = 2;
    private static final int UPDATE_PERMISSION = 3;
    private static final int UPDATE_FAILED = 4;

    /** Reads the built-in feed; a manual check ignores the throttle and the switch. */
    private void checkForUpdates(final boolean manual) {
        if (updateChecking) {
            if (manual) {
                Toast.makeText(this, R.string.update_checking, Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (!manual) {
            if (!prefs.updateChecks()) {
                return;
            }
            if (System.currentTimeMillis() - prefs.lastUpdateCheck() < UPDATE_CHECK_INTERVAL) {
                return;
            }
        }
        String feed = prefs.updateFeed();
        if (TextUtils.isEmpty(feed)) {
            if (manual) {
                Toast.makeText(this, R.string.update_failed, Toast.LENGTH_SHORT).show();
            }
            return;
        }
        updateChecking = true;
        if (manual) {
            Toast.makeText(this, R.string.update_checking, Toast.LENGTH_SHORT).show();
        }
        UpdateChecker.check(feed, new UpdateChecker.Callback() {
            @Override
            public void onResult(final UpdateChecker.Info info, final String error) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        updateChecking = false;
                        if (info == null) {
                            // A failed check is not a completed one: retry soon instead of
                            // staying quiet for the whole interval.
                            prefs.setLastUpdateCheck(System.currentTimeMillis()
                                    - UPDATE_CHECK_INTERVAL + UPDATE_RETRY_INTERVAL);
                            if (manual) {
                                if (TextUtils.isEmpty(error)) {
                                    Toast.makeText(MainActivity.this, R.string.update_failed,
                                            Toast.LENGTH_SHORT).show();
                                } else {
                                    Toast.makeText(MainActivity.this,
                                            getString(R.string.update_failed_detail, error),
                                            Toast.LENGTH_LONG).show();
                                }
                            }
                            return;
                        }
                        prefs.setLastUpdateCheck(System.currentTimeMillis());
                        if (info.versionCode <= currentVersionCode()) {
                            if (manual) {
                                Toast.makeText(MainActivity.this, R.string.update_up_to_date,
                                        Toast.LENGTH_SHORT).show();
                            }
                            return;
                        }
                        if (prefs.updateStage() != UPDATE_IDLE
                                && prefs.updateVersionCode() >= info.versionCode) {
                            // Already downloading, ready or failed for this very version.
                            refreshUpdateStatus();
                            if (manual) {
                                showUpdateStatusSheet();
                            }
                            return;
                        }
                        if (!manual && info.versionCode == prefs.skippedUpdate()) {
                            return;
                        }
                        // No "download?" prompt: a newer build fetches itself and the
                        // strip reports the progress. The install confirmation is Android's.
                        startUpdateDownload(info);
                    }
                });
            }
        });
    }

    /** Fetches the APK in the background; the download finishing opens the installer. */
    private void startUpdateDownload(final UpdateChecker.Info info) {
        prefs.setUpdateVersionCode(info.versionCode);
        prefs.setUpdateVersionName(info.versionName);
        prefs.setUpdateApkUrl(info.url);
        updatePct = -1;
        if (TextUtils.isEmpty(info.url)) {
            markUpdateFailed();
            return;
        }
        DownloadManager manager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        if (manager != null) {
            try {
                String name = "EpicOS-" + (TextUtils.isEmpty(info.versionName)
                        ? String.valueOf(info.versionCode) : info.versionName) + ".apk";
                DownloadManager.Request request = new DownloadManager.Request(Uri.parse(info.url));
                request.setTitle(name);
                request.setDescription(getString(R.string.update_downloading));
                request.setMimeType("application/vnd.android.package-archive");
                request.setNotificationVisibility(
                        DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                request.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, name);
                long id = manager.enqueue(request);
                prefs.setPendingDownload(id);
                prefs.setUpdateStage(UPDATE_DOWNLOADING);
                refreshUpdateStatus();
                startUpdatePoll();
                return;
            } catch (Throwable ignored) {
                // no usable download service: fall through to the manual route
            }
        }
        markUpdateFailed();
    }

    /** Polls the download so the strip can show a live percentage. */
    private final Runnable updatePoll = new Runnable() {
        @Override
        public void run() {
            if (prefs.updateStage() != UPDATE_DOWNLOADING) {
                return;
            }
            long id = prefs.pendingDownload();
            DownloadManager manager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            if (id < 0 || manager == null) {
                return;
            }
            Cursor cursor = null;
            try {
                cursor = manager.query(new DownloadManager.Query().setFilterById(id));
                if (cursor != null && cursor.moveToFirst()) {
                    int status = cursor.getInt(
                            cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    long soFar = cursor.getLong(cursor.getColumnIndexOrThrow(
                            DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                    long total = cursor.getLong(cursor.getColumnIndexOrThrow(
                            DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                    if (total > 0) {
                        updatePct = (int) Math.max(0L, Math.min(100L, soFar * 100L / total));
                    }
                    if (status == DownloadManager.STATUS_FAILED) {
                        markUpdateFailed();
                        return;
                    }
                    if (status == DownloadManager.STATUS_SUCCESSFUL) {
                        markUpdateReady(id);
                        return;
                    }
                }
            } catch (Throwable ignored) {
                // keep the last percentage; the next tick may work
            } finally {
                if (cursor != null) {
                    try {
                        cursor.close();
                    } catch (Throwable ignored) {
                        // best effort
                    }
                }
            }
            refreshUpdateStatus();
            handler.removeCallbacks(this);
            handler.postDelayed(this, 700L);
        }
    };

    private void startUpdatePoll() {
        handler.removeCallbacks(updatePoll);
        handler.post(updatePoll);
    }

    /**
     * A finished download is parked, never opened by itself: the strip turns into "ready to
     * install" and nothing is brought to the front, so an update can never pull the user out
     * of another app (or out of this one) to show the installer.
     */
    private void markUpdateReady(long id) {
        handler.removeCallbacks(updatePoll);
        prefs.setPendingDownload(id);
        updatePct = 100;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !getPackageManager().canRequestPackageInstalls()) {
            // Android still wants Epic trusted as an installer; the strip offers that tap.
            prefs.setUpdateStage(UPDATE_PERMISSION);
        } else {
            prefs.setUpdateStage(UPDATE_READY);
        }
        refreshUpdateStatus();
    }

    /**
     * Hands the finished APK to the system installer. Only ever called from a tap on the
     * update strip, never on its own.
     */
    private void installDownloadedUpdate(long id) {
        DownloadManager manager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        if (manager == null) {
            markUpdateFailed();
            return;
        }
        Uri apk = null;
        try {
            apk = manager.getUriForDownloadedFile(id);
        } catch (Throwable ignored) {
            apk = null;
        }
        if (apk == null) {
            markUpdateFailed();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !getPackageManager().canRequestPackageInstalls()) {
            // Android 8+ asks the user to trust Epic as an installer once. Keep the
            // download so onResume can install it as soon as the switch is on.
            prefs.setPendingDownload(id);
            prefs.setUpdateStage(UPDATE_PERMISSION);
            refreshUpdateStatus();
            Toast.makeText(this, R.string.update_allow_install, Toast.LENGTH_LONG).show();
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName())));
            } catch (Throwable ignored) {
                // the download notification still opens the APK by hand
            }
            return;
        }
        prefs.setPendingDownload(id);
        prefs.setUpdateStage(UPDATE_READY);
        refreshUpdateStatus();
        try {
            Intent install = new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(apk, "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(install);
        } catch (Throwable t) {
            markUpdateFailed();
        }
    }

    /** Something went wrong: the strip turns into the manual install offer. */
    private void markUpdateFailed() {
        handler.removeCallbacks(updatePoll);
        prefs.setUpdateStage(UPDATE_FAILED);
        prefs.setPendingDownload(-1L);
        updatePct = -1;
        refreshUpdateStatus();
    }

    private void clearUpdateStatus() {
        handler.removeCallbacks(updatePoll);
        prefs.setUpdateStage(UPDATE_IDLE);
        prefs.setPendingDownload(-1L);
        updatePct = -1;
        refreshUpdateStatus();
    }

    /** Picks a download back up when home comes back after the receiver was gone. */
    private void checkDownloadedUpdate() {
        if (prefs.updateStage() == UPDATE_IDLE) {
            return;
        }
        long id = prefs.pendingDownload();
        DownloadManager manager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        if (id < 0 || manager == null) {
            return;
        }
        Cursor cursor = null;
        try {
            cursor = manager.query(new DownloadManager.Query().setFilterById(id));
            if (cursor == null || !cursor.moveToFirst()) {
                return;
            }
            int status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                markUpdateReady(id);
            } else if (status == DownloadManager.STATUS_FAILED) {
                markUpdateFailed();
            } else if (prefs.updateStage() == UPDATE_DOWNLOADING) {
                startUpdatePoll();
            }
        } catch (Throwable ignored) {
            // leave the download alone
        } finally {
            if (cursor != null) {
                try {
                    cursor.close();
                } catch (Throwable ignored) {
                    // best effort
                }
            }
        }
    }

    /** Also used as a retry: starts the stored update all over again. */
    private void retryUpdateDownload() {
        String url = prefs.updateApkUrl();
        if (TextUtils.isEmpty(url)) {
            Toast.makeText(this, R.string.update_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        startUpdateDownload(new UpdateChecker.Info(prefs.updateVersionCode(),
                prefs.updateVersionName(), url, ""));
    }

    /** The fallback the strip offers when the automatic route did not work. */
    private void openManualInstall() {
        String url = prefs.updateApkUrl();
        if (TextUtils.isEmpty(url)) {
            Toast.makeText(this, R.string.update_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            Toast.makeText(this, R.string.update_manual_opened, Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, R.string.no_browser, Toast.LENGTH_SHORT).show();
        }
    }

    private void cancelUpdateDownload() {
        long id = prefs.pendingDownload();
        if (id >= 0) {
            try {
                DownloadManager manager =
                        (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                if (manager != null) {
                    manager.remove(id);
                }
            } catch (Throwable ignored) {
                // the download may already be gone
            }
        }
        clearUpdateStatus();
        Toast.makeText(this, R.string.update_download_cancelled, Toast.LENGTH_SHORT).show();
    }

    /** Paints the strip that says what the update is doing right now. */
    private void refreshUpdateStatus() {
        if (updateStatusBar == null || updateStatusText == null || updateStatusAction == null) {
            return;
        }
        int stage = prefs.updateStage();
        if (stage != UPDATE_IDLE && prefs.updateVersionCode() <= currentVersionCode()) {
            // This build already landed; forget the status so it cannot linger.
            prefs.setUpdateStage(UPDATE_IDLE);
            prefs.setPendingDownload(-1L);
            stage = UPDATE_IDLE;
        }
        if (stage == UPDATE_IDLE) {
            updateStatusBar.setVisibility(View.GONE);
            return;
        }
        String text;
        String action;
        boolean failed = false;
        switch (stage) {
            case UPDATE_DOWNLOADING:
                text = updatePct >= 0
                        ? getString(R.string.update_status_downloading, updatePct)
                        : getString(R.string.update_status_starting);
                action = getString(R.string.action_details);
                break;
            case UPDATE_READY:
                text = getString(R.string.update_status_ready, prefs.updateVersionName());
                action = getString(R.string.update_status_install);
                break;
            case UPDATE_PERMISSION:
                text = getString(R.string.update_status_permission);
                action = getString(R.string.update_status_allow);
                break;
            default:
                text = getString(R.string.update_status_failed);
                action = getString(R.string.update_status_manual);
                failed = true;
                break;
        }
        Fx.reveal(updateStatusBar);
        updateStatusBar.setBackground(Ui.ripple(pal.card, Ui.dp(this, 16), pal.ripple));
        updateStatusText.setText(text);
        updateStatusText.setTextColor(failed ? pal.textDim : pal.text);
        updateStatusAction.setText(action);
        updateStatusAction.setTextColor(pal.onAccent);
        updateStatusAction.setBackground(Ui.ripple(pal.accent, Ui.dp(this, 12), pal.ripple));
    }

    /** Tapped strip: what is happening, and the next step (install, retry, manual). */
    private void showUpdateStatusSheet() {
        final int stage = prefs.updateStage();
        if (stage == UPDATE_IDLE) {
            return;
        }
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = sheetBox();

        TextView title = new TextView(this);
        String version = prefs.updateVersionName();
        title.setText(TextUtils.isEmpty(version)
                ? getString(R.string.update_available_title)
                : getString(R.string.update_status_title, version));
        title.setTextSize(21f);
        title.setTextColor(pal.text);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        box.addView(title);

        TextView body = new TextView(this);
        if (stage == UPDATE_FAILED) {
            body.setText(R.string.update_manual_body);
        } else if (stage == UPDATE_PERMISSION) {
            body.setText(R.string.update_allow_install);
        } else if (stage == UPDATE_READY) {
            body.setText(R.string.update_install_body);
        } else if (updatePct >= 0) {
            body.setText(getString(R.string.update_status_downloading, updatePct));
        } else {
            body.setText(R.string.update_downloading);
        }
        body.setTextSize(13.5f);
        body.setTextColor(pal.textDim);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyParams.topMargin = Ui.dp(this, 6);
        box.addView(body, bodyParams);

        if (!TextUtils.isEmpty(version)) {
            TextView current = new TextView(this);
            current.setText(getString(R.string.update_current, currentVersionName()));
            current.setTextSize(12f);
            current.setTextColor(pal.textFaint);
            LinearLayout.LayoutParams currentParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            currentParams.topMargin = Ui.dp(this, 2);
            box.addView(current, currentParams);
        }

        if (stage == UPDATE_READY || stage == UPDATE_PERMISSION) {
            addSheetRow(box, getString(R.string.action_install_now), true,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            installDownloadedUpdate(prefs.pendingDownload());
                        }
                    });
        }
        if (stage == UPDATE_PERMISSION) {
            addSheetRow(box, getString(R.string.update_status_allow), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            try {
                                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:" + getPackageName())));
                            } catch (Throwable ignored) {
                                Toast.makeText(MainActivity.this, R.string.update_allow_install,
                                        Toast.LENGTH_LONG).show();
                            }
                        }
                    });
        }
        if (stage == UPDATE_DOWNLOADING) {
            addSheetRow(box, getString(R.string.action_cancel_download), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            cancelUpdateDownload();
                        }
                    });
        }
        if (stage == UPDATE_FAILED) {
            if (!TextUtils.isEmpty(prefs.updateApkUrl())) {
                addSheetRow(box, getString(R.string.action_install_manually), true,
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                dialog.dismiss();
                                openManualInstall();
                            }
                        });
            }
            addSheetRow(box, getString(R.string.action_retry_download), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            retryUpdateDownload();
                        }
                    });
            addSheetRow(box, getString(R.string.action_skip_version), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            prefs.setSkippedUpdate(prefs.updateVersionCode());
                            clearUpdateStatus();
                        }
                    });
        }
        addSheetRow(box, getString(R.string.close), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        showSheet(dialog, box, false);
    }

    private int currentVersionCode() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
        } catch (Throwable t) {
            return 0;
        }
    }

    private String currentVersionName() {
        try {
            String name = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return name == null ? "" : name;
        } catch (Throwable t) {
            return "";
        }
    }

    private void openNotepad() {
        try {
            startActivity(new Intent(this, NotesActivity.class));
        } catch (Throwable t) {
            Toast.makeText(this, R.string.could_not_open_notepad, Toast.LENGTH_SHORT).show();
        }
    }

    private boolean hasChrome() {
        try {
            Intent probe = new Intent(Intent.ACTION_VIEW, Uri.parse("https://duckduckgo.com"));
            probe.setPackage(CHROME_PACKAGE);
            return !getPackageManager().queryIntentActivities(probe, 0).isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    private void openInChrome(String query) {
        hideKeyboard();
        if (drawerOpen) {
            closeDrawer();
        }
        String url = "https://duckduckgo.com/?q=" + Uri.encode(query);
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.setPackage(CHROME_PACKAGE);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            return;
        } catch (Throwable ignored) {
            // Fall through to whichever browser the system has.
        }
        try {
            Intent external = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            external.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(external);
        } catch (Throwable ignored) {
            Toast.makeText(this, R.string.no_browser, Toast.LENGTH_SHORT).show();
        }
    }

    private void openWebSearch(String query) {
        hideKeyboard();
        if (drawerOpen) {
            closeDrawer();
        }
        try {
            Intent intent = new Intent(this, WebActivity.class);
            intent.putExtra(WebActivity.EXTRA_QUERY, query);
            startActivity(intent);
        } catch (Throwable t) {
            try {
                Intent external = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://duckduckgo.com/?q=" + Uri.encode(query)));
                external.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(external);
            } catch (Throwable ignored) {
                Toast.makeText(this, R.string.no_browser, Toast.LENGTH_SHORT).show();
            }
        }
    }

    // ------------------------------------------------------------- dialogs

    private void showAppMenu(final AppEntry entry, final int where, final int slotIndex) {
        showAppMenu(entry, where, slotIndex, null);
    }

    private void showAppMenu(final AppEntry entry, final int where, final int slotIndex,
                             final AppRepo.Folder folder) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = sheetBox();
        addSheetHeader(box, entry);

        addSheetRow(box, getString(R.string.action_open), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                launch(entry);
            }
        });
        // The built-in notepad has no package behind it, so Android's app-info screen
        // cannot open for it; hide the row instead of offering a dead action.
        if (!AppRepo.NOTEPAD_PKG.equals(entry.pkg)) {
            addSheetRow(box, getString(R.string.action_app_info), false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    openAppInfo(entry);
                }
            });
        }
        if (!repo.isBuiltIn(entry.pkg)) {
            addSheetRow(box, getString(R.string.action_uninstall), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            confirmUninstall(entry);
                        }
                    });
        }
        // Epic's own tiles (the notepad and Epic OS itself) keep their name and icon:
        // they are part of the launcher, not user apps.
        if (!repo.isBuiltIn(entry.pkg)) {
            addSheetRow(box, getString(R.string.action_rename), false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    showRenameDialog(entry);
                }
            });
            addSheetRow(box, getString(R.string.action_change_icon), false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    pickIcon(entry);
                }
            });
        }
        // Name and icon are separate overrides, so they get separate undo rows: you can
        // keep your icon and go back to the real name, or the other way round.
        if (!repo.isBuiltIn(entry.pkg)) {
            if (!TextUtils.isEmpty(prefs.customLabel(entry.pkg))) {
                addSheetRow(box, getString(R.string.action_reset_name), false, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        resetCustomName(entry);
                    }
                });
            }
            if (!TextUtils.isEmpty(prefs.customIcon(entry.pkg))) {
                addSheetRow(box, getString(R.string.action_reset_icon), false, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        resetCustomIcon(entry);
                    }
                });
            }
        }

        final boolean hiddenApp = prefs.hidden(entry.pkg);
        addSheetRow(box, getString(hiddenApp ? R.string.action_unhide_app : R.string.action_hide_app),
                false, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        prefs.setHidden(entry.pkg, !hiddenApp);
                        refreshDrawer();
                        Toast.makeText(MainActivity.this,
                                hiddenApp ? R.string.app_unhidden : R.string.app_hidden,
                                Toast.LENGTH_SHORT).show();
                    }
                });

        // Epic's own tile opens this panel, so it cannot be locked behind itself.
        if (!getPackageName().equals(entry.pkg)) {
            final boolean lockedApp = prefs.locked(entry.pkg);
            addSheetRow(box,
                    getString(lockedApp ? R.string.action_unlock_app : R.string.action_lock_app),
                    false, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            if (lockedApp) {
                                prefs.setLocked(entry.pkg, false);
                                refreshLockedTiles();
                                Toast.makeText(MainActivity.this,
                                        getString(R.string.app_unlocked, entry.label),
                                        Toast.LENGTH_SHORT).show();
                                return;
                            }
                            requirePassword(new Runnable() {
                                @Override
                                public void run() {
                                    prefs.setLocked(entry.pkg, true);
                                    refreshLockedTiles();
                                    Toast.makeText(MainActivity.this,
                                            getString(R.string.app_locked, entry.label),
                                            Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                    });
        }

        if (where == WHERE_HOME) {
            addSheetRow(box, getString(R.string.action_put_in_folder), false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    showFolderPicker(entry, slotIndex);
                }
            });
            addSheetRow(box, getString(R.string.action_remove_home), false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    repo.removeFromHome(entry);
                    repo.saveLayout(prefs);
                    rebuildHome();
                }
            });
            addPageRows(box, dialog, currentPage, slotIndex);
        } else if (where == WHERE_FOLDER) {
            addSheetRow(box, getString(R.string.action_remove_from_folder), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            if (folder == null) {
                                return;
                            }
                            repo.removeFromFolder(folder, entry);
                            repo.saveLayout(prefs);
                            rebuildHome();
                            if (folderRefresh != null) {
                                folderRefresh.run();
                            }
                        }
                    });
        } else {
            addSheetRow(box, getString(R.string.action_add_home), false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    int before = repo.pages().size();
                    int page = repo.addToHome(entry);
                    if (page < 0) {
                        return;
                    }
                    repo.saveLayout(prefs);
                    currentPage = page;
                    prefs.setHomePage(page);
                    rebuildHome();
                    boolean created = repo.pages().size() > before;
                    Toast.makeText(MainActivity.this,
                            created ? R.string.added_to_new_page : R.string.added_to_home,
                            Toast.LENGTH_SHORT).show();
                }
            });
        }

        if (where == WHERE_DOCK) {
            addSheetRow(box, getString(R.string.action_remove_dock), false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    repo.removeFromDock(entry);
                    repo.saveLayout(prefs);
                    rebuildDock();
                }
            });
        } else if (where == WHERE_DRAWER) {
            addSheetRow(box, getString(R.string.action_add_dock), false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    if (!repo.addToDock(entry)) {
                        Toast.makeText(MainActivity.this, R.string.dock_full, Toast.LENGTH_SHORT).show();
                    } else {
                        repo.saveLayout(prefs);
                        rebuildDock();
                    }
                }
            });
        }

        showSheet(dialog, box, false);
    }

    /**
     * Asks before a destructive row runs. Used by the two reset rows in Settings so a
     * slipped thumb cannot wipe the layout or every custom name and icon.
     */
    private void confirmAction(int titleRes, int bodyRes, final Runnable onConfirm) {
        confirmAction(getString(titleRes), getString(bodyRes),
                getString(R.string.action_reset_confirm), onConfirm);
    }

    private void confirmAction(CharSequence titleText, CharSequence bodyText,
                               CharSequence confirmText, final Runnable onConfirm) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox();

        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextSize(19f);
        title.setTextColor(pal.text);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        box.addView(title);

        TextView body = new TextView(this);
        body.setText(bodyText);
        body.setTextSize(14f);
        body.setTextColor(pal.textDim);
        body.setLineSpacing(Ui.dp(this, 2), 1f);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyParams.topMargin = Ui.dp(this, 8);
        box.addView(body, bodyParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = Ui.dp(this, 16);

        TextView cancel = dialogButton(getString(R.string.action_cancel), false);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        TextView confirm = dialogButton(confirmText.toString(), true);
        confirm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                if (onConfirm != null) {
                    onConfirm.run();
                }
            }
        });

        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cancelParams.rightMargin = Ui.dp(this, 8);
        actions.addView(cancel, cancelParams);
        actions.addView(confirm, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(actions, actionsParams);

        showSheet(dialog, box, false);
    }

    /**
     * One row per home screen, so a tile can be sent to any page without a drag. The gesture is
     * a shortcut; this always works, in both directions.
     */
    private void addPageRows(LinearLayout box, final Dialog dialog, final int page,
                            final int slot) {
        final List<AppRepo.Page> pages = repo.pages();
        if (pages.size() < 2 || page < 0 || slot < 0) {
            return;
        }
        addSectionLabel(box, getString(R.string.action_move_to_page));
        for (int i = 0; i < pages.size(); i++) {
            if (i == page) {
                continue;
            }
            final int target = i;
            addSheetRow(box, getString(R.string.page_number, i + 1), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            repo.moveToPage(page, slot, target);
                            repo.saveLayout(prefs);
                            int landed = Math.min(target, repo.pages().size() - 1);
                            currentPage = landed;
                            prefs.setHomePage(landed);
                            rebuildHome();
                            rebuildDock();
                            Fx.reform(favoritesGrid);
                            Toast.makeText(MainActivity.this,
                                    getString(R.string.moved_to_page, landed + 1),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
        }
    }

    /** Uninstalling asks Android first; the package manager owns the final confirmation. */
    private void confirmUninstall(final AppEntry entry) {
        confirmAction(getString(R.string.uninstall_title, entry.label),
                getString(R.string.uninstall_body), getString(R.string.action_uninstall),
                new Runnable() {
                    @Override
                    public void run() {
                        try {
                            Intent intent = new Intent(Intent.ACTION_DELETE,
                                    Uri.parse("package:" + entry.pkg));
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(intent);
                        } catch (Throwable t) {
                            openAppInfo(entry);
                        }
                    }
                });
    }

    /** The quick panel shown when the app is opened on purpose once setup is done. */
    /**
     * The panel behind the launcher's own tile, as a whole screen: identity, status chips,
     * four quick actions and the grouped lists, all on the launcher's own background.
     */
    private void showOptionsSheet() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        final boolean isDefault = isDefaultHome();

        LinearLayout screen = screenBox();

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);

        ImageView logo = new ImageView(this);
        try {
            logo.setImageDrawable(getPackageManager().getApplicationIcon(getPackageName()));
        } catch (Throwable ignored) {
            logo.setImageResource(R.mipmap.ic_launcher);
        }
        logo.setContentDescription(getString(R.string.app_name));
        bar.addView(logo, new LinearLayout.LayoutParams(Ui.dp(this, 54), Ui.dp(this, 54)));

        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextSize(24f);
        title.setTextColor(pal.text);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        names.addView(title);
        TextView version = new TextView(this);
        version.setText(R.string.settings_subtitle);
        version.setTextSize(11.5f);
        version.setTextColor(pal.textFaint);
        names.addView(version);
        LinearLayout.LayoutParams namesParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        namesParams.leftMargin = Ui.dp(this, 14);
        bar.addView(names, namesParams);
        bar.addView(closeButton(dialog), new LinearLayout.LayoutParams(Ui.dp(this, 38),
                Ui.dp(this, 38)));
        screen.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView body = new ScrollView(this);
        body.setVerticalScrollBarEnabled(false);
        body.setClipToPadding(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        // ---- status chips: is it the home app, how many apps, how many pages
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER_VERTICAL);
        chips.addView(statusChip(getString(isDefault ? R.string.options_status_default
                : R.string.options_status_not_default), isDefault));
        chips.addView(statusChip(getString(R.string.app_count_many, repo.all().size()), false));
        chips.addView(statusChip(getString(R.string.options_page_count, repo.pages().size()),
                false));
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setClipToPadding(false);
        chipScroll.addView(chips);
        LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipParams.topMargin = Ui.dp(this, 18);
        content.addView(chipScroll, chipParams);

        // ---- quick actions, two by two
        addSectionLabel(content, getString(R.string.options_quick));
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.addView(quickTile(R.drawable.ic_palette, getString(R.string.section_accent),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        showSettings(true);
                    }
                }), halfWidth(0));
        topRow.addView(quickTile(R.drawable.ic_wallpaper, getString(R.string.section_background),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        pickWallpaper();
                    }
                }), halfWidth(10));

        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.addView(quickTile(R.drawable.ic_language, getString(R.string.action_language),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        startActivity(new Intent(MainActivity.this, SetupActivity.class)
                                .putExtra(SetupActivity.EXTRA_STEP, SetupActivity.STEP_LANGUAGE));
                    }
                }), halfWidth(0));
        bottomRow.addView(quickTile(R.drawable.ic_sliders, getString(R.string.settings_title),
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        showSettings();
                    }
                }), halfWidth(10));

        LinearLayout tiles = new LinearLayout(this);
        tiles.setOrientation(LinearLayout.VERTICAL);
        tiles.addView(topRow);
        LinearLayout.LayoutParams bottomRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bottomRowParams.topMargin = Ui.dp(this, 10);
        tiles.addView(bottomRow, bottomRowParams);
        content.addView(tiles);

        // ---- grouped lists
        addSectionLabel(content, getString(R.string.section_home));
        if (!isDefault) {
            addSheetRow(content, getString(R.string.action_default_home), true,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            openHomeSettings();
                        }
                    });
        }
        addSheetRow(content, getString(R.string.setting_run_setup), false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        startActivity(new Intent(MainActivity.this, SetupActivity.class));
                    }
                });
        addSectionLabel(content, getString(R.string.section_tools));
        addSheetRow(content, getString(R.string.action_check_updates), false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        checkForUpdates(true);
                    }
                });
        addSheetRow(content, getString(R.string.action_open_notepad), false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        openNotepad();
                    }
                });

        body.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        screen.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView done = dialogButton(getString(R.string.close), true);
        done.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        LinearLayout.LayoutParams doneParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        doneParams.topMargin = Ui.dp(this, 10);
        screen.addView(done, doneParams);

        showFullScreen(dialog, screen, R.style.SheetAnimation);
    }

    /** A full-screen panel: the launcher's own gradient behind everything. */
    private LinearLayout screenBox() {
        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{pal.bgTop, pal.bgBottom}));
        screen.setPadding(Ui.dp(this, 22), Ui.dp(this, 10), Ui.dp(this, 22), Ui.dp(this, 14));
        return screen;
    }

    private LinearLayout screenHeader(String titleText, CharSequence subText, final Dialog dialog) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextSize(24f);
        title.setTextColor(pal.text);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        names.addView(title);
        if (subText != null) {
            TextView sub = new TextView(this);
            sub.setText(subText);
            sub.setTextSize(11.5f);
            sub.setTextColor(pal.textFaint);
            names.addView(sub);
        }
        bar.addView(names, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(closeButton(dialog), new LinearLayout.LayoutParams(Ui.dp(this, 38),
                Ui.dp(this, 38)));
        return bar;
    }

    private ImageButton closeButton(final Dialog dialog) {
        ImageButton close = new ImageButton(this);
        close.setImageResource(R.drawable.ic_close);
        close.setColorFilter(pal.textDim);
        close.setContentDescription(getString(R.string.close));
        close.setBackground(Ui.ripple(pal.card, Ui.dp(this, 19), pal.ripple));
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        return close;
    }

    /** Shows a panel edge to edge, painting the system bar areas with the panel itself. */
    private void showFullScreen(final Dialog dialog, View content, int windowAnimation) {
        dialog.setContentView(content);
        final Window window = dialog.getWindow();
        if (window == null) {
            dialog.show();
            return;
        }
        window.setBackgroundDrawable(new ColorDrawable(pal.bgTop));
        window.setGravity(Gravity.TOP | Gravity.START);
        window.setWindowAnimations(windowAnimation);
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT);

        View decor = window.getDecorView();
        int flags = decor.getSystemUiVisibility() | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (pal.light) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
        }
        decor.setSystemUiVisibility(flags);

        content.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View view, WindowInsets insets) {
                view.setPadding(Ui.dp(MainActivity.this, 22),
                        insets.getSystemWindowInsetTop() + Ui.dp(MainActivity.this, 10),
                        Ui.dp(MainActivity.this, 22),
                        insets.getSystemWindowInsetBottom() + Ui.dp(MainActivity.this, 14));
                return insets;
            }
        });
        dialog.show();
    }

    /** A small rounded chip used for the panel's status line. */
    private View statusChip(String text, boolean accent) {
        TextView chip = new TextView(this);
        chip.setText(text);
        chip.setTextSize(11.5f);
        chip.setSingleLine(true);
        chip.setTextColor(accent ? pal.onAccent : pal.textDim);
        chip.setPadding(Ui.dp(this, 11), Ui.dp(this, 6), Ui.dp(this, 11), Ui.dp(this, 6));
        chip.setBackground(Ui.round(accent ? pal.accent : pal.card, Ui.dp(this, 12)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.rightMargin = Ui.dp(this, 8);
        chip.setLayoutParams(params);
        return chip;
    }

    /** An icon over a label, for the panel's quick actions. */
    private View quickTile(int iconRes, String label, View.OnClickListener click) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setPadding(Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 15));
        tile.setBackground(Ui.ripple(pal.card, Ui.dp(this, 20), pal.ripple));

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(pal.accent);
        tile.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));

        TextView text = new TextView(this);
        text.setText(label);
        text.setTextSize(12.5f);
        text.setTextColor(pal.text);
        text.setSingleLine(true);
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textParams.topMargin = Ui.dp(this, 10);
        tile.addView(text, textParams);

        tile.setOnClickListener(click);
        return tile;
    }

    private LinearLayout.LayoutParams halfWidth(int leftMarginDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        params.leftMargin = Ui.dp(this, leftMarginDp);
        return params;
    }

    private void showSettings() {
        showSettings(false);
    }

    private void showSettings(final boolean openAccent) {
        final Dialog dialog = new Dialog(this);
        settingsDialog = dialog;
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout screen = screenBox();
        screen.addView(screenHeader(getString(R.string.settings_title),
                getString(R.string.settings_subtitle), dialog),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        addSectionLabel(box, getString(R.string.section_accent));
        box.addView(buildAccentSection(openAccent));

        addSectionLabel(box, getString(R.string.section_style));
        addSwitchRow(box, getString(R.string.setting_24h), prefs.clock24(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        prefs.setClock24(isChecked);
                        updateClock();
                    }
                });
        addSwitchRow(box, getString(R.string.setting_light), prefs.light(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        prefs.setLight(isChecked);
                        dialog.dismiss();
                        applyTheme(true);
                        refreshDrawer();
                    }
                });
        addSwitchRow(box, getString(R.string.setting_battery), prefs.showBattery(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        prefs.setShowBattery(isChecked);
                        updateBattery();
                    }
                });
        addSwitchRow(box, getString(R.string.setting_recent_first), prefs.drawerSort() == 1,
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        prefs.setDrawerSort(isChecked ? 1 : 0);
                        refreshDrawer();
                    }
                });
        // Hidden apps sit behind the same PIN as locked apps and folders: the row asks for
        // it before revealing them, and offers to hide them again once they are out.
                        addSheetRow(box, getString(hiddenRevealed
                        ? R.string.setting_hide_hidden : R.string.setting_show_hidden),
                false, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        if (hiddenRevealed) {
                            toggleHiddenApps();
                            return;
                        }
                        openDrawer(false);
                        requestHiddenFilter();
                    }
                });
        addSwitchRow(box, getString(R.string.setting_auto_add), prefs.autoAddApps(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        prefs.setAutoAddApps(isChecked);
                    }
                });

        addSectionLabel(box, getString(R.string.section_lock));
        TextView lockNote = new TextView(this);
        lockNote.setText(R.string.lock_section_body);
        lockNote.setTextSize(12f);
        lockNote.setTextColor(pal.textFaint);
        lockNote.setLineSpacing(Ui.dp(this, 2), 1f);
        box.addView(lockNote);
        if (prefs.hasLockPassword()) {
            addSheetRow(box, getString(R.string.setting_change_password), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            showChangePasswordDialog();
                        }
                    });
            addSheetRow(box, getString(R.string.forgot_password), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            forgotPassword();
                        }
                    });
        } else {
            addSheetRow(box, getString(R.string.setting_set_password), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            showSetPasswordDialog(null);
                        }
                    });
        }

        addSectionLabel(box, getString(R.string.section_background));
        addSheetRow(box, getString(prefs.wallpaperMode() == Prefs.BG_CUSTOM
                ? R.string.action_change_image
                : R.string.action_choose_image), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickWallpaper();
            }
        });
        addSwitchRow(box, getString(R.string.setting_device_wallpaper),
                prefs.wallpaperMode() == Prefs.BG_SYSTEM,
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        prefs.setWallpaperMode(isChecked ? Prefs.BG_SYSTEM : Prefs.BG_GRADIENT);
                        applyWallpaper();
                    }
                });
        if (prefs.wallpaperMode() != Prefs.BG_CUSTOM && !TextUtils.isEmpty(prefs.wallpaperUri())) {
            addSheetRow(box, getString(R.string.action_use_saved_image), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            prefs.setWallpaperMode(Prefs.BG_CUSTOM);
                            dialog.dismiss();
                            applyWallpaper();
                        }
                    });
        }
        addSheetRow(box, getString(R.string.action_set_system_wallpaper), false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        setSystemWallpaper();
                    }
                });
        if (prefs.wallpaperMode() == Prefs.BG_CUSTOM) {
            addSheetRow(box, getString(R.string.action_clear_background), false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            clearBackground();
                        }
                    });
        }

        addSectionLabel(box, getString(R.string.section_icons));
        box.addView(buildShapeRow(dialog));

        addSectionLabel(box, getString(R.string.section_wallpaper));
        View tintRow = buildTintRow();
        LinearLayout.LayoutParams tintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tintParams.topMargin = Ui.dp(this, 8);
        box.addView(tintRow, tintParams);
        addSwitchRow(box, getString(R.string.setting_auto_system_wallpaper), prefs.autoSystemWallpaper(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        prefs.setAutoSystemWallpaper(isChecked);
                        if (isChecked) {
                            applyToSystemWallpaper(true);
                        }
                    }
                });
        addSheetRow(box, getString(R.string.action_crop_image), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openCropEditor();
            }
        });

        addSectionLabel(box, getString(R.string.section_home));
        addSheetRow(box, getString(R.string.action_language), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                startActivity(new Intent(MainActivity.this, SetupActivity.class)
                        .putExtra(SetupActivity.EXTRA_STEP, SetupActivity.STEP_LANGUAGE));
            }
        });
                addSheetRow(box, getString(R.string.action_personalize), false, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        startActivity(new Intent(MainActivity.this, SetupActivity.class)
                                .putExtra(SetupActivity.EXTRA_STEP, SetupActivity.STEP_THEME));
                    }
                });
        addSheetRow(box, getString(R.string.action_default_home), false, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openHomeSettings();
                    }
                });
        addSwitchRow(box, getString(R.string.setting_tutorial), prefs.tutorialOn(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        prefs.setTutorialOn(isChecked);
                    }
                });
        TextView tutorialNote = new TextView(this);
        tutorialNote.setText(R.string.setting_tutorial_body);
        tutorialNote.setTextSize(12f);
        tutorialNote.setTextColor(pal.textFaint);
        tutorialNote.setLineSpacing(Ui.dp(this, 2), 1f);
        box.addView(tutorialNote);
        addSheetRow(box, getString(R.string.action_show_tutorial), false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        startActivity(new Intent(MainActivity.this, SetupActivity.class)
                                .putExtra(SetupActivity.EXTRA_STEP, SetupActivity.STEP_GESTURES));
                    }
                });
        addSheetRow(box, getString(R.string.action_pages), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showPageSheet();
            }
        });
        addSheetRow(box, getString(R.string.action_reset_apps), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmAction(R.string.action_reset_apps, R.string.reset_apps_confirm_body,
                        new Runnable() {
                            @Override
                            public void run() {
                                dialog.dismiss();
                                resetAllCustomizations();
                            }
                        });
            }
        });
        addSheetRow(box, getString(R.string.setting_run_setup), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                startActivity(new Intent(MainActivity.this, SetupActivity.class));
            }
        });
        addSheetRow(box, getString(R.string.action_reset), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmAction(R.string.action_reset, R.string.reset_confirm_body,
                        new Runnable() {
                            @Override
                            public void run() {
                                dialog.dismiss();
                                resetEverything();
                            }
                        });
            }
        });

        addSectionLabel(box, getString(R.string.section_tools));
        addSheetRow(box, getString(R.string.action_quick_controls), false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        openQuickControls();
                    }
                });
        addSheetRow(box, getString(R.string.action_open_notepad), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                openNotepad();
            }
        });
        addSwitchRow(box, getString(R.string.setting_update_checks), prefs.updateChecks(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        prefs.setUpdateChecks(isChecked);
                    }
                });
        addSheetRow(box, getString(R.string.action_check_updates), false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        checkForUpdates(true);
                    }
                });
        TextView footer = new TextView(this);
        footer.setText(R.string.settings_footer);
        footer.setTextSize(11f);
        footer.setTextColor(pal.textFaint);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerParams.topMargin = Ui.dp(this, 20);
        box.addView(footer, footerParams);

        screen.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        showFullScreen(dialog, screen, R.style.SheetAnimation);
    }

    private LinearLayout sheetBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int horizontal = Ui.dp(this, 18);
        box.setPadding(horizontal, Ui.dp(this, 20), horizontal, Ui.dp(this, 18));
        box.setBackground(Ui.roundStroke(pal.sheet, Ui.dp(this, 26), Ui.dp(this, 1), pal.stroke));
        return box;
    }

    private void addSheetHeader(LinearLayout box, AppEntry entry) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), Ui.dp(this, 6));

        ImageView icon = new ImageView(this);
        icon.setImageDrawable(entry.icon());
        header.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));

        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText(entry.label);
        title.setTextSize(17f);
        title.setTextColor(pal.text);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        names.addView(title);

        if (entry.builtIn) {
            TextView subtitle = new TextView(this);
            subtitle.setText(R.string.built_in);
            subtitle.setTextSize(11.5f);
            subtitle.setTextColor(pal.textFaint);
            LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subtitleParams.topMargin = Ui.dp(this, 2);
            names.addView(subtitle, subtitleParams);
        }

        LinearLayout.LayoutParams namesParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        namesParams.leftMargin = Ui.dp(this, 12);
        header.addView(names, namesParams);
        box.addView(header);
    }

    private void addSheetRow(LinearLayout parent, String text, boolean accent, View.OnClickListener click) {
        TextView row = new TextView(this);
        row.setText(text);
        row.setTextSize(15f);
        row.setTextColor(accent ? pal.accent : pal.text);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        row.setBackground(Ui.ripple(pal.card, Ui.dp(this, 16), pal.ripple));
        row.setOnClickListener(click);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 8);
        parent.addView(row, params);
    }

    private void addSectionLabel(LinearLayout parent, String text) {
        TextView label = new TextView(this);
        label.setText(text.toUpperCase(Locale.getDefault()));
        label.setTextSize(10.5f);
        label.setLetterSpacing(0.16f);
        label.setTextColor(pal.accent);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 18);
        params.bottomMargin = Ui.dp(this, 8);
        parent.addView(label, params);
    }

    private void addSwitchRow(LinearLayout parent, String text, boolean checked,
                              CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
        row.setBackground(Ui.round(pal.card, Ui.dp(this, 16)));

        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(15f);
        label.setTextColor(pal.text);
        row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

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
        row.addView(toggle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 8);
        parent.addView(row, params);
    }

    /** The wheel sits behind a collapsed row so a stray tap cannot recolour the launcher. */
    private View buildAccentSection(boolean expanded) {
        LinearLayout section = new LinearLayout(this);
        section.setOrientation(LinearLayout.VERTICAL);

        final LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.addView(buildAccentPicker());
        panel.setVisibility(expanded ? View.VISIBLE : View.GONE);

        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 13), Ui.dp(this, 16), Ui.dp(this, 13));
        row.setBackground(Ui.ripple(pal.card, Ui.dp(this, 16), pal.ripple));
        row.setClickable(true);
        row.setFocusable(true);
        row.setContentDescription(getString(R.string.section_accent));

        TextView label = new TextView(this);
        label.setText(R.string.section_accent);
        label.setTextSize(15f);
        label.setTextColor(pal.text);
        row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        accentDot = new View(this);
        accentDot.setBackground(Ui.round(prefs.accentColor(), Ui.dp(this, 9)));
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(
                Ui.dp(this, 18), Ui.dp(this, 18));
        dotParams.rightMargin = Ui.dp(this, 12);
        row.addView(accentDot, dotParams);

        final TextView chevron = new TextView(this);
        chevron.setText("\u25BE");
        chevron.setTextSize(13f);
        chevron.setTextColor(pal.textFaint);
        if (expanded) {
            chevron.setRotation(180f);
        }
        row.addView(chevron);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean open = panel.getVisibility() == View.VISIBLE;
                panel.setVisibility(open ? View.GONE : View.VISIBLE);
                chevron.animate().rotation(open ? 0f : 180f).setDuration(160).start();
            }
        });

        section.addView(row);
        LinearLayout.LayoutParams panelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        panelParams.topMargin = Ui.dp(this, 12);
        section.addView(panel, panelParams);
        return section;
    }

    private View buildAccentPicker() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);

        final ColorWheelView wheel = new ColorWheelView(this);
        wheel.setColor(prefs.accentColor());
        LinearLayout.LayoutParams wheelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 236));
        wheelParams.topMargin = Ui.dp(this, 4);
        wrap.addView(wheel, wheelParams);

        LinearLayout preview = new LinearLayout(this);
        preview.setOrientation(LinearLayout.HORIZONTAL);
        preview.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        previewParams.topMargin = Ui.dp(this, 14);
        wrap.addView(preview, previewParams);

        final TextView chip = new TextView(this);
        chip.setText(R.string.accent_preview);
        chip.setTextSize(13f);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        preview.addView(chip);

        // Typing a code is often quicker than hunting the hue, so the slot that used to
        // only show the value now takes one. Wheel, slider and field all stay in step.
        final EditText hexField = new EditText(this);
        hexField.setTextSize(13f);
        hexField.setTextColor(pal.text);
        hexField.setHintTextColor(pal.textFaint);
        hexField.setHint(R.string.accent_hex_hint);
        hexField.setSingleLine(true);
        hexField.setImeOptions(EditorInfo.IME_ACTION_DONE);
        // A full keyboard, not a digit pad: some IMEs show no A-F on a numeric one,
        // which made a code like 3B82F6 impossible to type at all.
        hexField.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        hexField.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
        hexField.setBackground(Ui.round(pal.card, Ui.dp(this, 10)));
        hexField.setContentDescription(getString(R.string.setting_accent_hex));
        LinearLayout.LayoutParams hexParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hexParams.leftMargin = Ui.dp(this, 12);
        preview.addView(hexField, hexParams);

        final SeekBar brightness = new SeekBar(this);
        brightness.setMax(100);
        float[] hsv = new float[3];
        Color.colorToHSV(prefs.accentColor(), hsv);
        brightness.setProgress(Math.max(5, Math.round(hsv[2] * 100f)));
        brightness.setProgressTintList(ColorStateList.valueOf(pal.accent));
        brightness.setThumbTintList(ColorStateList.valueOf(pal.accent));

        paintAccentPreview(chip, prefs.accentColor());
        setHexText(hexField, prefs.accentColor());

        // Reaching for the wheel means the typing is over.
        wheel.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN && hexField.hasFocus()) {
                    hexField.clearFocus();
                    InputMethodManager imm = (InputMethodManager)
                            getSystemService(INPUT_METHOD_SERVICE);
                    if (imm != null && hexField.getWindowToken() != null) {
                        imm.hideSoftInputFromWindow(hexField.getWindowToken(), 0);
                    }
                }
                return false;
            }
        });

        wheel.setListener(new ColorWheelView.Listener() {
            @Override
            public void onColor(int color, boolean commit) {
                paintAccentPreview(chip, color);
                setHexText(hexField, color);
                if (commit) {
                    commitAccent(color);
                }
            }
        });

        brightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) {
                    return;
                }
                wheel.setValue(Math.max(0.05f, progress / 100f));
                paintAccentPreview(chip, wheel.color());
                setHexText(hexField, wheel.color());
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                commitAccent(wheel.color());
            }
        });

        hexField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (hexSyncing) {
                    return;
                }
                String raw = s.toString();
                String clean = sanitizeHex(raw);
                if (!clean.equals(raw)) {
                    // A normal keyboard can produce letters past F and stray punctuation.
                    hexSyncing = true;
                    hexField.setText(clean);
                    hexField.setSelection(clean.length());
                    hexSyncing = false;
                }
                int color = parseHex(clean);
                if (color < 0) {
                    // Half a code: wait for the sixth character instead of guessing.
                    return;
                }
                wheel.setColor(color);
                float[] typed = new float[3];
                Color.colorToHSV(color, typed);
                brightness.setProgress(Math.max(5, Math.round(typed[2] * 100f)));
                paintAccentPreview(chip, color);
                commitAccent(color);
            }
        });

        hexField.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                boolean done = actionId == EditorInfo.IME_ACTION_DONE
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER);
                if (!done) {
                    return false;
                }
                int color = parseHex(v.getText().toString());
                if (color >= 0) {
                    commitAccent(color);
                }
                InputMethodManager imm = (InputMethodManager)
                        getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null && v.getWindowToken() != null) {
                    imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
                }
                v.clearFocus();
                return true;
            }
        });

        TextView brightnessLabel = new TextView(this);
        brightnessLabel.setText(R.string.setting_accent_brightness);
        brightnessLabel.setTextSize(13f);
        brightnessLabel.setTextColor(pal.textDim);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = Ui.dp(this, 16);
        wrap.addView(brightnessLabel, labelParams);
        wrap.addView(brightness);

        // Opening settings must not pop the keyboard, so the panel keeps the focus.
        wrap.setFocusableInTouchMode(true);
        wrap.requestFocus();
        return wrap;
    }

    private void paintAccentPreview(TextView chip, int color) {
        chip.setBackground(Ui.round(0xFF000000 | (color & 0xFFFFFF), Ui.dp(this, 14)));
        chip.setTextColor(Theme.isLight(color) ? 0xFF08090C : 0xFFFFFFFF);
    }

    /** Shows the pick in the field, unless the field is the thing being typed into. */
    private void setHexText(EditText field, int color) {
        String text = String.format(Locale.US, "#%06X", color & 0xFFFFFF);
        if (field.hasFocus() || text.contentEquals(field.getText())) {
            return;
        }
        hexSyncing = true;
        field.setText(text);
        field.setSelection(field.getText().length());
        hexSyncing = false;
    }

    /** Keeps a single leading # followed by hex digits, in the order typed. */
    private static String sanitizeHex(String raw) {
        StringBuilder kept = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '#' && kept.length() == 0) {
                kept.append(c);
            } else if (Character.digit(c, 16) >= 0) {
                kept.append(c);
            }
        }
        return kept.toString();
    }

    /**
     * Reads {@code #RRGGBB} or the three-digit shorthand. Returns -1 until the text is a
     * complete colour, so a half-typed code never recolours the launcher.
     */
    private static int parseHex(String raw) {
        if (raw == null) {
            return -1;
        }
        String value = raw.trim();
        if (value.startsWith("#")) {
            value = value.substring(1);
        }
        for (int i = 0; i < value.length(); i++) {
            if (Character.digit(value.charAt(i), 16) < 0) {
                return -1;
            }
        }
        if (value.length() == 3) {
            value = new String(new char[]{value.charAt(0), value.charAt(0),
                    value.charAt(1), value.charAt(1), value.charAt(2), value.charAt(2)});
        }
        if (value.length() != 6) {
            return -1;
        }
        return 0xFF000000 | (int) Long.parseLong(value, 16);
    }

    private void commitAccent(int color) {
        prefs.setAccentColor(color);
        if (accentDot != null) {
            accentDot.setBackground(Ui.round(color, Ui.dp(this, 9)));
        }
        applyTheme(true);
        refreshDrawer();
    }

    private View buildShapeRow(final Dialog dialog) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[] names = getResources().getStringArray(R.array.icon_shapes);
        final int[] shapes = {0, 1, 2};
        for (int i = 0; i < shapes.length; i++) {
            final int shape = shapes[i];
            final boolean selected = prefs.tileShape() == shape;
            TextView chip = new TextView(this);
            chip.setText(names[i]);
            chip.setTextSize(13f);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(0, Ui.dp(this, 11), 0, Ui.dp(this, 11));
            chip.setTextColor(selected ? pal.onAccent : pal.textDim);
            chip.setBackground(Ui.ripple(selected ? pal.accent : pal.card, Ui.dp(this, 18), pal.ripple));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    prefs.setTileShape(shape);
                    dialog.dismiss();
                    applyTheme(true);
                }
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            params.rightMargin = i < shapes.length - 1 ? Ui.dp(this, 8) : 0;
            row.addView(chip, params);
        }
        return row;
    }

    private void showSheet(final Dialog dialog, View content, boolean tall) {
        showSheet(dialog, content, tall, R.style.SheetAnimation);
    }

    private void showSheet(final Dialog dialog, View content, boolean tall, int windowAnimation) {
        dialog.setContentView(content);
        Window window = dialog.getWindow();
        if (window == null) {
            dialog.show();
            return;
        }
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(0.62f);
        window.setGravity(Gravity.BOTTOM);
        window.setWindowAnimations(windowAnimation);

        DisplayMetrics metrics = getResources().getDisplayMetrics();
        int width = Math.min(metrics.widthPixels - Ui.dp(this, 20),
                Ui.dp(this, widthClass >= 2 ? 520 : 440));
        int height = tall ? (int) (metrics.heightPixels * 0.88f)
                : WindowManager.LayoutParams.WRAP_CONTENT;
        window.setLayout(width, height);
        dialog.show();
        if (windowAnimation != R.style.FolderAnimation) {
            staggerSheet(content);
        }
    }

    /** Sheet rows arrive in a short wave, so a menu unfolds instead of popping in. */
    private void staggerSheet(View content) {
        ViewGroup group = null;
        if (content instanceof ScrollView) {
            View first = ((ScrollView) content).getChildAt(0);
            if (first instanceof ViewGroup) {
                group = (ViewGroup) first;
            }
        } else if (content instanceof ViewGroup) {
            group = (ViewGroup) content;
        }
        if (group == null) {
            return;
        }
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) {
                continue;
            }
            Fx.rise(child, 30L + Math.min(i, 11) * 18L, 6);
        }
    }

    // ------------------------------------------------------------- actions

    private void openAppInfo(AppEntry entry) {
        try {
            Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + entry.pkg));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(this, R.string.could_not_open_info, Toast.LENGTH_SHORT).show();
        }
    }

    private void resetEverything() {
        prefs.reset();
        repo.resetLayout();
        repo.load();
        layoutDirty = false;
        currentPage = 0;
        bannerDismissed = false;
        applyTheme(true);
        refreshDrawer();
        refreshDefaultBanner();
        Toast.makeText(this, R.string.reset_done, Toast.LENGTH_SHORT).show();
    }

    // ----------------------------------------------------------- backgrounds

    private void pickWallpaper() {
        if (settingsDialog != null) {
            settingsDialog.dismiss();
            settingsDialog = null;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(intent, REQUEST_PICK_WALLPAPER);
        } catch (Throwable first) {
            try {
                Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
                fallback.setType("image/*");
                startActivityForResult(fallback, REQUEST_PICK_WALLPAPER);
            } catch (Throwable second) {
                Toast.makeText(this, R.string.no_file_picker, Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        // The phone's own unlock screen answers without a result Intent, so it is handled
        // before the file-picker branches below.
        if (requestCode == REQUEST_UNLOCK_RECOVERY) {
            if (resultCode == RESULT_OK) {
                // Recovery only removes the password. It never carries on into whatever was
                // being opened: the app the user tapped stays closed and they open it again.
                clearPasswordAndUnlocks();
            } else {
                Toast.makeText(this, R.string.forgot_cancelled, Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (requestCode == REQUEST_CROP_WALLPAPER) {
            if (resultCode == RESULT_OK) {
                wallpaperPreview = null;
                wallpaperPreviewKey = null;
                applyWallpaper();
                if (prefs.autoSystemWallpaper()) {
                    applyToSystemWallpaper(false);
                }
                Toast.makeText(this, R.string.wallpaper_set, Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (requestCode == REQUEST_CROP_ICON) {
            if (resultCode == RESULT_OK) {
                repo.clearIconCache();
                repo.load();
                applyTheme(true);
                refreshDrawer();
                Toast.makeText(this, R.string.icon_updated, Toast.LENGTH_SHORT).show();
            }
            return;
        }

        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            if (requestCode == REQUEST_PICK_ICON) {
                pendingIconPackage = null;
            }
            return;
        }
        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Throwable ignored) {
            // Some providers only hand out a one-shot permission; the image is read
            // straight away and cached, so that is fine.
        }

        if (requestCode == REQUEST_PICK_WALLPAPER) {
            prefs.setWallpaperUri(uri.toString());
            prefs.setWallpaperMode(Prefs.BG_CUSTOM);
            prefs.resetCrop();
            wallpaperBitmap = null;
            wallpaperBitmapUri = null;
            wallpaperPreview = null;
            wallpaperPreviewKey = null;
            applyWallpaper();
            openCropEditor();
            return;
        }

        if (requestCode == REQUEST_PICK_ICON) {
            String pkg = pendingIconPackage;
            pendingIconPackage = null;
            if (pkg == null) {
                return;
            }
            // Icons are round here, so the picture goes through the round cropper first.
            openIconCropEditor(pkg, uri);
        }
    }

    /** The wallpaper bundled in the APK, sampled down to about one screenful. */
    private Bitmap decodeBundledWallpaper() {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeResource(getResources(), R.drawable.default_wallpaper, bounds);

            int targetWidth = Math.max(1, getResources().getDisplayMetrics().widthPixels);
            int targetHeight = Math.max(1, getResources().getDisplayMetrics().heightPixels);
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= targetWidth
                    && bounds.outHeight / (sample * 2) >= targetHeight) {
                sample *= 2;
            }

            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeResource(getResources(), R.drawable.default_wallpaper, options);
        } catch (Throwable t) {
            return null;
        }
    }

    private Bitmap decodeWallpaper(Uri uri) {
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

            int targetWidth = Math.max(1, getResources().getDisplayMetrics().widthPixels);
            int targetHeight = Math.max(1, getResources().getDisplayMetrics().heightPixels);
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= targetWidth
                    && bounds.outHeight / (sample * 2) >= targetHeight) {
                sample *= 2;
            }

            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            options.inPreferredConfig = Bitmap.Config.RGB_565;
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

    /** Writes the launcher's background image to the real wallpaper, without the accent tint. */
    private void setSystemWallpaper() {
        applyToSystemWallpaper(true);
    }

    private void applyToSystemWallpaper(boolean announce) {
        Bitmap source = currentWallpaperSource();
        if (source == null) {
            if (announce) {
                Toast.makeText(this, R.string.wallpaper_pick_first, Toast.LENGTH_SHORT).show();
                pickWallpaper();
            }
            return;
        }
        // The accent tint stays inside the launcher: the phone's own wallpaper is only ever
        // the image, so the accent colour never bleeds into other apps' screens.
        if (!writeSystemWallpaper(source)) {
            if (announce) {
                Toast.makeText(this, R.string.wallpaper_failed, Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (prefs.wallpaperMode() == Prefs.BG_DEFAULT) {
            prefs.setDefaultSystemWallpaperDone(true);
        }
        if (announce) {
            Toast.makeText(this, R.string.wallpaper_applied, Toast.LENGTH_SHORT).show();
        }
        if (prefs.wallpaperMode() == Prefs.BG_SYSTEM) {
            applyWallpaper();
        }
    }

    /**
     * Puts the bundled wallpaper on the phone's home and lock screens once. A wallpaper the
     * user sets from anywhere else afterwards is left alone, so the launcher only claims it on
     * the first run that uses it.
     */
    private void claimSystemWallpaper() {
        if (prefs.defaultSystemWallpaperDone() || !prefs.autoSystemWallpaper()) {
            return;
        }
        if (wallpaperBitmap == null) {
            return;
        }
        if (writeSystemWallpaper(wallpaperBitmap)) {
            prefs.setDefaultSystemWallpaperDone(true);
        }
    }

    /** Writes an image to the phone's wallpaper; true when the system accepted it. */
    private boolean writeSystemWallpaper(Bitmap source) {
        if (source == null) {
            return false;
        }
        Bitmap cropped = prefs.wallpaperMode() == Prefs.BG_CUSTOM
                ? screenSizedBitmap(source)
                : fitToScreen(source, 1f, 0f, 0f);
        if (cropped == null) {
            return false;
        }
        try {
            WallpaperManager manager = WallpaperManager.getInstance(this);
            try {
                manager.setBitmap(cropped, null, true,
                        WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK);
            } catch (Throwable lockFailed) {
                // Some devices refuse the lock-screen flag; the home screen matters most.
                manager.setBitmap(cropped, null, true, WallpaperManager.FLAG_SYSTEM);
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private Bitmap currentWallpaperSource() {
        if (prefs.wallpaperMode() == Prefs.BG_DEFAULT) {
            if (wallpaperBitmap == null || !BUNDLED_WALLPAPER.equals(wallpaperBitmapUri)) {
                wallpaperBitmap = decodeBundledWallpaper();
                wallpaperBitmapUri = BUNDLED_WALLPAPER;
            }
            return wallpaperBitmap;
        }
        if (prefs.wallpaperMode() == Prefs.BG_CUSTOM) {
            String uriString = prefs.wallpaperUri();
            if (TextUtils.isEmpty(uriString)) {
                return null;
            }
            if (wallpaperBitmap == null || !uriString.equals(wallpaperBitmapUri)) {
                wallpaperBitmap = decodeWallpaper(Uri.parse(uriString));
                wallpaperBitmapUri = uriString;
            }
            return wallpaperBitmap;
        }
        Drawable drawable = null;
        try {
            drawable = WallpaperManager.getInstance(this).getDrawable();
        } catch (Throwable ignored) {
            drawable = null;
        }
        return drawableToBitmap(drawable);
    }

    private Bitmap drawableToBitmap(Drawable drawable) {
        if (drawable == null) {
            return null;
        }
        if (drawable instanceof BitmapDrawable) {
            Bitmap bitmap = ((BitmapDrawable) drawable).getBitmap();
            if (bitmap != null) {
                return bitmap;
            }
        }
        int width = Math.max(1, getResources().getDisplayMetrics().widthPixels);
        int height = Math.max(1, getResources().getDisplayMetrics().heightPixels);
        try {
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            drawable.setBounds(0, 0, width, height);
            drawable.draw(canvas);
            return bitmap;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Centre-crops the image to exactly one screenful. Left at its original size, Android
     * keeps the whole bitmap and scales/crops it in its own way, which is why the phone's
     * wallpaper looked zoomed and off-centre next to the launcher's preview.
     */
    private Bitmap screenSizedBitmap(Bitmap source) {
        return fitToScreen(source, prefs.cropZoom(), prefs.cropOffsetX(), prefs.cropOffsetY());
    }

    /** Centre-crops a bitmap to one screenful with the given extra zoom and pan. */
    private Bitmap fitToScreen(Bitmap source, float zoomIn, float offsetXIn, float offsetYIn) {
        if (source == null) {
            return null;
        }
        int width = Math.max(1, getResources().getDisplayMetrics().widthPixels);
        int height = Math.max(1, getResources().getDisplayMetrics().heightPixels);
        float zoom = Math.max(1f, Math.min(5f, zoomIn));
        boolean untouched = zoom <= 1.001f
                && Math.abs(offsetXIn) < 0.001f
                && Math.abs(offsetYIn) < 0.001f;
        if (source.getWidth() == width && source.getHeight() == height && untouched) {
            return source;
        }
        try {
            float scale = Math.max(width / (float) source.getWidth(),
                    height / (float) source.getHeight()) * zoom;
            float limitX = Math.max(0f, (source.getWidth() * scale - width) / (2f * width));
            float limitY = Math.max(0f, (source.getHeight() * scale - height) / (2f * height));
            float offsetX = Math.max(-limitX, Math.min(limitX, offsetXIn));
            float offsetY = Math.max(-limitY, Math.min(limitY, offsetYIn));

            Bitmap out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(out);
            Matrix matrix = new Matrix();
            matrix.setScale(scale, scale);
            matrix.postTranslate((width - source.getWidth() * scale) / 2f + offsetX * width,
                    (height - source.getHeight() * scale) / 2f + offsetY * height);
            Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
            canvas.drawBitmap(source, matrix, paint);
            return out;
        } catch (Throwable t) {
            return source;
        }
    }

    private View buildTintRow() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 4));
        wrap.setBackground(Ui.round(pal.card, Ui.dp(this, 16)));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView label = new TextView(this);
        label.setText(R.string.setting_wallpaper_tint);
        label.setTextSize(15f);
        label.setTextColor(pal.text);
        header.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView value = new TextView(this);
        value.setTextSize(14f);
        value.setTextColor(pal.accent);
        value.setText(getString(R.string.wallpaper_tint_value, prefs.wallpaperTint()));
        header.addView(value);
        wrap.addView(header);

        final SeekBar bar = new SeekBar(this);
        bar.setMax(85);
        bar.setProgress(prefs.wallpaperTint());
        bar.setProgressTintList(ColorStateList.valueOf(pal.accent));
        bar.setThumbTintList(ColorStateList.valueOf(pal.accent));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                value.setText(getString(R.string.wallpaper_tint_value, progress));
                if (fromUser) {
                    prefs.setWallpaperTint(progress);
                    applyWallpaper();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                // Tinting only changes the launcher's own background, so there is nothing
                // to push to the phone's wallpaper here.
            }
        });
        wrap.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    /**
     * The phone-OS quick panel: swipe down on home, or open it from Settings → Tools. It
     * carries the things this launcher can really do itself (torch, media volume) and hands
     * the rest over to the phone's own Wi-Fi, Bluetooth, airplane, battery and location
     * screens, since changing those needs system permissions a launcher is not given.
     */
    private void openQuickControls() {
        if (quickDialog != null) {
            return;
        }
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        quickDialog = dialog;
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                quickDialog = null;
            }
        });

        LinearLayout box = sheetBox();

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(sheetTitle(getString(R.string.quick_title)),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView battery = new TextView(this);
        battery.setTextSize(12.5f);
        battery.setTextColor(pal.textDim);
        if (batteryPct >= 0) {
            battery.setText(getString(R.string.quick_battery, batteryPct)
                    + (batteryCharging ? " \u26A1" : ""));
        }
        header.addView(battery);
        box.addView(header);

        addSwitchRow(box, getString(R.string.quick_flashlight), flashlightOn(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        if (torchSyncing) {
                            return;
                        }
                        if (!setTorch(isChecked)) {
                            torchSyncing = true;
                            buttonView.setChecked(!isChecked);
                            torchSyncing = false;
                            Toast.makeText(MainActivity.this, R.string.quick_no_flashlight,
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        Toast.makeText(MainActivity.this, isChecked
                                ? R.string.quick_flashlight_on : R.string.quick_flashlight_off,
                                Toast.LENGTH_SHORT).show();
                    }
                });

        View volume = buildVolumeRow();
        LinearLayout.LayoutParams volumeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        volumeParams.topMargin = Ui.dp(this, 8);
        box.addView(volume, volumeParams);

        addSectionLabel(box, getString(R.string.quick_system));

        addQuickPair(box, getString(R.string.quick_wifi), new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            openSystemScreen(Settings.Panel.ACTION_WIFI,
                                    Settings.ACTION_WIFI_SETTINGS);
                        } else {
                            openSystemScreen(Settings.ACTION_WIFI_SETTINGS,
                                    Settings.ACTION_SETTINGS);
                        }
                    }
                }, getString(R.string.quick_bluetooth), new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        openSystemScreen(Settings.ACTION_BLUETOOTH_SETTINGS,
                                Settings.ACTION_SETTINGS);
                    }
                });

        addQuickPair(box, getString(R.string.quick_airplane), new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        openSystemScreen(Settings.ACTION_AIRPLANE_MODE_SETTINGS,
                                Settings.ACTION_SETTINGS);
                    }
                }, getString(R.string.quick_battery_saver), new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        openSystemScreen(Settings.ACTION_BATTERY_SAVER_SETTINGS,
                                Settings.ACTION_SETTINGS);
                    }
                });

        addQuickPair(box, getString(R.string.quick_location), new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        openSystemScreen(Settings.ACTION_LOCATION_SOURCE_SETTINGS,
                                Settings.ACTION_SETTINGS);
                    }
                }, getString(R.string.quick_launcher_settings), new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        showSettings();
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

    /** Media volume, which a home app may change without any permission. */
    private View buildVolumeRow() {
        final AudioManager audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        final int max = audio == null ? 1
                : Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        final int current = audio == null ? 0
                : Math.max(0, audio.getStreamVolume(AudioManager.STREAM_MUSIC));

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 4));
        wrap.setBackground(Ui.round(pal.card, Ui.dp(this, 16)));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = new TextView(this);
        label.setText(R.string.quick_volume);
        label.setTextSize(15f);
        label.setTextColor(pal.text);
        header.addView(label, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView value = new TextView(this);
        value.setTextSize(14f);
        value.setTextColor(pal.accent);
        value.setText(volumePercent(current, max));
        header.addView(value);
        wrap.addView(header);

        if (audio != null) {
            SeekBar bar = new SeekBar(this);
            bar.setMax(max);
            bar.setProgress(current);
            bar.setProgressTintList(ColorStateList.valueOf(pal.accent));
            bar.setThumbTintList(ColorStateList.valueOf(pal.accent));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    value.setText(volumePercent(progress, max));
                    if (fromUser) {
                        try {
                            audio.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0);
                        } catch (Throwable ignored) {
                            // A phone that refuses the change simply keeps its own level.
                        }
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {
                }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                }
            });
            wrap.addView(bar, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return wrap;
    }

    private String volumePercent(int value, int max) {
        return getString(R.string.quick_volume_value,
                Math.round(100f * value / Math.max(1, max)));
    }

    /** Two quick shortcut pills side by side. */
    private void addQuickPair(LinearLayout parent, String leftLabel, final Runnable left,
                              String rightLabel, final Runnable right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(quickPill(leftLabel, left), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rightParams.leftMargin = Ui.dp(this, 8);
        row.addView(quickPill(rightLabel, right), rightParams);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 8);
        parent.addView(row, params);
    }

    private TextView quickPill(String label, final Runnable action) {
        TextView pill = new TextView(this);
        pill.setText(label);
        pill.setTextSize(13.5f);
        pill.setGravity(Gravity.CENTER);
        pill.setSingleLine(true);
        pill.setEllipsize(TextUtils.TruncateAt.END);
        pill.setTextColor(pal.text);
        pill.setPadding(Ui.dp(this, 10), Ui.dp(this, 13), Ui.dp(this, 10), Ui.dp(this, 13));
        pill.setBackground(Ui.ripple(pal.card, Ui.dp(this, 14), pal.ripple));
        pill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        return pill;
    }

    /** Opens the phone's own screen for a setting, falling back to plain Settings. */
    private void openSystemScreen(String primary, String fallback) {
        try {
            startActivity(new Intent(primary));
            return;
        } catch (Throwable ignored) {
            // Some phones ship no such panel, so the screen behind it is the next best thing.
        }
        try {
            startActivity(new Intent(fallback));
        } catch (Throwable t) {
            Toast.makeText(this, R.string.quick_unavailable, Toast.LENGTH_SHORT).show();
        }
    }

    /** The torch stays lit after the panel closes, so its last state is what it reopens with. */
    private boolean flashlightOn() {
        return prefs.torchOn();
    }

    /** Switches the rear torch on or off; false when this phone has none. */
    private boolean setTorch(boolean on) {
        try {
            CameraManager cameras = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (cameras == null) {
                return false;
            }
            if (flashlightCamera == null) {
                String fallbackId = null;
                for (String id : cameras.getCameraIdList()) {
                    CameraCharacteristics info = cameras.getCameraCharacteristics(id);
                    Boolean hasFlash = info.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    if (hasFlash == null || !hasFlash) {
                        continue;
                    }
                    Integer facing = info.get(CameraCharacteristics.LENS_FACING);
                    if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                        fallbackId = id;
                        break;
                    }
                    if (fallbackId == null) {
                        fallbackId = id;
                    }
                }
                flashlightCamera = fallbackId;
            }
            if (flashlightCamera == null) {
                return false;
            }
            cameras.setTorchMode(flashlightCamera, on);
            prefs.setTorchOn(on);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private void clearBackground() {
        prefs.setWallpaperUri(null);
        prefs.setWallpaperMode(Prefs.BG_GRADIENT);
        wallpaperBitmap = null;
        wallpaperBitmapUri = null;
        applyWallpaper();
        Toast.makeText(this, R.string.background_removed, Toast.LENGTH_SHORT).show();
    }

    // ------------------------------------------------------- drag and drop

    private void setupDropTargets() {
        LinearLayout[] rows = homeRows();
        int usedRows = Math.min(rows.length, homeRowCount());
        for (int i = 0; i < rows.length; i++) {
            if (i >= usedRows) {
                rows[i].setOnDragListener(null);
                continue;
            }
            int base = i * homeColumns;
            int slots = Math.min(homeColumns, AppRepo.PAGE_SLOTS - base);
            attachDropTarget(rows[i], DRAG_HOME, base, slots);
        }
        attachDropTarget(dockRow, DRAG_DOCK, 0, AppRepo.DOCK_SLOTS);
        attachHomeDragTarget();
    }

    /**
     * The whole home takes the drag as well as the rows. A tile carried past the edge of the
     * grid is over the home's side margin, where no row hears it; without this the page never
     * turns and the release lands nowhere.
     */
    private void attachHomeDragTarget() {
        if (homeContainer == null) {
            return;
        }
        final int slack = Ui.dp(this, 44);
        homeContainer.setOnDragListener(new View.OnDragListener() {
            @Override
            public boolean onDrag(View view, DragEvent event) {
                switch (event.getAction()) {
                    case DragEvent.ACTION_DRAG_STARTED:
                        dragEventsSeen = true;
                        return dragEntry != null || dragFolder != null;
                    case DragEvent.ACTION_DRAG_LOCATION:
                        dragEventsSeen = true;
                        noteDragTravel(homeContainer, event.getX(), event.getY());
                        if (dragMoved && favoritesGrid != null) {
                            float x = event.getX() - favoritesGrid.getX();
                            float roof = favoritesGrid.getY() - slack;
                            float floor = favoritesGrid.getY() + favoritesGrid.getHeight() + slack;
                            if (event.getY() >= roof && event.getY() <= floor) {
                                trackDragEdge(favoritesGrid.getWidth(), x);
                            } else {
                                disarmDragTurn();
                            }
                        }
                        return true;
                    case DragEvent.ACTION_DROP:
                        clearRowTints();
                        endDragTurn();
                        if (dragMoved) {
                            dropAt(event.getX(), event.getY());
                        }
                        return true;
                    case DragEvent.ACTION_DRAG_ENDED:
                        clearRowTints();
                        finishDrag();
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    /** Puts every dragged-over row back to full strength after a drop or a cancelled drag. */
    private void clearRowTints() {
        LinearLayout[] rows = homeRows();
        for (int i = 0; i < rows.length; i++) {
            rows[i].setAlpha(1f);
        }
        if (dockRow != null) {
            dockRow.setAlpha(1f);
        }
    }

    /**
     * Maps a release point anywhere on the home to the slot under it, or the nearest one, so a
     * tile let go beside or between the rows still lands where the finger meant it to.
     */
    private void dropAt(float x, float y) {
        if (homeContainer == null) {
            return;
        }
        int[] root = new int[2];
        homeContainer.getLocationOnScreen(root);
        float screenX = root[0] + x;
        float screenY = root[1] + y;
        if (dockRow != null && dockShelf != null && dockShelf.getHeight() > 0) {
            int[] shelf = new int[2];
            dockShelf.getLocationOnScreen(shelf);
            int reach = Ui.dp(this, 10);
            if (screenY >= shelf[1] - reach
                    && screenY <= shelf[1] + dockShelf.getHeight() + reach) {
                int[] dockAt = new int[2];
                dockRow.getLocationOnScreen(dockAt);
                float perSlot = dockRow.getWidth() / (float) AppRepo.DOCK_SLOTS;
                int slot = perSlot <= 0 ? 0 : (int) ((screenX - dockAt[0]) / perSlot);
                dropOn(DRAG_DOCK, clamp(slot, 0, AppRepo.DOCK_SLOTS - 1));
                return;
            }
        }
        LinearLayout[] rows = homeRows();
        int usedRows = Math.min(rows.length, homeRowCount());
        int bestRow = 0;
        float bestGap = Float.MAX_VALUE;
        for (int i = 0; i < usedRows; i++) {
            if (rows[i].getHeight() <= 0) {
                continue;
            }
            int[] at = new int[2];
            rows[i].getLocationOnScreen(at);
            float gap = 0f;
            if (screenY < at[1]) {
                gap = at[1] - screenY;
            } else if (screenY > at[1] + rows[i].getHeight()) {
                gap = screenY - (at[1] + rows[i].getHeight());
            }
            if (gap < bestGap) {
                bestGap = gap;
                bestRow = i;
            }
        }
        int base = bestRow * homeColumns;
        int columns = Math.min(homeColumns, AppRepo.PAGE_SLOTS - base);
        if (columns <= 0 || rows[bestRow].getWidth() <= 0) {
            return;
        }
        int[] at = new int[2];
        rows[bestRow].getLocationOnScreen(at);
        float perSlot = rows[bestRow].getWidth() / (float) columns;
        int column = (int) ((screenX - at[0]) / perSlot);
        dropOn(DRAG_HOME, base + clamp(column, 0, columns - 1));
    }

    private int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(value, high));
    }

    private void attachDropTarget(final LinearLayout row, final int zone, final int baseIndex,
                                  final int slots) {
        row.setOnDragListener(new View.OnDragListener() {
            @Override
            public boolean onDrag(View view, DragEvent event) {
                switch (event.getAction()) {
                    case DragEvent.ACTION_DRAG_STARTED:
                        // The system answering at all means the drag is alive: the menu
                        // fallback must not take the tile away from the finger later.
                        dragEventsSeen = true;
                        return dragEntry != null || dragFolder != null;
                    case DragEvent.ACTION_DRAG_ENTERED:
                        dragEventsSeen = true;
                        row.setAlpha(0.72f);
                        return true;
                    case DragEvent.ACTION_DRAG_LOCATION:
                        dragEventsSeen = true;
                        noteDragTravel(row, event.getX(), event.getY());
                        if (dragMoved) {
                            trackDragEdge(row.getWidth(), event.getX());
                        }
                        return true;
                    case DragEvent.ACTION_DRAG_EXITED:
                        row.setAlpha(1f);
                        dragTurnLocked = false;
                        disarmDragTurn();
                        return true;
                    case DragEvent.ACTION_DROP:
                        row.setAlpha(1f);
                        endDragTurn();
                        // A hold that barely drifted is still a long press: the app keeps its
                        // slot and the menu opens when the finger lifts.
                        if (dragMoved) {
                            dropOn(zone, baseIndex + slotForX(row, event.getX(), slots));
                        }
                        return true;
                    case DragEvent.ACTION_DRAG_ENDED:
                        row.setAlpha(1f);
                        finishDrag();
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    private void beginDrag(View view, AppEntry entry, int zone, int index) {
        if (!claimDrag(view)) {
            return;
        }
        dragEntry = entry;
        dragFromZone = zone;
        dragFromIndex = index;
        dragFromPage = currentPage;
        dragMoved = false;
        dragEnded = false;
        dragDropped = false;
        dragEventsSeen = false;
        handler.postDelayed(dragWatchdog, 30000L);
        endDragTurn();
        dragSourceView = view;
        Fx.lift(view);
        boolean started;
        try {
            ClipData data = ClipData.newPlainText("Epic OS", entry.label);
            View.DragShadowBuilder shadow = new View.DragShadowBuilder(view);
            started = view.startDragAndDrop(data, shadow, null, 0);
        } catch (Throwable t) {
            started = false;
        }
        if (!started) {
            // Some windows and devices refuse to start a drag. The hold still has to
            // open the menu it promises instead of doing nothing at all.
            dragEnded = true;
            resetDragState();
            showAppMenu(entry, zone == DRAG_DOCK ? WHERE_DOCK : WHERE_HOME, index);
        } else {
            handler.postDelayed(dragCheck, 700L);
        }
    }

    private void beginDragFolder(View view, AppRepo.Folder folder, int index) {
        if (!claimDrag(view)) {
            return;
        }
        dragFolder = folder;
        dragFromZone = DRAG_HOME;
        dragFromIndex = index;
        dragFromPage = currentPage;
        dragMoved = false;
        dragEnded = false;
        dragDropped = false;
        dragEventsSeen = false;
        handler.postDelayed(dragWatchdog, 30000L);
        endDragTurn();
        dragSourceView = view;
        Fx.lift(view);
        boolean started;
        try {
            ClipData data = ClipData.newPlainText("Epic OS", folder.name);
            View.DragShadowBuilder shadow = new View.DragShadowBuilder(view);
            started = view.startDragAndDrop(data, shadow, null, 0);
        } catch (Throwable t) {
            started = false;
        }
        if (!started) {
            dragEnded = true;
            resetDragState();
            showFolderMenu(folder);
        } else {
            handler.postDelayed(dragCheck, 700L);
        }
    }

    /**
     * Claims the one drag slot for a new gesture. A drag whose end event never arrived — the
     * home was rebuilt underneath it, or the system dropped it — must not swallow every later
     * long press, so a leftover gesture is cleared unless its tile is still on screen.
     */
    private boolean claimDrag(View view) {
        if (dragEntry == null && dragFolder == null) {
            return true;
        }
        if (dragSourceView != null && dragSourceView.isAttachedToWindow()) {
            return false;
        }
        resetDragState();
        return true;
    }

    /**
     * A real drag means the finger travelled a clear distance; a press that only wobbles stays
     * a long press, so its menu is never lost to a slot the finger happened to cross.
     */
    private void noteDragTravel(View row, float x, float y) {
        int[] at = new int[2];
        row.getLocationOnScreen(at);
        float screenX = at[0] + x;
        float screenY = at[1] + y;
        if (Float.isNaN(dragOriginX)) {
            dragOriginX = screenX;
            dragOriginY = screenY;
            return;
        }
        if (dragMoved) {
            return;
        }
        int slop = Ui.dp(this, 16);
        if (Math.abs(screenX - dragOriginX) > slop || Math.abs(screenY - dragOriginY) > slop) {
            dragMoved = true;
        }
    }

    /** Drops every trace of a drag, whoever ended it. */
    private void resetDragState() {
        endDragTurn();
        if (dragSourceView != null) {
            Fx.drop(dragSourceView);
            dragSourceView = null;
        }
        dragEntry = null;
        dragFolder = null;
        dragFromZone = DRAG_NONE;
        dragFromIndex = -1;
        dragMoved = false;
        dragDropped = false;
        dragOriginX = Float.NaN;
        dragOriginY = Float.NaN;
        dragEventsSeen = false;
        handler.removeCallbacks(dragWatchdog);
        handler.removeCallbacks(dragCheck);
    }

    /** A drag that never reports its end is cleared eventually instead of blocking home. */
    private final Runnable dragWatchdog = new Runnable() {
        @Override
        public void run() {
            finishDrag();
        }
    };

    /**
     * A long press promises the menu. If the system accepted the drag but never delivered a
     * single drag event for it, the menu opens anyway instead of the hold doing nothing.
     */
    private final Runnable dragCheck = new Runnable() {
        @Override
        public void run() {
            if (dragEntry == null && dragFolder == null) {
                return;
            }
            if (dragMoved || dragEventsSeen) {
                return;
            }
            AppEntry entry = dragEntry;
            AppRepo.Folder folder = dragFolder;
            int zone = dragFromZone;
            int index = dragFromIndex;
            dragEnded = true;
            resetDragState();
            if (folder != null) {
                showFolderMenu(folder);
            } else if (entry != null) {
                showAppMenu(entry, zone == DRAG_DOCK ? WHERE_DOCK : WHERE_HOME, index);
            }
        }
    };

    /** A long press without movement opens the menu; a real drag moves the tile. */
    private void finishDrag() {
        if (dragEnded) {
            return;
        }
        dragEnded = true;
        AppEntry entry = dragEntry;
        AppRepo.Folder folder = dragFolder;
        int zone = dragFromZone;
        int index = dragFromIndex;
        boolean stayed = !dragMoved;
        resetDragState();
        if (stayed && folder != null) {
            showFolderMenu(folder);
        } else if (stayed && entry != null) {
            showAppMenu(entry, zone == DRAG_DOCK ? WHERE_DOCK : WHERE_HOME, index);
        }
    }

    private int slotForX(View row, float x, int slots) {
        int width = row.getWidth();
        if (width <= 0 || slots <= 0) {
            return 0;
        }
        int slot = (int) (x / (width / (float) slots));
        if (slot < 0) {
            slot = 0;
        }
        if (slot >= slots) {
            slot = slots - 1;
        }
        return slot;
    }

    /**
     * A tile dragged against the left or right edge of the grid arms a page turn: hold it there
     * for a moment and the next screen slides in underneath it. The page only turns once per
     * visit to the edge, so the finger has to travel back towards the middle to turn again.
     */
    private void trackDragEdge(int width, float x) {
        if ((dragEntry == null && dragFolder == null) || dragDropped) {
            return;
        }
        if (width <= 0) {
            return;
        }
        // A wide strip on each side: the outer quarter of the grid turns the page, so the
        // tile does not have to be pushed into the very last pixel of the screen.
        int edge = Math.max(Ui.dp(this, 44), Math.round(width * 0.28f));
        int middle = Math.round(width * 0.30f);
        if (x > middle && x < width - middle) {
            dragTurnLocked = false;
            disarmDragTurn();
        }
        int dir = 0;
        if (x <= edge && currentPage > 0) {
            dir = -1;
        } else if (x >= width - edge && currentPage < repo.pages().size() - 1) {
            dir = 1;
        }
        if (dir == 0) {
            disarmDragTurn();
            return;
        }
        if (dragTurnDir == dir && !dragTurnLocked) {
            return;
        }
        disarmDragTurn();
        dragTurnDir = dir;
        if (!dragTurnLocked) {
            handler.postDelayed(dragTurn, DRAG_TURN_MS);
        }
    }

    private void disarmDragTurn() {
        dragTurnDir = 0;
        handler.removeCallbacks(dragTurn);
    }

    private void endDragTurn() {
        dragTurnLocked = false;
        disarmDragTurn();
    }

    private void turnPageForDrag() {
        if (dragTurnDir == 0 || dragTurnLocked) {
            return;
        }
        if (dragEntry == null && dragFolder == null) {
            return;
        }
        int next = currentPage + dragTurnDir;
        if (next < 0 || next >= repo.pages().size()) {
            return;
        }
        dragTurnLocked = true;
        dragMoved = true;
        goToPage(next);
    }

    private void dropOn(int zone, int slot) {
        if (dragDropped) {
            return;
        }
        dragDropped = true;
        if (dragFolder != null) {
            dropFolder(dragFolder, zone, slot);
            return;
        }
        if (dragEntry == null) {
            return;
        }
        AppEntry entry = dragEntry;
        int from = dragFromIndex;
        int fromPage = dragFromPage;
        if (from < 0) {
            return;
        }

        if (zone == DRAG_HOME) {
            AppRepo.Page page = repo.page(currentPage);
            if (slot >= 0 && slot < page.slots.size() && page.slots.get(slot).folder != null) {
                // Dropping onto a folder moves the app inside it.
                if (dragFromZone == DRAG_DOCK) {
                    repo.removeFromDock(entry);
                }
                repo.moveToFolder(page.slots.get(slot).folder, entry);
            } else if (dragFromZone == DRAG_DOCK) {
                repo.moveDockToHome(from, currentPage, slot);
            } else if (fromPage != currentPage || from != slot) {
                repo.moveHomeToHome(fromPage, from, currentPage, slot);
            } else {
                return;
            }
        } else if (dragFromZone == DRAG_HOME) {
            repo.moveHomeToDock(fromPage, from, slot);
        } else if (dragFromZone == DRAG_DOCK) {
            if (from == slot) {
                return;
            }
            List<AppEntry> dock = repo.dock();
            if (from >= dock.size()) {
                return;
            }
            AppEntry moved = dock.remove(from);
            dock.add(Math.max(0, Math.min(slot, dock.size())), moved);
        } else {
            return;
        }
        repo.saveLayout(prefs);
        rebuildHome();
        rebuildDock();
        Fx.reform(favoritesGrid);
    }

    /** A dragged folder lands in any home slot; dropped on another folder it merges into it. */
    private void dropFolder(AppRepo.Folder folder, int zone, int slot) {
        if (zone != DRAG_HOME || dragFromIndex < 0) {
            return;
        }
        AppRepo.Page page = repo.page(currentPage);
        if (slot >= 0 && slot < page.slots.size() && page.slots.get(slot).folder != null) {
            AppRepo.Folder target = page.slots.get(slot).folder;
            if (target.id.equals(folder.id)) {
                return;
            }
            repo.mergeFolders(folder, target);
        } else if (slot == dragFromIndex && dragFromPage == currentPage) {
            return;
        } else {
            repo.moveHomeToHome(dragFromPage, dragFromIndex, currentPage, slot);
        }
        repo.saveLayout(prefs);
        rebuildHome();
        rebuildDock();
        Fx.reform(favoritesGrid);
    }

    // ------------------------------------------------- rename & icon cover

    private void showRenameDialog(final AppEntry entry) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox();

        TextView title = new TextView(this);
        title.setText(R.string.rename_title);
        title.setTextSize(19f);
        title.setTextColor(pal.text);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        box.addView(title);

        final EditText input = new EditText(this);
        input.setText(entry.label);
        input.setSingleLine(true);
        input.setSelectAllOnFocus(true);
        input.setTextSize(16f);
        input.setTextColor(pal.text);
        input.setHintTextColor(pal.textFaint);
        input.setHint(R.string.rename_hint);
        input.setBackground(Ui.round(pal.card, Ui.dp(this, 16)));
        input.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        inputParams.topMargin = Ui.dp(this, 12);
        box.addView(input, inputParams);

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
        TextView save = dialogButton(getString(R.string.action_save), true);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = input.getText().toString().trim();
                prefs.setCustomLabel(entry.pkg, text.length() == 0 ? null : text);
                dialog.dismiss();
                repo.load();
                applyTheme(true);
                refreshDrawer();
            }
        });

        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cancelParams.rightMargin = Ui.dp(this, 8);
        actions.addView(cancel, cancelParams);
        actions.addView(save, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(actions, actionsParams);

        // Undo one app's rename on its own: the app keeps any custom icon it has and
        // no other app is touched, so renaming never means resetting everything.
        if (!TextUtils.isEmpty(prefs.customLabel(entry.pkg))) {
            TextView restore = dialogButton(getString(R.string.action_use_original_name), false);
            restore.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    resetCustomName(entry);
                }
            });
            LinearLayout.LayoutParams restoreParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            restoreParams.topMargin = Ui.dp(this, 8);
            box.addView(restore, restoreParams);
        }

        showSheet(dialog, box, false);
    }

    // -------------------------------------------------------- password lock

    /**
     * A password is needed before anything can be locked: the first lock asks for one, and from
     * then on the same password opens every app and folder the user locks.
     */
    private void requirePassword(final Runnable action) {
        if (prefs.hasLockPassword()) {
            action.run();
            return;
        }
        showSetPasswordDialog(action);
    }

    /** Redraws home, the dock and the drawer so padlocks appear or go away at once. */
    private void refreshLockedTiles() {
        rebuildHome();
        rebuildDock();
        refreshDrawer();
    }

    /**
     * A PIN field, for setting and for opening: the number pad comes up and only digits can
     * be entered, so an app or folder lock is always numbers and never letters.
     */
    private EditText passwordField(int hintRes) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        // Only the phone's own number pad can put anything in here: the digits listener also
        // drops letters from a hardware keyboard or a paste, and the transformation keeps
        // every digit masked as a dot.
        input.setKeyListener(DigitsKeyListener.getInstance("0123456789"));
        input.setTransformationMethod(PasswordTransformationMethod.getInstance());
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setTextSize(17f);
        input.setTextColor(pal.text);
        input.setHintTextColor(pal.textFaint);
        input.setHint(hintRes);
        input.setBackground(Ui.round(pal.card, Ui.dp(this, 16)));
        input.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4));
        return input;
    }

    /** Opens the keyboard for the field the sheet is asking about, without a second tap. */
    private void focusField(final EditText input) {
        input.requestFocus();
        input.postDelayed(new Runnable() {
            @Override
            public void run() {
                InputMethodManager imm = (InputMethodManager) getSystemService(
                        Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
                }
            }
        }, 180L);
    }

    private TextView sheetTitle(String text) {
        TextView title = new TextView(this);
        title.setText(text);
        title.setTextSize(19f);
        title.setTextColor(pal.text);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return title;
    }

    private TextView sheetBody(int textRes) {
        TextView body = new TextView(this);
        body.setText(textRes);
        body.setTextSize(13.5f);
        body.setTextColor(pal.textDim);
        body.setLineSpacing(Ui.dp(this, 2), 1f);
        return body;
    }

    /** The password sheet a locked app or folder shows before it opens. */
    private void askPassword(String titleText, int bodyRes, final Runnable onUnlock,
                             boolean allowRecovery) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox();
        box.addView(sheetTitle(titleText));

        TextView body = sheetBody(bodyRes);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyParams.topMargin = Ui.dp(this, 6);
        box.addView(body, bodyParams);

        final EditText input = passwordField(R.string.password_hint);
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        inputParams.topMargin = Ui.dp(this, 14);
        box.addView(input, inputParams);

        final TextView error = new TextView(this);
        error.setText(R.string.lock_wrong);
        error.setTextSize(12.5f);
        error.setTextColor(0xFFFF8A8A);
        error.setVisibility(View.GONE);
        LinearLayout.LayoutParams errorParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        errorParams.topMargin = Ui.dp(this, 6);
        box.addView(error, errorParams);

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
        final Runnable attempt = new Runnable() {
            @Override
            public void run() {
                String typed = input.getText().toString();
                if (Lock.matches(prefs.lockSalt(), prefs.lockDigest(), typed)) {
                    dialog.dismiss();
                    onUnlock.run();
                    return;
                }
                error.setVisibility(View.VISIBLE);
                Fx.shake(input);
                input.setText("");
                input.requestFocus();
            }
        };
        TextView unlock = dialogButton(getString(R.string.action_unlock), true);
        unlock.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                attempt.run();
            }
        });
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO) {
                    attempt.run();
                    return true;
                }
                return false;
            }
        });

        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cancelParams.rightMargin = Ui.dp(this, 8);
        actions.addView(cancel, cancelParams);
        actions.addView(unlock, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(actions, actionsParams);

        // A quiet way out when the password is gone from memory. It never reveals the
        // password: it removes it, and only after the phone proves it belongs to the owner.
        if (allowRecovery) {
            TextView forgot = new TextView(this);
            forgot.setText(R.string.forgot_password);
            forgot.setTextSize(13f);
            forgot.setTextColor(pal.textDim);
            forgot.setGravity(Gravity.CENTER);
            forgot.setPadding(Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14));
            forgot.setBackground(Ui.ripple(Color.TRANSPARENT, Ui.dp(this, 16), pal.ripple));
            forgot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    forgotPassword();
                }
            });
            LinearLayout.LayoutParams forgotParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            forgotParams.topMargin = Ui.dp(this, 2);
            box.addView(forgot, forgotParams);
        }

        showSheet(dialog, box, false);
        // The sheet sits at the bottom, so it must rise with the keyboard instead of the
        // password field ending up underneath it.
        Window passwordWindow = dialog.getWindow();
        if (passwordWindow != null) {
            passwordWindow.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        focusField(input);
    }

    /** Creates or replaces the launcher password; only its salted digest is stored. */
    private void showSetPasswordDialog(final Runnable onSaved) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox();
        box.addView(sheetTitle(getString(R.string.password_title)));

        TextView body = sheetBody(R.string.password_body);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyParams.topMargin = Ui.dp(this, 6);
        box.addView(body, bodyParams);

        final EditText first = passwordField(R.string.password_hint);
        LinearLayout.LayoutParams firstParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        firstParams.topMargin = Ui.dp(this, 14);
        box.addView(first, firstParams);

        final EditText second = passwordField(R.string.password_again_hint);
        LinearLayout.LayoutParams secondParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        secondParams.topMargin = Ui.dp(this, 8);
        box.addView(second, secondParams);

        final TextView error = new TextView(this);
        error.setTextSize(12.5f);
        error.setTextColor(0xFFFF8A8A);
        error.setVisibility(View.GONE);
        LinearLayout.LayoutParams errorParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        errorParams.topMargin = Ui.dp(this, 6);
        box.addView(error, errorParams);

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
        final Runnable save = new Runnable() {
            @Override
            public void run() {
                String one = first.getText().toString();
                String two = second.getText().toString();
                if (one.length() < 4) {
                    error.setText(R.string.password_short);
                    error.setVisibility(View.VISIBLE);
                    Fx.shake(first);
                    return;
                }
                if (!one.equals(two)) {
                    error.setText(R.string.password_mismatch);
                    error.setVisibility(View.VISIBLE);
                    Fx.shake(second);
                    second.setText("");
                    second.requestFocus();
                    return;
                }
                prefs.setLockPassword(one);
                dialog.dismiss();
                Toast.makeText(MainActivity.this, R.string.password_saved,
                        Toast.LENGTH_SHORT).show();
                if (onSaved != null) {
                    onSaved.run();
                }
            }
        };
        TextView confirm = dialogButton(getString(R.string.action_save), true);
        confirm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save.run();
            }
        });
        second.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO) {
                    save.run();
                    return true;
                }
                return false;
            }
        });

        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cancelParams.rightMargin = Ui.dp(this, 8);
        actions.addView(cancel, cancelParams);
        actions.addView(confirm, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(actions, actionsParams);

        showSheet(dialog, box, false);
        Window firstWindow = dialog.getWindow();
        if (firstWindow != null) {
            firstWindow.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        focusField(first);
    }

    /**
     * "Forgot password?" — the password is only kept as a digest, so it cannot be read back.
     * Proving the phone's own screen lock authorises removing it. On a phone with no screen
     * lock the owner confirms in words instead, so a forgotten password never locks the owner
     * out of their own apps for good. Either way the password is only removed: the app or
     * folder that was waiting on it does not open by itself afterwards.
     */
    private void forgotPassword() {
        KeyguardManager keyguard = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
        if (keyguard != null && keyguard.isDeviceSecure()) {
            try {
                Intent intent = keyguard.createConfirmDeviceCredentialIntent(
                        getString(R.string.forgot_confirm_title),
                        getString(R.string.forgot_confirm_body));
                if (intent != null) {
                    startActivityForResult(intent, REQUEST_UNLOCK_RECOVERY);
                    return;
                }
            } catch (Throwable ignored) {
                // Falls through to the plain confirmation below.
            }
        }
        confirmAction(getString(R.string.forgot_title), getString(R.string.forgot_body),
                getString(R.string.forgot_action), new Runnable() {
                    @Override
                    public void run() {
                        clearPasswordAndUnlocks();
                    }
                });
    }

    /** Forgets the password, which also releases every app and folder it guarded. */
    private void clearPasswordAndUnlocks() {
        prefs.clearLockPassword();
        refreshLockedTiles();
        Toast.makeText(this, R.string.password_removed, Toast.LENGTH_SHORT).show();
    }

    /**
     * "Change PIN" asks for the current PIN on the same sheet as the new one: the new PIN is
     * only stored once the old PIN has been typed correctly, so someone holding the phone
     * unlocked cannot quietly take the lock over. Like every other PIN field this one takes
     * digits only, and a wrong current PIN clears just that field.
     */
    private void showChangePasswordDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox();
        box.addView(sheetTitle(getString(R.string.setting_change_password)));

        TextView body = sheetBody(R.string.lock_change_body);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyParams.topMargin = Ui.dp(this, 6);
        box.addView(body, bodyParams);

        final EditText current = passwordField(R.string.password_current_hint);
        LinearLayout.LayoutParams currentParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        currentParams.topMargin = Ui.dp(this, 14);
        box.addView(current, currentParams);

        final EditText first = passwordField(R.string.password_new_hint);
        LinearLayout.LayoutParams firstParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        firstParams.topMargin = Ui.dp(this, 8);
        box.addView(first, firstParams);

        final EditText second = passwordField(R.string.password_again_hint);
        LinearLayout.LayoutParams secondParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        secondParams.topMargin = Ui.dp(this, 8);
        box.addView(second, secondParams);

        final TextView error = new TextView(this);
        error.setTextSize(12.5f);
        error.setTextColor(0xFFFF8A8A);
        error.setVisibility(View.GONE);
        LinearLayout.LayoutParams errorParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        errorParams.topMargin = Ui.dp(this, 6);
        box.addView(error, errorParams);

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
        final Runnable save = new Runnable() {
            @Override
            public void run() {
                String oldOne = current.getText().toString();
                if (!Lock.matches(prefs.lockSalt(), prefs.lockDigest(), oldOne)) {
                    error.setText(R.string.lock_wrong);
                    error.setVisibility(View.VISIBLE);
                    Fx.shake(current);
                    current.setText("");
                    current.requestFocus();
                    return;
                }
                String one = first.getText().toString();
                String two = second.getText().toString();
                if (one.length() < 4) {
                    error.setText(R.string.password_short);
                    error.setVisibility(View.VISIBLE);
                    Fx.shake(first);
                    return;
                }
                if (!one.equals(two)) {
                    error.setText(R.string.password_mismatch);
                    error.setVisibility(View.VISIBLE);
                    Fx.shake(second);
                    second.setText("");
                    second.requestFocus();
                    return;
                }
                prefs.setLockPassword(one);
                dialog.dismiss();
                Toast.makeText(MainActivity.this, R.string.password_saved,
                        Toast.LENGTH_SHORT).show();
            }
        };
        TextView confirm = dialogButton(getString(R.string.action_save), true);
        confirm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save.run();
            }
        });
        second.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO) {
                    save.run();
                    return true;
                }
                return false;
            }
        });

        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cancelParams.rightMargin = Ui.dp(this, 8);
        actions.addView(cancel, cancelParams);
        actions.addView(confirm, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(actions, actionsParams);

        showSheet(dialog, box, false);
        // Three fields need the keyboard room, so the sheet rises with it.
        Window changeWindow = dialog.getWindow();
        if (changeWindow != null) {
            changeWindow.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        focusField(current);
    }

    /** The accent padlock a locked app or folder wears on the home screen. */
    private View lockBadge() {
        ImageView badge = new ImageView(this);
        badge.setImageResource(R.drawable.ic_lock);
        badge.setColorFilter(pal.onAccent);
        badge.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        badge.setBackground(Ui.round(pal.accent, Ui.dp(this, 7)));
        badge.setContentDescription(getString(R.string.locked_badge));
        return badge;
    }

    private FrameLayout.LayoutParams lockBadgeParams(int gravity) {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                Ui.dp(this, 20), Ui.dp(this, 20));
        params.gravity = gravity;
        params.rightMargin = Ui.dp(this, 3);
        params.bottomMargin = Ui.dp(this, 3);
        params.topMargin = Ui.dp(this, 3);
        return params;
    }

    private TextView dialogButton(String text, boolean accent) {
        TextView button = new TextView(this);
        button.setText(text);
        button.setTextSize(14f);
        button.setGravity(Gravity.CENTER);
        button.setPadding(0, Ui.dp(this, 13), 0, Ui.dp(this, 13));
        button.setTextColor(accent ? pal.onAccent : pal.textDim);
        button.setBackground(Ui.ripple(accent ? pal.accent : pal.card, Ui.dp(this, 16), pal.ripple));
        return button;
    }

    private void pickIcon(AppEntry entry) {
        pendingIconPackage = entry.pkg;
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(intent, REQUEST_PICK_ICON);
        } catch (Throwable first) {
            try {
                Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
                fallback.setType("image/*");
                startActivityForResult(fallback, REQUEST_PICK_ICON);
            } catch (Throwable second) {
                pendingIconPackage = null;
                Toast.makeText(this, R.string.no_file_picker, Toast.LENGTH_SHORT).show();
            }
        }
    }

    /** Drops one app's own name; its custom icon, and every other app, stay as they are. */
    private void openIconCropEditor(String pkg, Uri uri) {
        try {
            startActivityForResult(new Intent(this, IconCropActivity.class)
                    .putExtra(IconCropActivity.EXTRA_PACKAGE, pkg)
                    .putExtra(IconCropActivity.EXTRA_URI, uri.toString()), REQUEST_CROP_ICON);
        } catch (Throwable t) {
            Toast.makeText(this, R.string.icon_crop_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void resetCustomName(AppEntry entry) {
        prefs.setCustomLabel(entry.pkg, null);
        repo.load();
        applyTheme(true);
        refreshDrawer();
        Toast.makeText(this, R.string.name_restored, Toast.LENGTH_SHORT).show();
    }

    /** Drops one app's own icon; its custom name, and every other app, stay as they are. */
    private void resetCustomIcon(AppEntry entry) {
        prefs.setCustomIcon(entry.pkg, null);
        prefs.clearIconCrop(entry.pkg);
        repo.clearIconCache();
        repo.load();
        applyTheme(true);
        refreshDrawer();
        Toast.makeText(this, R.string.icon_restored, Toast.LENGTH_SHORT).show();
    }

    private void resetAllCustomizations() {
        prefs.clearAppCustomizations();
        repo.clearIconCache();
        repo.load();
        applyTheme(true);
        refreshDrawer();
        Toast.makeText(this, R.string.app_overrides_reset, Toast.LENGTH_SHORT).show();
    }

    // ---------------------------------------------------- pages, folders, crop

    private void updatePageDots() {
        if (pageDots == null) {
            return;
        }
        pageDots.removeAllViews();
        int count = repo.pages().size();
        // One page has nothing to page through: the pill would just be an empty blob.
        pageDots.setVisibility(count <= 1 ? View.GONE : View.VISIBLE);
        if (count <= 1) {
            return;
        }
        for (int i = 0; i < count; i++) {
            View dot = new View(this);
            dot.setBackground(Ui.round(i == currentPage ? pal.accent : pal.textFaint, Ui.dp(this, 4)));
            int size = Ui.dp(this, i == currentPage ? 8 : 6);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.leftMargin = Ui.dp(this, 3);
            params.rightMargin = Ui.dp(this, 3);
            final int target = i;
            dot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    goToPage(target);
                }
            });
            // Holding a dot removes that page, which is the shortest route to it.
            dot.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    askRemovePage(target);
                    return true;
                }
            });
            pageDots.addView(dot, params);
            if (i == currentPage) {
                Fx.pulseDot(dot);
            }
        }
    }

    /** Lists the home pages so one that is no longer needed can be deleted. */
    private void showPageSheet() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = sheetBox();
        box.addView(sheetTitle(getString(R.string.action_pages)));

        TextView note = new TextView(this);
        note.setText(R.string.page_sheet_body);
        note.setTextSize(12.5f);
        note.setTextColor(pal.textDim);
        note.setLineSpacing(Ui.dp(this, 2), 1f);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteParams.topMargin = Ui.dp(this, 8);
        box.addView(note, noteParams);

        final List<AppRepo.Page> pages = repo.pages();
        for (int i = 0; i < pages.size(); i++) {
            final int index = i;
            int filled = 0;
            for (AppRepo.Slot slot : pages.get(i).slots) {
                if (slot != null && !slot.isEmpty()) {
                    filled++;
                }
            }
            String label = filled == 0
                    ? getString(R.string.page_row_empty, i + 1)
                    : getString(R.string.page_row, i + 1, filled);
            addSheetRow(box, label, i == currentPage, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    askRemovePage(index);
                }
            });
        }

        addSheetRow(box, getString(R.string.close), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        showSheet(dialog, box, false);
    }

    /** Confirms, then drops a page; whatever was on it moves to an earlier page. */
    private void askRemovePage(final int index) {
        if (repo.pages().size() <= 1) {
            Toast.makeText(this, R.string.page_remove_only, Toast.LENGTH_SHORT).show();
            return;
        }
        confirmAction(getString(R.string.page_remove_title, index + 1),
                getString(R.string.page_remove_body), getString(R.string.action_delete),
                new Runnable() {
                    @Override
                    public void run() {
                        if (!repo.removePage(index)) {
                            Toast.makeText(MainActivity.this, R.string.page_remove_only,
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        repo.saveLayout(prefs);
                        rebuildHome();
                        prefs.setHomePage(currentPage);
                        Fx.reform(favoritesGrid);
                        Toast.makeText(MainActivity.this, R.string.page_removed,
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void goToPage(int page) {
        int count = repo.pages().size();
        int next = Math.max(0, Math.min(page, count - 1));
        if (next == currentPage) {
            return;
        }
        int direction = next > currentPage ? 1 : -1;
        currentPage = next;
        prefs.setHomePage(next);
        rebuildHome();
        Fx.slideIn(favoritesGrid, direction);
    }

    private View buildFolderTile(final AppRepo.Folder folder, final int index) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setBackground(Ui.ripple(Color.TRANSPARENT, Ui.dp(this, 20), pal.ripple));
        tile.setContentDescription(folder.name);

        int sizeDp = tileDp;
        int sizePx = Ui.dp(this, sizeDp);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        grid.setBackground(Ui.round(pal.tileBg, Ui.tileRadius(this, prefs.tileShape(), sizeDp)));
        for (int rowIndex = 0; rowIndex < 2; rowIndex++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int column = 0; column < 2; column++) {
                int position = rowIndex * 2 + column;
                ImageView icon = new ImageView(this);
                if (position < folder.apps.size()) {
                    icon.setImageDrawable(folder.apps.get(position).icon());
                }
                row.addView(icon, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            }
            grid.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        // A folder holding more than the four previewed icons says how many are left over.
        FrameLayout preview = new FrameLayout(this);
        preview.addView(grid, new FrameLayout.LayoutParams(sizePx, sizePx));
        if (prefs.folderLocked(folder.id)) {
            preview.addView(lockBadge(), lockBadgeParams(Gravity.TOP | Gravity.END));
        }
        if (folder.apps.size() > 4) {
            TextView more = new TextView(this);
            more.setText("+" + (folder.apps.size() - 4));
            more.setTextSize(9.5f);
            more.setTextColor(pal.onAccent);
            more.setGravity(Gravity.CENTER);
            more.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            more.setPadding(Ui.dp(this, 5), Ui.dp(this, 1), Ui.dp(this, 5), Ui.dp(this, 2));
            more.setBackground(Ui.round(pal.accent, Ui.dp(this, 8)));
            FrameLayout.LayoutParams moreParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            moreParams.gravity = Gravity.BOTTOM | Gravity.END;
            preview.addView(more, moreParams);
        }
        tile.addView(preview, new LinearLayout.LayoutParams(sizePx, sizePx));

        TextView label = new TextView(this);
        label.setText(folder.name);
        label.setTextSize(labelSp);
        label.setTextColor(pal.textDim);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = Ui.dp(this, 5);
        tile.addView(label, labelParams);

        tile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Fx.pop(v);
                showFolder(folder);
            }
        });
        tile.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                beginDragFolder(v, folder, index);
                return true;
            }
        });
        return tile;
    }

    private static final int FOLDER_COLUMNS = 4;

    /**
     * A folder opens as a card: a small preview of what is inside, how many apps it holds, and
     * the apps themselves laid out like a miniature home screen instead of a plain list.
     */
    private void showFolder(final AppRepo.Folder folder) {
        if (prefs.folderLocked(folder.id)) {
            askPassword(getString(R.string.lock_title_folder, folder.name), R.string.lock_body,
                    new Runnable() {
                        @Override
                        public void run() {
                            openFolder(folder);
                        }
                    }, true);
            return;
        }
        openFolder(folder);
    }

    private void openFolder(final AppRepo.Folder folder) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox();

        View grabber = new View(this);
        grabber.setBackground(Ui.round(pal.stroke, Ui.dp(this, 2)));
        LinearLayout.LayoutParams grabberParams = new LinearLayout.LayoutParams(
                Ui.dp(this, 36), Ui.dp(this, 4));
        grabberParams.gravity = Gravity.CENTER_HORIZONTAL;
        grabberParams.bottomMargin = Ui.dp(this, 16);
        box.addView(grabber, grabberParams);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        // The accent-tinted chip is the same 2x2 thumbnail the folder wears on the home screen.
        LinearLayout preview = new LinearLayout(this);
        preview.setOrientation(LinearLayout.VERTICAL);
        preview.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        preview.setBackground(Ui.round(Theme.alpha(pal.accent, 46), Ui.dp(this, 15)));
        for (int rowIndex = 0; rowIndex < 2; rowIndex++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int column = 0; column < 2; column++) {
                int position = rowIndex * 2 + column;
                ImageView icon = new ImageView(this);
                if (position < folder.apps.size()) {
                    icon.setImageDrawable(folder.apps.get(position).icon());
                }
                row.addView(icon, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            }
            preview.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        header.addView(preview, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));

        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText(folder.name);
        title.setTextSize(18f);
        title.setTextColor(pal.text);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        names.addView(title);

        final TextView count = new TextView(this);
        count.setText(folderCount(folder.apps.size()));
        count.setTextSize(12f);
        count.setTextColor(pal.textFaint);
        LinearLayout.LayoutParams countParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countParams.topMargin = Ui.dp(this, 2);
        names.addView(count, countParams);

        LinearLayout.LayoutParams namesParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        namesParams.leftMargin = Ui.dp(this, 12);
        header.addView(names, namesParams);
        box.addView(header);

        final LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        fillFolderGrid(grid, folder, dialog, count);

        // Renaming, moving or pulling an app out keeps the card open and simply
        // redraws the grid, so the folder never blinks shut and back open.
        folderRefresh = new Runnable() {
            @Override
            public void run() {
                if (repo.folderById(folder.id) == null) {
                    dialog.dismiss();
                    return;
                }
                fillFolderGrid(grid, folder, dialog, count);
                staggerFolderGrid(grid);
            }
        };
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dismissed) {
                folderRefresh = null;
                cancelFolderDrag();
            }
        });

        ScrollView scroller = new ScrollView(this);
        scroller.setClipToPadding(false);
        scroller.addView(grid, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scrollerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scrollerParams.topMargin = Ui.dp(this, 14);
        // Four rows fit comfortably; a bigger folder scrolls inside the card instead of
        // running off the bottom of the screen.
        int rows = (folder.apps.size() + FOLDER_COLUMNS - 1) / FOLDER_COLUMNS;
        // The grid may scroll rather than grow the card past the bottom of the screen: the drop
        // tray below it needs its room too.
        int cap = Math.max(Ui.dp(this, 90) * 2,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.40f));
        scrollerParams.height = Math.min(Ui.dp(this, 90) * rows, cap);
        box.addView(scroller, scrollerParams);

        TextView hint = new TextView(this);
        hint.setText(R.string.folder_hint);
        hint.setTextSize(11f);
        hint.setTextColor(pal.textFaint);
        hint.setLineSpacing(Ui.dp(this, 1), 1f);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = Ui.dp(this, 12);
        box.addView(hint, hintParams);
        Fx.rise(hint, 200L, 6);

        // A shelf at the bottom of the card: dragging an app onto it pulls that app out of the
        // folder and puts it straight back on the home screen.
        final LinearLayout tray = new LinearLayout(this);
        tray.setOrientation(LinearLayout.HORIZONTAL);
        tray.setGravity(Gravity.CENTER);
        tray.setPadding(Ui.dp(this, 12), Ui.dp(this, 13), Ui.dp(this, 12), Ui.dp(this, 13));
        setFolderTray(tray, false);
        TextView trayLabel = new TextView(this);
        trayLabel.setText(R.string.folder_drop_home);
        trayLabel.setTextSize(12f);
        trayLabel.setTextColor(pal.textDim);
        trayLabel.setGravity(Gravity.CENTER);
        tray.addView(trayLabel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        tray.setOnDragListener(new View.OnDragListener() {
            @Override
            public boolean onDrag(View view, DragEvent event) {
                switch (event.getAction()) {
                    case DragEvent.ACTION_DRAG_STARTED:
                        return folderDragEntry != null;
                    case DragEvent.ACTION_DRAG_ENTERED:
                        setFolderTray(tray, true);
                        return true;
                    case DragEvent.ACTION_DRAG_EXITED:
                        setFolderTray(tray, false);
                        return true;
                    case DragEvent.ACTION_DROP:
                        setFolderTray(tray, false);
                        dropFolderToHome(folder);
                        return true;
                    case DragEvent.ACTION_DRAG_ENDED:
                        setFolderTray(tray, false);
                        return true;
                    default:
                        return false;
                }
            }
        });
        LinearLayout.LayoutParams trayParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trayParams.topMargin = Ui.dp(this, 12);
        box.addView(tray, trayParams);
        Fx.rise(tray, 170L, 6);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        TextView rename = dialogButton(getString(R.string.action_rename_folder), false);
        rename.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showRenameFolderDialog(folder);
            }
        });
        actions.addView(rename, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView remove = dialogButton(getString(R.string.action_remove_folder), true);
        remove.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                repo.deleteFolder(folder);
                repo.saveLayout(prefs);
                rebuildHome();
                Toast.makeText(MainActivity.this, R.string.folder_removed, Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams removeParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        removeParams.leftMargin = Ui.dp(this, 8);
        actions.addView(remove, removeParams);

        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = Ui.dp(this, 18);
        box.addView(actions, actionsParams);

        showSheet(dialog, box, false, R.style.FolderAnimation);
        staggerFolderGrid(grid);
    }

    private String folderCount(int count) {
        return count == 1 ? getString(R.string.folder_app_one)
                : getString(R.string.folder_app_many, count);
    }

    /**
     * Lays the folder's apps out four to a row. It also runs after an app is pulled out, so the
     * card stays open and simply closes the gap instead of dismissing and reopening itself.
     */
    private void fillFolderGrid(final LinearLayout grid, final AppRepo.Folder folder,
                                final Dialog dialog, final TextView count) {
        grid.removeAllViews();
        count.setText(folderCount(folder.apps.size()));
        if (folder.apps.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.folder_empty);
            empty.setTextSize(14f);
            empty.setTextColor(pal.textDim);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 16));
            grid.addView(empty);
            return;
        }
        for (int start = 0; start < folder.apps.size(); start += FOLDER_COLUMNS) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int column = 0; column < FOLDER_COLUMNS; column++) {
                int index = start + column;
                LinearLayout.LayoutParams cellParams = new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (column > 0) {
                    cellParams.leftMargin = Ui.dp(this, 4);
                }
                if (index < folder.apps.size()) {
                    row.addView(buildFolderCell(folder, index, folder.apps.get(index),
                            dialog, grid, count), cellParams);
                } else {
                    // Spacers keep a short last row aligned with the rows above it.
                    row.addView(new View(this), cellParams);
                }
            }
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.topMargin = Ui.dp(this, 6);
            grid.addView(row, rowParams);
        }
    }

    private View buildFolderCell(final AppRepo.Folder folder, final int index,
                                 final AppEntry entry, final Dialog dialog,
                                 final LinearLayout grid, final TextView count) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setClickable(true);
        cell.setFocusable(true);
        cell.setPadding(Ui.dp(this, 3), Ui.dp(this, 6), Ui.dp(this, 3), Ui.dp(this, 6));
        cell.setBackground(Ui.ripple(Color.TRANSPARENT, Ui.dp(this, 18), pal.ripple));
        cell.setContentDescription(entry.label);

        ImageView icon = new ImageView(this);
        icon.setImageDrawable(entry.icon());
        icon.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        icon.setBackground(Ui.round(pal.tileBg,
                Ui.tileRadius(this, prefs.tileShape(), tileDp + 4)));
        cell.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, tileDp + 4),
                Ui.dp(this, tileDp + 4)));

        TextView label = new TextView(this);
        label.setText(entry.label);
        label.setTextSize(labelSp);
        label.setTextColor(pal.textDim);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = Ui.dp(this, 5);
        cell.addView(label, labelParams);

        cell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (folderDragEntry != null) {
                    return;
                }
                // The tile swells towards the screen before the app takes over, so a
                // tap reads as the app growing out of the folder instead of a cut.
                v.animate().cancel();
                v.animate().scaleX(1.12f).scaleY(1.12f).alpha(0.8f).setDuration(120L)
                        .setInterpolator(Fx.ease()).start();
                v.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        launch(entry);
                    }
                }, 140L);
            }
        });
        cell.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                beginFolderDrag(v, folder, index);
                return true;
            }
        });
        // Hovering a dragged app over another tile marks the place it would land in.
        cell.setOnDragListener(new View.OnDragListener() {
            @Override
            public boolean onDrag(View view, DragEvent event) {
                switch (event.getAction()) {
                    case DragEvent.ACTION_DRAG_STARTED:
                        return folderDragEntry != null;
                    case DragEvent.ACTION_DRAG_ENTERED:
                        folderDragTarget = index;
                        if (index != folderDragFrom) {
                            folderDragMoved = true;
                        }
                        markFolderCell(view, true);
                        return true;
                    case DragEvent.ACTION_DRAG_EXITED:
                        markFolderCell(view, false);
                        return true;
                    case DragEvent.ACTION_DRAG_ENDED:
                        markFolderCell(view, false);
                        finishFolderDrag();
                        return true;
                    default:
                        return false;
                }
            }
        });
        return cell;
    }

    /** Lifts one app of a folder so it can be dropped in another place inside it. */
    private void beginFolderDrag(View view, AppRepo.Folder folder, int index) {
        if (folderDragEntry != null || index < 0 || index >= folder.apps.size()) {
            return;
        }
        folderDragFolder = folder;
        folderDragEntry = folder.apps.get(index);
        folderDragFrom = index;
        folderDragTarget = index;
        folderDragMoved = false;
        folderDragEnded = false;
        folderDragSource = view;
        Fx.lift(view);
        try {
            ClipData data = ClipData.newPlainText("Epic OS", folderDragEntry.label);
            View.DragShadowBuilder shadow = new View.DragShadowBuilder(view);
            view.startDragAndDrop(data, shadow, null, 0);
        } catch (Throwable t) {
            cancelFolderDrag();
        }
    }

    private void cancelFolderDrag() {
        View source = folderDragSource;
        folderDragSource = null;
        folderDragFolder = null;
        folderDragEntry = null;
        folderDragFrom = -1;
        folderDragTarget = -1;
        folderDragMoved = false;
        if (source != null) {
            Fx.drop(source);
        }
    }

    /**
     * A released folder drag either moves the app to where it was dropped, or - when the
     * tile was only held and let go - opens that app's options.
     */
    private void finishFolderDrag() {
        if (folderDragEnded) {
            return;
        }
        folderDragEnded = true;
        AppRepo.Folder folder = folderDragFolder;
        AppEntry entry = folderDragEntry;
        int from = folderDragFrom;
        int to = folderDragTarget;
        boolean moved = folderDragMoved;
        cancelFolderDrag();
        if (folder == null || entry == null) {
            return;
        }
        if (moved) {
            if (repo.moveInFolder(folder, from, to)) {
                repo.saveLayout(prefs);
                rebuildHome();
                Fx.reform(favoritesGrid);
                if (folderRefresh != null) {
                    folderRefresh.run();
                }
            }
            return;
        }
        showAppMenu(entry, WHERE_FOLDER, from, folder);
    }

    /** The tile under a dragged app leans towards it and wears the accent colour. */
    private void markFolderCell(View cell, boolean active) {
        Fx.mark(cell, active);
        cell.setBackground(active
                ? Ui.roundStroke(Theme.alpha(pal.accent, 42), Ui.dp(this, 18),
                        Ui.dp(this, 2), pal.accent)
                : Ui.ripple(Color.TRANSPARENT, Ui.dp(this, 18), pal.ripple));
    }

    /** The drop tray tints and lifts while an app hovers over it. */
    private void setFolderTray(View tray, boolean active) {
        Fx.mark(tray, active);
        tray.setBackground(active
                ? Ui.roundStroke(Theme.alpha(pal.accent, 46), Ui.dp(this, 14), Ui.dp(this, 2),
                        pal.accent)
                : Ui.roundStroke(Theme.alpha(pal.stroke, 22), Ui.dp(this, 14), Ui.dp(this, 1),
                        Theme.alpha(pal.stroke, 85)));
    }

    /**
     * A folder app released over the tray leaves the folder and lands on the first home screen
     * with a free slot. The folder card stays open unless that was the last app inside it.
     */
    private void dropFolderToHome(final AppRepo.Folder folder) {
        AppRepo.Folder open = folderDragFolder != null ? folderDragFolder : folder;
        AppEntry entry = folderDragEntry;
        if (entry == null || open == null) {
            return;
        }
        // The tray took the release: the tiles must not also read it as a reorder.
        folderDragEnded = true;
        cancelFolderDrag();
        int page = repo.releaseFromFolder(open, entry);
        repo.saveLayout(prefs);
        rebuildHome();
        rebuildDock();
        Fx.reform(favoritesGrid);
        if (page >= 0 && page != currentPage) {
            goToPage(page);
        }
        Toast.makeText(this, getString(R.string.folder_moved_out, entry.label),
                Toast.LENGTH_SHORT).show();
        if (folderRefresh != null) {
            folderRefresh.run();
        }
    }

    /** The tiles come up in a short wave once the card is on screen. */
    private void staggerFolderGrid(final LinearLayout grid) {
        int index = 0;
        for (int i = 0; i < grid.getChildCount(); i++) {
            View row = grid.getChildAt(i);
            if (!(row instanceof LinearLayout)) {
                continue;
            }
            LinearLayout cells = (LinearLayout) row;
            for (int c = 0; c < cells.getChildCount(); c++) {
                View cell = cells.getChildAt(c);
                if (cell.getContentDescription() != null) {
                    Fx.rise(cell, 70L + Math.min(index, 12) * 20L, 8);
                    index++;
                }
            }
        }
    }


    private void showFolderMenu(final AppRepo.Folder folder) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox();
        addSectionLabel(box, folder.name);
        addSheetRow(box, getString(R.string.action_open), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showFolder(folder);
            }
        });
        addSheetRow(box, getString(R.string.action_rename_folder), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showRenameFolderDialog(folder);
            }
        });
        final boolean lockedFolder = prefs.folderLocked(folder.id);
        addSheetRow(box,
                getString(lockedFolder ? R.string.action_unlock_folder : R.string.action_lock_folder),
                false, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        if (lockedFolder) {
                            prefs.setFolderLocked(folder.id, false);
                            refreshLockedTiles();
                            Toast.makeText(MainActivity.this, R.string.folder_unlocked,
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        requirePassword(new Runnable() {
                            @Override
                            public void run() {
                                prefs.setFolderLocked(folder.id, true);
                                refreshLockedTiles();
                                Toast.makeText(MainActivity.this, R.string.folder_locked,
                                        Toast.LENGTH_SHORT).show();
                            }
                        });
                    }
                });
        addSheetRow(box, getString(R.string.action_remove_folder), true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                repo.deleteFolder(folder);
                repo.saveLayout(prefs);
                rebuildHome();
                Toast.makeText(MainActivity.this, R.string.folder_removed, Toast.LENGTH_SHORT).show();
            }
        });
        int[] at = repo.folderSlot(folder);
        if (at != null) {
            addPageRows(box, dialog, at[0], at[1]);
        }
        showSheet(dialog, box, false);
    }

    private void showFolderPicker(final AppEntry entry, final int slotIndex) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox();
        addSectionLabel(box, getString(R.string.action_put_in_folder));

        List<AppRepo.Folder> folders = repo.folders();
        for (int i = 0; i < folders.size(); i++) {
            final AppRepo.Folder folder = folders.get(i);
            addSheetRow(box, folder.name, false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    repo.moveToFolder(folder, entry);
                    repo.saveLayout(prefs);
                    rebuildHome();
                }
            });
        }

        addSheetRow(box, getString(R.string.action_new_folder), true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showNewFolderDialog(entry, slotIndex);
            }
        });
        showSheet(dialog, box, false);
    }

    private interface TextCallback {
        void onText(String text);
    }

    private void promptText(int titleRes, int hintRes, String initial, final TextCallback callback) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox();

        TextView title = new TextView(this);
        title.setText(titleRes);
        title.setTextSize(19f);
        title.setTextColor(pal.text);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        box.addView(title);

        final EditText input = new EditText(this);
        input.setText(initial == null ? "" : initial);
        input.setSingleLine(true);
        input.setSelectAllOnFocus(true);
        input.setTextSize(16f);
        input.setTextColor(pal.text);
        input.setHintTextColor(pal.textFaint);
        input.setHint(hintRes);
        input.setBackground(Ui.round(pal.card, Ui.dp(this, 16)));
        input.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        inputParams.topMargin = Ui.dp(this, 12);
        box.addView(input, inputParams);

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
        TextView save = dialogButton(getString(R.string.action_save), true);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = input.getText().toString().trim();
                dialog.dismiss();
                callback.onText(text);
            }
        });

        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cancelParams.rightMargin = Ui.dp(this, 8);
        actions.addView(cancel, cancelParams);
        actions.addView(save, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(actions, actionsParams);

        showSheet(dialog, box, false);
    }

    private void showNewFolderDialog(final AppEntry entry, final int slotIndex) {
        promptText(R.string.action_new_folder, R.string.folder_name_hint, "", new TextCallback() {
            @Override
            public void onText(String text) {
                String name = TextUtils.isEmpty(text)
                        ? getString(R.string.folder_name_default, repo.folders().size() + 1)
                        : text;
                repo.createFolder(name, currentPage, slotIndex, entry);
                repo.saveLayout(prefs);
                rebuildHome();
            }
        });
    }

    private void showRenameFolderDialog(final AppRepo.Folder folder) {
        promptText(R.string.action_rename_folder, R.string.folder_name_hint, folder.name,
                new TextCallback() {
                    @Override
                    public void onText(String text) {
                        if (TextUtils.isEmpty(text)) {
                            return;
                        }
                        repo.renameFolder(folder, text);
                        repo.saveLayout(prefs);
                        rebuildHome();
                    }
                });
    }

    private void openCropEditor() {
        if (settingsDialog != null) {
            settingsDialog.dismiss();
            settingsDialog = null;
        }
        if (prefs.wallpaperMode() != Prefs.BG_CUSTOM || TextUtils.isEmpty(prefs.wallpaperUri())) {
            Toast.makeText(this, R.string.wallpaper_pick_first, Toast.LENGTH_SHORT).show();
            pickWallpaper();
            return;
        }
        try {
            startActivityForResult(new Intent(this, WallpaperCropActivity.class),
                    REQUEST_CROP_WALLPAPER);
        } catch (Throwable t) {
            Toast.makeText(this, R.string.wallpaper_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void refreshDefaultBanner() {
        boolean isDefault = isDefaultHome();
        int want = isDefault || bannerDismissed ? View.GONE : View.VISIBLE;
        if (defaultBanner.getVisibility() == want) {
            return;
        }
        defaultBanner.setVisibility(want);
        scheduleFit();
    }

    private boolean isDefaultHome() {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo info = getPackageManager()
                    .resolveActivity(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            return info != null && info.activityInfo != null
                    && getPackageName().equals(info.activityInfo.packageName);
        } catch (Throwable t) {
            return true;
        }
    }

    private void openHomeSettings() {
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable first) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Throwable second) {
                Toast.makeText(this, R.string.home_settings_hint, Toast.LENGTH_LONG).show();
            }
        }
    }
}
