package com.bouncerz.ui;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.BitmapFactory;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.text.TextUtils;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Reads the installed apps and keeps the paged home screens, folders and dock. */
public final class AppRepo {

    public static final int PAGE_COLUMNS = 4;
    public static final int PAGE_ROWS = 4;
    public static final int PAGE_SLOTS = PAGE_COLUMNS * PAGE_ROWS;
    /** Kept for callers that still talk about "a screenful" of slots. */
    public static final int HOME_SLOTS = PAGE_SLOTS;
    public static final int DOCK_SLOTS = 5;

    private static final String TAG = "EpicApps";
    private static final String SEP = "\u001F";

    /**
     * Apps a fresh home screen starts with, in order. Each entry lists the packages that can
     * stand in for one tile (OEM builds rename a few), and the first installed one is used.
     */
    private static final String[][] STARTER_HOME = {
            {"com.google.android.googlequicksearchbox"},
            {"com.google.android.youtube"},
            {"com.google.android.gm"},
            {"com.google.android.apps.maps"},
            {"com.google.android.apps.photos"},
            {"com.android.vending"},
            {"com.google.android.calendar", "com.samsung.android.calendar"},
            {"com.android.settings"},
    };

    private static final String[][] STARTER_DOCK = {
            {"com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer"},
            {"com.google.android.apps.messaging", "com.android.mms",
                    "com.samsung.android.messaging"},
            {"com.android.chrome"},
            {"com.google.android.GoogleCamera", "com.android.camera",
                    "com.samsung.android.camera"},
    };
    /** Pseudo package for the notepad that ships inside the launcher. */
    public static final String NOTEPAD_PKG = "com.bouncerz.ui.notepad";
    private static final AppRepo INSTANCE = new AppRepo();

    /** A named container of apps living in a single home slot. */
    public static final class Folder {
        public final String id;
        public String name;
        public final List<AppEntry> apps = new ArrayList<>();

        Folder(String id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    /** One home-screen slot: empty, a single app, or a folder. */
    public static final class Slot {
        public AppEntry app;
        public Folder folder;

        public Slot() {
        }

        public Slot(AppEntry app) {
            this.app = app;
        }

        public Slot(Folder folder) {
            this.folder = folder;
        }

        public boolean isEmpty() {
            return app == null && folder == null;
        }
    }

    /** A home screen page; slots are compact, so a page can hold fewer than PAGE_SLOTS. */
    public static final class Page {
        public final List<Slot> slots = new ArrayList<>();

        public boolean isFull() {
            return slots.size() >= PAGE_SLOTS;
        }
    }

    private final List<AppEntry> apps = new ArrayList<>();
    private final Map<String, AppEntry> byPackage = new HashMap<>();
    private final List<AppEntry> dock = new ArrayList<>();
    private final List<Page> pages = new ArrayList<>();
    private final Map<String, Folder> folders = new HashMap<>();
    private final Map<String, Drawable> iconCache = new HashMap<>();
    private Prefs prefsForIcons;
    private Context context;

    private AppRepo() {
    }

    public static AppRepo get(Context context) {
        INSTANCE.context = context.getApplicationContext();
        return INSTANCE;
    }

    private Drawable notepadTile;

    public List<AppEntry> all() {
        return apps;
    }

    public List<AppEntry> dock() {
        return dock;
    }

    public List<Page> pages() {
        if (pages.isEmpty()) {
            pages.add(new Page());
        }
        return pages;
    }

    public Page page(int index) {
        List<Page> all = pages();
        if (index < 0) {
            index = 0;
        }
        if (index >= all.size()) {
            index = all.size() - 1;
        }
        return all.get(index);
    }

    public AppEntry byPackage(String pkg) {
        return byPackage.get(pkg);
    }

    /** True for the tiles Epic ships itself: the notepad and the launcher's own entry. */
    public boolean isBuiltIn(String pkg) {
        if (TextUtils.isEmpty(pkg)) {
            return false;
        }
        if (NOTEPAD_PKG.equals(pkg)) {
            return true;
        }
        return context != null && pkg.equals(context.getPackageName());
    }

    /** Re-reads the launcher app list and rebuilds the saved layout. */
    public synchronized void load() {
        if (context == null) {
            return;
        }
        PackageManager pm = context.getPackageManager();
        Prefs prefs = new Prefs(context);
        String knownBefore = prefs.knownApps();
        rememberScan(prefs);
        Intent intent = new Intent(Intent.ACTION_MAIN, null);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<AppEntry> loaded = new ArrayList<>();
        Map<String, AppEntry> loadedByPackage = new HashMap<>();

        List<ResolveInfo> found;
        try {
            found = pm.queryIntentActivities(intent, 0);
        } catch (Throwable t) {
            Log.w(TAG, "launcher query failed", t);
            found = new ArrayList<>();
        }

        Set<String> seen = new HashSet<>();
        for (ResolveInfo ri : found) {
            if (ri == null || ri.activityInfo == null) {
                continue;
            }
            ActivityInfo ai = ri.activityInfo;
            if (TextUtils.isEmpty(ai.packageName) || !seen.add(ai.packageName)) {
                continue;
            }
            CharSequence label;
            try {
                label = ai.loadLabel(pm);
            } catch (Throwable t) {
                label = null;
            }
            // Icons are decoded when a tile first shows one; the scan stays cheap.
            addEntry(label, ai.packageName, new ComponentName(ai.packageName, ai.name), null,
                    loaded, loadedByPackage);
        }

        if (loadedByPackage.size() <= 2) {
            // Android 11+ package visibility (or an OEM build ignoring the manifest
            // <queries> block) can hide every other app. Walk installed applications
            // that expose a launch intent and merge whatever is visible.
            try {
                List<ApplicationInfo> installed = pm.getInstalledApplications(0);
                for (ApplicationInfo info : installed) {
                    if (info == null || TextUtils.isEmpty(info.packageName)
                            || loadedByPackage.containsKey(info.packageName)) {
                        continue;
                    }
                    Intent launch;
                    try {
                        launch = pm.getLaunchIntentForPackage(info.packageName);
                    } catch (Throwable t) {
                        launch = null;
                    }
                    if (launch == null || launch.getComponent() == null) {
                        continue;
                    }
                    CharSequence label;
                    try {
                        label = info.loadLabel(pm);
                    } catch (Throwable t) {
                        label = null;
                    }
                    addEntry(label, info.packageName, launch.getComponent(), null,
                            loaded, loadedByPackage);
                }
            } catch (Throwable t) {
                Log.w(TAG, "installed-app fallback failed", t);
            }
        }
        Log.i(TAG, "loaded " + loaded.size() + " launchable apps");

        final Collator collator = Collator.getInstance();
        collator.setStrength(Collator.PRIMARY);
        Collections.sort(loaded, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                return collator.compare(a.label, b.label);
            }
        });

        // Apply the user's own names and icons on top of the launcher entries so the
        // home screen and the app drawer always show the same thing.
        // The notepad lives inside this APK, so expose it as a normal app tile.
        addEntry(context.getString(R.string.notepad_title), NOTEPAD_PKG,
                new ComponentName(context, NotesActivity.class), notepadIcon(prefs),
                loaded, loadedByPackage);
        List<AppEntry> display = new ArrayList<>(loaded.size());
        Map<String, AppEntry> displayByPackage = new HashMap<>();
        for (AppEntry base : loaded) {
            // Epic's own tiles ignore custom names and icons from earlier versions.
            boolean builtIn = isBuiltIn(base.pkg);
            String customLabel = builtIn ? null : prefs.customLabel(base.pkg);
            String label = TextUtils.isEmpty(customLabel) ? base.label : customLabel;
            AppEntry entry = builtIn
                    ? new AppEntry(label, base.pkg, base.component, base.icon(), false)
                    : new AppEntry(label, base.pkg, base.component, null, true);
            entry.builtIn = builtIn;
            display.add(entry);
            displayByPackage.put(entry.pkg, entry);
        }
        Collections.sort(display, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                return collator.compare(a.label, b.label);
            }
        });

        apps.clear();
        apps.addAll(display);
        byPackage.clear();
        byPackage.putAll(displayByPackage);

        buildLayout(prefs);
        autoPlaceNewApps(prefs, knownBefore);
    }

    /** Records how far the system's package-change counter has been scanned. */
    private void rememberScan(Prefs prefs) {
        PackageManager pm = context.getPackageManager();
        int since = prefs.scanSequence();
        int sequence = changedSequence(pm, since);
        if (sequence < 0 && since != 0) {
            // A reboot resets the counter, so the stored value can point past the end.
            // Start a fresh session instead of never noticing another install.
            prefs.setScanSequence(0);
            sequence = changedSequence(pm, 0);
        }
        if (sequence >= 0) {
            prefs.setScanSequence(sequence);
        }
    }

    /** The system's package-change counter, 0-based and monotonic for a boot session. */
    static int changedSequence(PackageManager pm, int since) {
        Object changed = changedPackages(pm, since);
        if (changed == null) {
            return -1;
        }
        try {
            Object sequence = changed.getClass().getMethod("getSequenceNumber").invoke(changed);
            return sequence instanceof Integer ? (Integer) sequence : -1;
        } catch (Throwable t) {
            return -1;
        }
    }

    /** True when anything was installed, removed or replaced after {@code since}. */
    static boolean changedSince(PackageManager pm, int since) {
        Object changed = changedPackages(pm, since);
        if (changed == null) {
            // Unknown or too-new sequence: ask for one rescan, which records a fresh one.
            return since != 0;
        }
        try {
            Object names = changed.getClass().getMethod("getPackageNames").invoke(changed);
            return names instanceof List && !((List<?>) names).isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * PackageManager#getChangedPackages, used reflectively: the nested ChangedPackages type
     * is absent from some android.jar builds even though every API 26+ device has it.
     */
    private static Object changedPackages(PackageManager pm, int since) {
        if (Build.VERSION.SDK_INT < 26 || pm == null) {
            return null;
        }
        try {
            return PackageManager.class.getMethod("getChangedPackages", int.class)
                    .invoke(pm, since);
        } catch (Throwable t) {
            return null;
        }
    }

    /** Puts apps installed since the last scan on the home screen, once each. */
    private void autoPlaceNewApps(Prefs prefs, String knownBefore) {
        StringBuilder now = new StringBuilder();
        for (AppEntry entry : apps) {
            if (now.length() > 0) {
                now.append('\n');
            }
            now.append(entry.pkg);
        }
        if (TextUtils.isEmpty(knownBefore)) {
            // First scan on this device: the starter home is already in place, so just
            // remember what exists and start watching for installs from here.
            prefs.setKnownApps(now.toString());
            return;
        }
        Set<String> known = new HashSet<>();
        for (String pkg : TextUtils.split(knownBefore, "\n")) {
            known.add(pkg);
        }
        boolean added = false;
        if (prefs.autoAddApps()) {
            for (AppEntry entry : apps) {
                if (known.contains(entry.pkg) || NOTEPAD_PKG.equals(entry.pkg)) {
                    continue;
                }
                if (isOnHome(entry.pkg) || contains(dock, entry.pkg)) {
                    continue;
                }
                if (addToHome(entry) >= 0) {
                    added = true;
                }
            }
        }
        if (added) {
            saveLayout(prefs);
            Log.i(TAG, "placed newly installed apps on the home screen");
        }
        prefs.setKnownApps(now.toString());
    }

    /** A note tile for the built-in notepad, drawn in the current accent. */
    private Drawable notepadIcon(Prefs prefs) {
        if (notepadTile != null) {
            return notepadTile;
        }
        int size = 192;
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        float radius = size * 0.24f;
        paint.setColor(prefs.light() ? 0xFFEDEFF5 : 0xFF161B24);
        canvas.drawRoundRect(new RectF(0, 0, size, size), radius, radius, paint);

        paint.setColor(0xFF000000 | (prefs.accentColor() & 0xFFFFFF));
        float left = size * 0.26f;
        float right = size * 0.74f;
        float thickness = size * 0.075f;
        float top = size * 0.30f;
        for (int line = 0; line < 3; line++) {
            float width = line == 2 ? (right - left) * 0.55f : right - left;
            canvas.drawRoundRect(new RectF(left, top, left + width, top + thickness),
                    thickness / 2f, thickness / 2f, paint);
            top += size * 0.17f;
        }
        notepadTile = new BitmapDrawable(context.getResources(), bitmap);
        return notepadTile;
    }

    private void addEntry(CharSequence label, String pkg, ComponentName component, Drawable icon,
                                 List<AppEntry> out, Map<String, AppEntry> map) {
        if (TextUtils.isEmpty(pkg) || map.containsKey(pkg)) {
            return;
        }
        CharSequence finalLabel = TextUtils.isEmpty(label) ? pkg : label;
        // A null icon means "load it when a tile asks"; built-ins pass theirs in.
        AppEntry entry = new AppEntry(finalLabel.toString().trim(), pkg, component,
                icon == null ? null : round(icon), icon == null);
        out.add(entry);
        map.put(pkg, entry);
    }

    /**
     * Every icon Epic draws is a circle. Launcher entries come from the package manager as
     * square or adaptive artwork, so they are masked here once instead of per view.
     */
    private Drawable round(Drawable icon) {
        return icon == null ? null : new CircularIcon(icon);
    }

    /** The icon a tile shows: the user's own picture if one is set, else the app's. */
    static Drawable installedIcon(String pkg, ComponentName component) {
        return INSTANCE.resolveInstalledIcon(pkg, component);
    }

    private Drawable resolveInstalledIcon(String pkg, ComponentName component) {
        if (context == null) {
            return null;
        }
        if (prefsForIcons == null) {
            prefsForIcons = new Prefs(context);
        }
        String uriString = prefsForIcons.customIcon(pkg);
        if (!TextUtils.isEmpty(uriString)) {
            float zoom = prefsForIcons.iconZoom(pkg);
            float offsetX = prefsForIcons.iconOffsetX(pkg);
            float offsetY = prefsForIcons.iconOffsetY(pkg);
            String key = pkg + "|" + uriString + "|" + zoom + "," + offsetX + "," + offsetY;
            Drawable cached = iconCache.get(key);
            if (cached != null) {
                return cached;
            }
            Bitmap bitmap = decodeIcon(Uri.parse(uriString));
            if (bitmap != null) {
                // Custom pictures are round too, cropped the way the user lined them up.
                Drawable drawable = new CircularIcon(
                        new BitmapDrawable(context.getResources(), bitmap), zoom, offsetX, offsetY);
                iconCache.put(key, drawable);
                return drawable;
            }
        }
        try {
            return round(context.getPackageManager().getActivityIcon(component));
        } catch (Throwable t) {
            try {
                return round(context.getPackageManager().getApplicationIcon(pkg));
            } catch (Throwable second) {
                return null;
            }
        }
    }

    private Bitmap decodeIcon(Uri uri) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            InputStream probe = context.getContentResolver().openInputStream(uri);
            try {
                BitmapFactory.decodeStream(probe, null, bounds);
            } finally {
                if (probe != null) {
                    probe.close();
                }
            }
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= 192 && bounds.outHeight / (sample * 2) >= 192) {
                sample *= 2;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            InputStream stream = context.getContentResolver().openInputStream(uri);
            try {
                return BitmapFactory.decodeStream(stream, null, options);
            } finally {
                if (stream != null) {
                    stream.close();
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "custom icon decode failed", t);
            return null;
        }
    }

    public void clearIconCache() {
        iconCache.clear();
        notepadTile = null;
    }

    // ------------------------------------------------------------ layout load

    private void buildLayout(Prefs prefs) {
        dock.clear();
        pages.clear();
        folders.clear();
        Set<String> used = new HashSet<>();

        String dockPacked = prefs.dockLayout();
        String homeJson = prefs.homePages();
        String legacyHome = prefs.homeLayout();

        if (dockPacked == null) {
            startStarterLayout();
            saveLayout(prefs);
            return;
        }

        for (String pkg : dockPacked.split(SEP)) {
            AppEntry entry = byPackage.get(pkg);
            if (entry != null && used.add(pkg) && dock.size() < DOCK_SLOTS) {
                dock.add(entry);
            }
        }

        if (homeJson != null && homeJson.length() > 0) {
            readPages(homeJson, used);
        } else if (legacyHome != null) {
            // v1.0 – v1.4 stored a single flat, SEP-joined list of home apps.
            for (String pkg : legacyHome.split(SEP)) {
                AppEntry entry = byPackage.get(pkg);
                if (entry == null || !used.add(pkg)) {
                    continue;
                }
                Page page = lastPageWithRoomOrNew();
                page.slots.add(new Slot(entry));
            }
        } else {
            startStarterLayout();
            saveLayout(prefs);
            return;
        }

        // Keeps an emptied dock usable after an app was uninstalled. A dock that was empty to
        // begin with, or one the user cleared out themselves, is left empty on purpose.
        if (dock.isEmpty() && !TextUtils.isEmpty(dockPacked)) {
            fillFromApps(dock, DOCK_SLOTS, used);
            prefs.setDockLayout(pack(dock));
        }
        tidyPages();
    }

    private void readPages(String json, Set<String> used) {
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject pageObject = array.optJSONObject(i);
                if (pageObject == null) {
                    continue;
                }
                Page page = new Page();
                JSONArray slots = pageObject.optJSONArray("s");
                if (slots != null) {
                    for (int j = 0; j < slots.length() && page.slots.size() < PAGE_SLOTS; j++) {
                        JSONObject slotObject = slots.optJSONObject(j);
                        if (slotObject == null) {
                            continue;
                        }
                        if (slotObject.optInt("e", 0) == 1) {
                            // A gap the user placed an app around; keep the row empty again.
                            page.slots.add(new Slot());
                            continue;
                        }
                        String pkg = slotObject.optString("a", null);
                        if (!TextUtils.isEmpty(pkg)) {
                            AppEntry entry = byPackage.get(pkg);
                            if (entry != null && used.add(pkg)) {
                                page.slots.add(new Slot(entry));
                            }
                            continue;
                        }
                        JSONObject folderObject = slotObject.optJSONObject("f");
                        if (folderObject == null) {
                            continue;
                        }
                        String id = folderObject.optString("i", "");
                        String name = folderObject.optString("n", "");
                        if (TextUtils.isEmpty(id)) {
                            id = UUID.randomUUID().toString();
                        }
                        Folder folder = new Folder(id, TextUtils.isEmpty(name) ? "Folder" : name);
                        JSONArray folderApps = folderObject.optJSONArray("a");
                        if (folderApps != null) {
                            for (int k = 0; k < folderApps.length(); k++) {
                                String folderPkg = folderApps.optString(k, null);
                                if (TextUtils.isEmpty(folderPkg)) {
                                    continue;
                                }
                                AppEntry entry = byPackage.get(folderPkg);
                                if (entry != null) {
                                    folder.apps.add(entry);
                                    used.add(folderPkg);
                                }
                            }
                        }
                        if (!folder.apps.isEmpty()) {
                            folders.put(folder.id, folder);
                            page.slots.add(new Slot(folder));
                        }
                    }
                }
                pages.add(page);
            }
        } catch (Throwable t) {
            Log.w(TAG, "home pages decode failed", t);
            pages.clear();
        }
        // A layout saved on a taller canvas can hold more slots than this build shows; move
        // the surplus onto the next page instead of dropping those apps off the home screen.
        for (int i = 0; i < pages.size(); i++) {
            Page page = pages.get(i);
            while (page.slots.size() > PAGE_SLOTS) {
                Slot overflow = page.slots.remove(page.slots.size() - 1);
                if (overflow.isEmpty()) {
                    continue;
                }
                if (i + 1 >= pages.size()) {
                    pages.add(new Page());
                }
                pages.get(i + 1).slots.add(0, overflow);
            }
        }
        tidyPages();
    }

    private void tidyPages() {
        if (pages.isEmpty()) {
            pages.add(new Page());
        }
        for (int i = pages.size() - 1; i > 0; i--) {
            if (pages.get(i).slots.isEmpty()) {
                pages.remove(i);
            } else {
                break;
            }
        }
    }

    private Page lastPageWithRoomOrNew() {
        for (int i = pages.size() - 1; i >= 0; i--) {
            if (!pages.get(i).isFull()) {
                return pages.get(i);
            }
        }
        Page page = new Page();
        pages.add(page);
        return page;
    }

    /**
     * A brand-new install starts with the apps nearly everyone wants within reach: Google,
     * YouTube, Gmail, Maps, Photos, the Play Store, Calendar and Settings on the first page,
     * and phone, messages, Chrome and camera in the dock. Only packages that are actually
     * installed are placed; everything else waits in the drawer until the user drags it out.
     */
    private void startStarterLayout() {
        dock.clear();
        pages.clear();
        folders.clear();
        Set<String> used = new HashSet<>();
        for (String[] candidates : STARTER_DOCK) {
            AppEntry entry = firstInstalled(candidates, used);
            if (entry != null && dock.size() < DOCK_SLOTS) {
                dock.add(entry);
                used.add(entry.pkg);
            }
        }
        Page page = new Page();
        for (String[] candidates : STARTER_HOME) {
            AppEntry entry = firstInstalled(candidates, used);
            if (entry != null && page.slots.size() < PAGE_SLOTS) {
                page.slots.add(new Slot(entry));
                used.add(entry.pkg);
            }
        }
        pages.add(page);
    }

    /** The first candidate package that is installed and not already placed. */
    private AppEntry firstInstalled(String[] candidates, Set<String> used) {
        for (String pkg : candidates) {
            AppEntry entry = byPackage.get(pkg);
            if (entry != null && !used.contains(pkg)) {
                return entry;
            }
        }
        return null;
    }

    private void fillFromApps(List<AppEntry> target, int max, Set<String> used) {
        for (AppEntry entry : apps) {
            if (target.size() >= max) {
                return;
            }
            if (used.contains(entry.pkg)) {
                continue;
            }
            target.add(entry);
            used.add(entry.pkg);
        }
    }

    // ------------------------------------------------------------- layout save

    public void saveLayout(Prefs prefs) {
        prefs.setDockLayout(pack(dock));
        prefs.setHomePages(toJson());
    }

    public void resetLayout() {
        dock.clear();
        pages.clear();
        folders.clear();
    }

    private String toJson() {
        try {
            JSONArray out = new JSONArray();
            for (Page page : pages) {
                JSONArray slots = new JSONArray();
                for (Slot slot : page.slots) {
                    if (slot == null || slot.isEmpty()) {
                        // Keep the hole: otherwise a tile dropped into a lower row would jump
                        // back up the next time the layout is saved.
                        JSONObject empty = new JSONObject();
                        empty.put("e", 1);
                        slots.put(empty);
                        continue;
                    }
                    JSONObject item = new JSONObject();
                    if (slot.app != null) {
                        item.put("a", slot.app.pkg);
                    } else {
                        JSONArray folderApps = new JSONArray();
                        for (AppEntry entry : slot.folder.apps) {
                            folderApps.put(entry.pkg);
                        }
                        JSONObject folder = new JSONObject();
                        folder.put("i", slot.folder.id);
                        folder.put("n", slot.folder.name);
                        folder.put("a", folderApps);
                        item.put("f", folder);
                    }
                    slots.put(item);
                }
                JSONObject pageObject = new JSONObject();
                pageObject.put("s", slots);
                out.put(pageObject);
            }
            return out.toString();
        } catch (Throwable t) {
            Log.w(TAG, "home pages encode failed", t);
            return "[]";
        }
    }

    // ---------------------------------------------------------------- home add

    /** Adds an app to the first free home slot, creating a page when they are all full. */
    public int addToHome(AppEntry entry) {
        if (entry == null || isOnHome(entry.pkg)) {
            return -1;
        }
        for (int i = 0; i < pages().size(); i++) {
            Page page = pages.get(i);
            // An empty row left by a drag is a free seat, not a hole to skip over.
            for (int j = 0; j < page.slots.size(); j++) {
                if (page.slots.get(j).isEmpty()) {
                    page.slots.set(j, new Slot(entry));
                    return i;
                }
            }
            if (!page.isFull()) {
                page.slots.add(new Slot(entry));
                return i;
            }
        }
        Page page = new Page();
        page.slots.add(new Slot(entry));
        pages.add(page);
        return pages.size() - 1;
    }

    public boolean isOnHome(String pkg) {
        if (TextUtils.isEmpty(pkg)) {
            return false;
        }
        for (Page page : pages()) {
            for (Slot slot : page.slots) {
                if (slot.app != null && pkg.equals(slot.app.pkg)) {
                    return true;
                }
                if (slot.folder != null) {
                    for (AppEntry entry : slot.folder.apps) {
                        if (pkg.equals(entry.pkg)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    public boolean addToDock(AppEntry entry) {
        if (dock.size() >= DOCK_SLOTS || contains(dock, entry.pkg)) {
            return false;
        }
        dock.add(entry);
        return true;
    }

    public void removeFromHome(AppEntry entry) {
        for (Page page : pages()) {
            for (int i = 0; i < page.slots.size(); i++) {
                Slot slot = page.slots.get(i);
                if (slot.app != null && slot.app.pkg.equals(entry.pkg)) {
                    page.slots.remove(i);
                    tidyPages();
                    return;
                }
                if (slot.folder != null) {
                    for (int j = 0; j < slot.folder.apps.size(); j++) {
                        if (slot.folder.apps.get(j).pkg.equals(entry.pkg)) {
                            slot.folder.apps.remove(j);
                            if (slot.folder.apps.isEmpty()) {
                                page.slots.remove(i);
                                folders.remove(slot.folder.id);
                            }
                            tidyPages();
                            return;
                        }
                    }
                }
            }
        }
    }

    public void removeFromDock(AppEntry entry) {
        remove(dock, entry.pkg);
    }

    // ---------------------------------------------------------------- movement

    /** Reorders / moves an app between home slots (same or different page). */
    public void moveHomeToHome(int fromPage, int fromIndex, int toPage, int toIndex) {
        Page source = page(fromPage);
        Page target = page(toPage);
        if (fromIndex < 0 || fromIndex >= source.slots.size()) {
            return;
        }
        Slot slot = source.slots.remove(fromIndex);
        if (slot == null || slot.isEmpty()) {
            return;
        }
        // The drop index is the row the tile was released on, so an empty row below the
        // apps is a real destination: pad the page out to it instead of snapping the tile
        // back to the last filled slot.
        int index = Math.max(0, Math.min(toIndex, PAGE_SLOTS - 1));
        while (target.slots.size() < index) {
            target.slots.add(new Slot());
        }
        target.slots.add(Math.min(index, target.slots.size()), slot);
        while (target.slots.size() > PAGE_SLOTS) {
            Slot overflow = target.slots.remove(target.slots.size() - 1);
            if (overflow.isEmpty()) {
                continue;
            }
            source.slots.add(overflow);
        }
        tidyPages();
    }

    /** Moves an app from a home slot into the dock, swapping places when that slot is taken. */
    public void moveHomeToDock(int fromPage, int fromIndex, int dockIndex) {
        Page source = page(fromPage);
        if (fromIndex < 0 || fromIndex >= source.slots.size()) {
            return;
        }
        Slot slot = source.slots.get(fromIndex);
        if (slot.app == null) {
            return;
        }
        if (dockIndex < dock.size()) {
            AppEntry displaced = dock.set(dockIndex, slot.app);
            source.slots.set(fromIndex, new Slot(displaced));
        } else {
            source.slots.remove(fromIndex);
            dock.add(slot.app);
        }
        tidyPages();
    }

    /**
     * Deletes a home page. Anything still on it is carried over to an earlier page, or to a
     * new page when there is no room, so no app is ever lost. The last page always stays.
     */
    public boolean removePage(int index) {
        List<Page> all = pages();
        if (all.size() <= 1 || index < 0 || index >= all.size()) {
            return false;
        }
        List<Slot> carried = new ArrayList<>();
        for (Slot slot : all.get(index).slots) {
            if (slot != null && !slot.isEmpty()) {
                carried.add(slot);
            }
        }
        all.remove(index);
        for (Slot slot : carried) {
            Page room = null;
            for (Page candidate : all) {
                if (candidate.slots.size() < PAGE_SLOTS) {
                    room = candidate;
                    break;
                }
            }
            if (room == null) {
                room = new Page();
                all.add(room);
            }
            room.slots.add(slot);
        }
        tidyPages();
        return true;
    }

    /** Sends a home slot (app or folder) to the end of another page. */
    public void moveToPage(int fromPage, int fromIndex, int toPage) {
        Page target = page(toPage);
        moveHomeToHome(fromPage, fromIndex, toPage, target.slots.size());
    }

    /** Where a folder sits: {page, slot}, or null when it is not on a home screen. */
    public int[] folderSlot(Folder folder) {
        if (folder == null) {
            return null;
        }
        List<Page> all = pages();
        for (int p = 0; p < all.size(); p++) {
            List<Slot> slots = all.get(p).slots;
            for (int i = 0; i < slots.size(); i++) {
                Slot slot = slots.get(i);
                if (slot.folder != null && slot.folder.id.equals(folder.id)) {
                    return new int[]{p, i};
                }
            }
        }
        return null;
    }

    /** Moves an app from the dock into a home slot, swapping places when that slot is taken. */
    public void moveDockToHome(int dockIndex, int pageIndex, int homeIndex) {
        if (dockIndex < 0 || dockIndex >= dock.size()) {
            return;
        }
        Page page = page(pageIndex);
        AppEntry dragged = dock.get(dockIndex);
        int index = Math.max(0, Math.min(homeIndex, PAGE_SLOTS - 1));
        while (page.slots.size() < index) {
            page.slots.add(new Slot());
        }
        if (index < page.slots.size()) {
            Slot target = page.slots.get(index);
            if (target.folder != null) {
                dock.remove(dockIndex);
                target.folder.apps.add(dragged);
                return;
            }
            if (target.app == null) {
                page.slots.set(index, new Slot(dragged));
                dock.remove(dockIndex);
                tidyPages();
                return;
            }
            page.slots.set(index, new Slot(dragged));
            dock.set(dockIndex, target.app);
            tidyPages();
            return;
        }
        dock.remove(dockIndex);
        page.slots.add(index, new Slot(dragged));
        while (page.slots.size() > PAGE_SLOTS) {
            Page other = lastPageWithRoomOrNew();
            if (other == page) {
                break;
            }
            other.slots.add(page.slots.remove(page.slots.size() - 1));
        }
        tidyPages();
    }

    // ----------------------------------------------------------------- folders

    public List<Folder> folders() {
        return new ArrayList<>(folders.values());
    }

    public Folder folderById(String id) {
        return folders.get(id);
    }

    /** Creates a folder in the given slot, moving {@code entry} into it. */
    public Folder createFolder(String name, int pageIndex, int slotIndex, AppEntry entry) {
        Folder folder = new Folder(UUID.randomUUID().toString(), name);
        folders.put(folder.id, folder);
        if (entry != null) {
            folder.apps.add(entry);
        }
        Page page = page(pageIndex);
        if (slotIndex >= 0 && slotIndex < page.slots.size()) {
            page.slots.set(slotIndex, new Slot(folder));
        } else {
            page.slots.add(new Slot(folder));
        }
        return folder;
    }

    /** Moves an app into a folder, removing it from whatever slot or folder held it. */
    public void moveToFolder(Folder folder, AppEntry entry) {
        if (folder == null || entry == null) {
            return;
        }
        for (AppEntry existing : folder.apps) {
            if (existing.pkg.equals(entry.pkg)) {
                return;
            }
        }
        removeFromHome(entry);
        folder.apps.add(entry);
    }

    public void removeFromFolder(Folder folder, AppEntry entry) {
        if (folder == null || entry == null) {
            return;
        }
        for (int i = 0; i < folder.apps.size(); i++) {
            if (folder.apps.get(i).pkg.equals(entry.pkg)) {
                folder.apps.remove(i);
                break;
            }
        }
        if (folder.apps.isEmpty()) {
            dropFolderSlot(folder);
            folders.remove(folder.id);
        }
    }

    /**
     * Pulls one app out of a folder and puts it back on the first home screen with room.
     * Returns the page it landed on, or -1 when nothing moved.
     */
    public int releaseFromFolder(Folder folder, AppEntry entry) {
        if (folder == null || entry == null || !contains(folder.apps, entry.pkg)) {
            return -1;
        }
        removeFromFolder(folder, entry);
        return addToHome(entry);
    }

    /** pours every app of one folder into another, then drops the now empty folder. */
    public void mergeFolders(Folder source, Folder target) {
        if (source == null || target == null || source.id.equals(target.id)) {
            return;
        }
        for (AppEntry entry : new ArrayList<>(source.apps)) {
            if (!contains(target.apps, entry.pkg)) {
                target.apps.add(entry);
            }
        }
        dropFolderSlot(source);
        folders.remove(source.id);
    }

    /** Moves an app to another place inside a folder; the rest close up around it. */
    public boolean moveInFolder(Folder folder, int from, int to) {
        if (folder == null || from < 0 || from >= folder.apps.size()) {
            return false;
        }
        int target = Math.max(0, Math.min(to, folder.apps.size() - 1));
        if (target == from) {
            return false;
        }
        AppEntry entry = folder.apps.remove(from);
        folder.apps.add(target, entry);
        return true;
    }

    public void renameFolder(Folder folder, String name) {
        if (folder == null || TextUtils.isEmpty(name)) {
            return;
        }
        folder.name = name.trim();
    }

    /** Removes the folder and puts its apps back on the home screens. */
    public void deleteFolder(Folder folder) {
        if (folder == null) {
            return;
        }
        List<AppEntry> released = new ArrayList<>(folder.apps);
        dropFolderSlot(folder);
        folders.remove(folder.id);
        for (AppEntry entry : released) {
            addToHome(entry);
        }
    }

    private void dropFolderSlot(Folder folder) {
        for (Page page : pages()) {
            for (int i = 0; i < page.slots.size(); i++) {
                Slot slot = page.slots.get(i);
                if (slot.folder != null && slot.folder.id.equals(folder.id)) {
                    page.slots.remove(i);
                    tidyPages();
                    return;
                }
            }
        }
    }

    private static boolean contains(List<AppEntry> list, String pkg) {
        for (AppEntry entry : list) {
            if (entry.pkg.equals(pkg)) {
                return true;
            }
        }
        return false;
    }

    private static void remove(List<AppEntry> list, String pkg) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).pkg.equals(pkg)) {
                list.remove(i);
                return;
            }
        }
    }

    private static String pack(List<AppEntry> list) {
        StringBuilder sb = new StringBuilder();
        for (AppEntry entry : list) {
            if (sb.length() > 0) {
                sb.append(SEP);
            }
            sb.append(entry.pkg);
        }
        return sb.toString();
    }
}
