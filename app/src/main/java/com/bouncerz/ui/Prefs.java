package com.bouncerz.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.text.format.DateFormat;

import java.util.HashSet;
import java.util.Set;

/** Small SharedPreferences wrapper for layout, appearance and per-app overrides. */
public final class Prefs {

    /** No image behind the icons, just the accent gradient. */
    public static final int BG_GRADIENT = 0;
    /** Use whatever the phone's wallpaper is. */
    public static final int BG_SYSTEM = 1;
    /** Use an image picked by the user. */
    public static final int BG_CUSTOM = 2;
    /** The wallpaper Epic ships with, drawn behind home until another one is picked. */
    public static final int BG_DEFAULT = 3;

    private static final String FILE = "bouncerz_settings";

    /** Where the launcher looks for latest.json unless the user sets their own link. */
    public static final String DEFAULT_UPDATE_FEED =
            "https://site-c0714dc1eddf490f93214697617b6e06.freebuff.page/latest.json";
    private static final String HIDDEN_KEY = "hiddenApps";
    private static final String USED_PREFIX = "used:";
    private static final String LABEL_PREFIX = "label:";
    private static final String ICON_PREFIX = "icon:";
    private static final String ICON_ZOOM = "iconZoom:";
    private static final String ICON_OFFSET_X = "iconX:";
    private static final String ICON_OFFSET_Y = "iconY:";

    private final Context context;
    private final SharedPreferences sp;

    public Prefs(Context context) {
        this.context = context.getApplicationContext();
        this.sp = this.context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** The accent colour picked on the wheel, as an opaque ARGB value. */
    public int accentColor() {
        if (sp.contains("accentColor")) {
            return sp.getInt("accentColor", Theme.ACCENTS[0]);
        }
        // Older builds stored an index into the preset list.
        return Theme.accent(sp.getInt("accent", 0));
    }

    public void setAccentColor(int color) {
        sp.edit().putInt("accentColor", 0xFF000000 | color).apply();
    }

    // --------------------------------------------------------------- updates

    /** The built-in feed. There is nothing for the user to set up. */
    public String updateFeed() {
        return DEFAULT_UPDATE_FEED;
    }

    /** Whether the launcher checks the feed on its own. */
    public boolean updateChecks() {
        return sp.getBoolean("updateChecks", true);
    }

    public void setUpdateChecks(boolean value) {
        sp.edit().putBoolean("updateChecks", value).apply();
    }

    public long lastUpdateCheck() {
        return sp.getLong("lastUpdateCheck", 0L);
    }

    public void setLastUpdateCheck(long time) {
        sp.edit().putLong("lastUpdateCheck", time).apply();
    }

    /** Version the user asked not to be reminded about again. */
    /** DownloadManager id of an update download in flight, -1 when there is none. */
    public long pendingDownload() {
        return sp.getLong("pendingDownload", -1L);
    }

    public void setPendingDownload(long id) {
        sp.edit().putLong("pendingDownload", id).apply();
    }

    /** 0 idle, 1 downloading, 2 ready, 3 waiting for install permission, 4 failed. */
    public int updateStage() {
        return sp.getInt("updateStage", 0);
    }

    public void setUpdateStage(int stage) {
        sp.edit().putInt("updateStage", Math.max(0, stage)).apply();
    }

    /** Version the stored update stage belongs to. */
    public int updateVersionCode() {
        return sp.getInt("updateVersionCode", 0);
    }

    public void setUpdateVersionCode(int code) {
        sp.edit().putInt("updateVersionCode", code).apply();
    }

    public String updateVersionName() {
        return sp.getString("updateVersionName", "");
    }

    public void setUpdateVersionName(String name) {
        sp.edit().putString("updateVersionName", name == null ? "" : name).apply();
    }

    /** APK link of the update in flight, so it can still be installed by hand. */
    public String updateApkUrl() {
        return sp.getString("updateApkUrl", "");
    }

    public void setUpdateApkUrl(String url) {
        sp.edit().putString("updateApkUrl", url == null ? "" : url).apply();
    }

    public int skippedUpdate() {
        return sp.getInt("skippedUpdate", 0);
    }

    public void setSkippedUpdate(int versionCode) {
        sp.edit().putInt("skippedUpdate", versionCode).apply();
    }

    public boolean clock24() {
        return sp.getBoolean("clock24", DateFormat.is24HourFormat(context));
    }

    public void setClock24(boolean value) {
        sp.edit().putBoolean("clock24", value).apply();
    }

    public boolean light() {
        return sp.getBoolean("light", false);
    }

    public void setLight(boolean value) {
        sp.edit().putBoolean("light", value).apply();
    }

    /** Background choice; migrates the v1 on/off flag if it is still around. */
    public int wallpaperMode() {
        if (sp.contains("wallpaperMode")) {
            return sp.getInt("wallpaperMode", BG_DEFAULT);
        }
        return sp.getBoolean("wallpaper", false) ? BG_SYSTEM : BG_DEFAULT;
    }

    public void setWallpaperMode(int mode) {
        SharedPreferences.Editor editor = sp.edit().putInt("wallpaperMode", mode);
        if (mode != BG_DEFAULT) {
            // Leaving the bundled background lets it go to the phone's wallpaper again the next
            // time it is chosen.
            editor.remove("defaultSystemWallpaper");
        }
        editor.apply();
    }

    /** True once the bundled wallpaper has been written to the phone's own wallpaper. */
    public boolean defaultSystemWallpaperDone() {
        return sp.getBoolean("defaultSystemWallpaper", false);
    }

    public void setDefaultSystemWallpaperDone(boolean value) {
        sp.edit().putBoolean("defaultSystemWallpaper", value).apply();
    }

    /** Content URI of the user's chosen background image, or null. */
    public String wallpaperUri() {
        return sp.getString("wallpaperUri", null);
    }

    public void setWallpaperUri(String uri) {
        sp.edit().putString("wallpaperUri", uri).apply();
    }

    /** Accent tint strength over the wallpaper, 0-85 %. */
    public int wallpaperTint() {
        return sp.getInt("wallpaperTint", 25);
    }

    public void setWallpaperTint(int percent) {
        sp.edit().putInt("wallpaperTint", Math.max(0, Math.min(85, percent))).apply();
    }

    /** Push background + tint to the phone's real wallpaper automatically. */
    public boolean autoSystemWallpaper() {
        return sp.getBoolean("autoSystemWallpaper", true);
    }

    /** Whether the torch was left lit the last time quick controls used it. */
    public boolean torchOn() {
        return sp.getBoolean("torchOn", false);
    }

    public void setTorchOn(boolean value) {
        sp.edit().putBoolean("torchOn", value).apply();
    }

    public void setAutoSystemWallpaper(boolean value) {
        sp.edit().putBoolean("autoSystemWallpaper", value).apply();
    }

    public boolean showBattery() {
        return sp.getBoolean("battery", true);
    }

    public void setShowBattery(boolean value) {
        sp.edit().putBoolean("battery", value).apply();
    }

    /** 0 = rounded, 1 = circle, 2 = squircle. */
    public int tileShape() {
        return sp.getInt("tileShape", 0);
    }

    public void setTileShape(int value) {
        sp.edit().putInt("tileShape", value).apply();
    }

    /** Home icon density: 0 compact, 1 balanced, 2 roomy. */
    public int homeDensity() {
        return sp.getInt("homeDensity", 1);
    }

    public void setHomeDensity(int value) {
        sp.edit().putInt("homeDensity", Math.max(0, Math.min(2, value))).apply();
    }

    /** Packed package names, or null when no layout was saved yet. */
    public String dockLayout() {
        return sp.getString("dock", null);
    }

    public void setDockLayout(String packed) {
        sp.edit().putString("dock", packed == null ? "" : packed).apply();
    }

    public String homeLayout() {
        return sp.getString("home", null);
    }

    public void setHomeLayout(String packed) {
        sp.edit().putString("home", packed == null ? "" : packed).apply();
    }

    /** JSON of the home pages (apps + folders), or null before the first save. */
    public String homePages() {
        return sp.getString("homePages", null);
    }

    public void setHomePages(String json) {
        sp.edit().putString("homePages", json == null ? "" : json).apply();
    }

    /** The home page the user was looking at last. */
    public int homePage() {
        return sp.getInt("homePage", 0);
    }

    public void setHomePage(int page) {
        sp.edit().putInt("homePage", Math.max(0, page)).apply();
    }

    // -------------------------------------------------- background crop / zoom

    /** Extra zoom on top of the fill-the-screen scale; 1 = no extra zoom. */
    public float cropZoom() {
        return sp.getFloat("cropZoom", 1f);
    }

    /** Pan as a fraction of the screen width / height. */
    public float cropOffsetX() {
        return sp.getFloat("cropOffsetX", 0f);
    }

    public float cropOffsetY() {
        return sp.getFloat("cropOffsetY", 0f);
    }

    public void setCrop(float zoom, float offsetX, float offsetY) {
        sp.edit()
                .putFloat("cropZoom", Math.max(1f, Math.min(5f, zoom)))
                .putFloat("cropOffsetX", offsetX)
                .putFloat("cropOffsetY", offsetY)
                .apply();
    }

    public void resetCrop() {
        setCrop(1f, 0f, 0f);
    }

    // ------------------------------------------------------ per-app overrides

    public String customLabel(String pkg) {
        return sp.getString(LABEL_PREFIX + pkg, null);
    }

    public void setCustomLabel(String pkg, String label) {
        SharedPreferences.Editor editor = sp.edit();
        if (label == null || label.length() == 0) {
            editor.remove(LABEL_PREFIX + pkg);
        } else {
            editor.putString(LABEL_PREFIX + pkg, label);
        }
        editor.apply();
    }

    public String customIcon(String pkg) {
        return sp.getString(ICON_PREFIX + pkg, null);
    }

    public void setCustomIcon(String pkg, String uri) {
        SharedPreferences.Editor editor = sp.edit();
        if (uri == null || uri.length() == 0) {
            editor.remove(ICON_PREFIX + pkg);
            editor.remove(ICON_ZOOM + pkg);
            editor.remove(ICON_OFFSET_X + pkg);
            editor.remove(ICON_OFFSET_Y + pkg);
        } else {
            editor.putString(ICON_PREFIX + pkg, uri);
        }
        editor.apply();
    }

    /** How the picked picture sits inside the round icon; 1 means it fills the circle. */
    public float iconZoom(String pkg) {
        return sp.getFloat(ICON_ZOOM + pkg, 1f);
    }

    public float iconOffsetX(String pkg) {
        return sp.getFloat(ICON_OFFSET_X + pkg, 0f);
    }

    public float iconOffsetY(String pkg) {
        return sp.getFloat(ICON_OFFSET_Y + pkg, 0f);
    }

    public void setIconCrop(String pkg, float zoom, float offsetX, float offsetY) {
        sp.edit()
                .putFloat(ICON_ZOOM + pkg, Math.max(1f, Math.min(5f, zoom)))
                .putFloat(ICON_OFFSET_X + pkg, Math.max(-1f, Math.min(1f, offsetX)))
                .putFloat(ICON_OFFSET_Y + pkg, Math.max(-1f, Math.min(1f, offsetY)))
                .apply();
    }

    public void clearIconCrop(String pkg) {
        sp.edit()
                .remove(ICON_ZOOM + pkg)
                .remove(ICON_OFFSET_X + pkg)
                .remove(ICON_OFFSET_Y + pkg)
                .apply();
    }

    public boolean hasCustomization(String pkg) {
        return sp.contains(LABEL_PREFIX + pkg) || sp.contains(ICON_PREFIX + pkg);
    }

    public void clearAppCustomizations() {
        SharedPreferences.Editor editor = sp.edit();
        for (String key : sp.getAll().keySet()) {
            if (key.startsWith(LABEL_PREFIX) || key.startsWith(ICON_PREFIX)
                    || key.startsWith(ICON_ZOOM) || key.startsWith(ICON_OFFSET_X)
                    || key.startsWith(ICON_OFFSET_Y)) {
                editor.remove(key);
            }
        }
        editor.apply();
    }

    // -------------------------------------------------------------- setup

    /** False until the setup screens have been completed once. */
    public boolean setupDone() {
        return sp.getBoolean("setupDone", false);
    }

    public void setSetupDone(boolean value) {
        sp.edit().putBoolean("setupDone", value).apply();
    }

    /**
     * The setup step last shown. Granting a permission sends the reader to the phone's own
     * Settings, and coming back can rebuild the task; this keeps setup where it was.
     */
    public int setupStep() {
        return sp.getInt("setupStep", 0);
    }

    public void setSetupStep(int step) {
        sp.edit().putInt("setupStep", step).apply();
    }

    /** True when the setup tour should explain gestures and quick controls. */
    public boolean tutorialOn() {
        return sp.getBoolean("tutorialOn", true);
    }

    public void setTutorialOn(boolean value) {
        sp.edit().putBoolean("tutorialOn", value).apply();
    }

    /** BCP-47 tag chosen during setup; empty follows the phone's language. */
    public String language() {
        return sp.getString("language", "");
    }

    public void setLanguage(String tag) {
        sp.edit().putString("language", tag == null ? "" : tag).apply();
    }

    // ------------------------------------------------------ password & lock

    private static final String LOCK_SALT = "lockSalt";
    private static final String LOCK_DIGEST = "lockDigest";
    private static final String LOCKED_APPS = "lockedApps";
    private static final String LOCKED_FOLDERS = "lockedFolders";

    /** Salt behind the launcher password, null until one is set. */
    public String lockSalt() {
        return sp.getString(LOCK_SALT, null);
    }

    /** Digest the typed password is checked against, null until one is set. */
    public String lockDigest() {
        return sp.getString(LOCK_DIGEST, null);
    }

    public boolean hasLockPassword() {
        String digest = lockDigest();
        return digest != null && digest.length() > 0;
    }

    /** Stores only a salted digest of the password, never the password itself. */
    public void setLockPassword(String password) {
        String salt = Lock.newSalt();
        sp.edit()
                .putString(LOCK_SALT, salt)
                .putString(LOCK_DIGEST, Lock.hash(salt, password))
                .apply();
    }

    /** Forgets the password, and with it every app and folder it was guarding. */
    public void clearLockPassword() {
        sp.edit()
                .remove(LOCK_SALT)
                .remove(LOCK_DIGEST)
                .remove(LOCKED_APPS)
                .remove(LOCKED_FOLDERS)
                .apply();
    }

    /** Every package currently behind the password. */
    public Set<String> lockedApps() {
        Set<String> stored = sp.getStringSet(LOCKED_APPS, null);
        return stored == null ? new HashSet<String>() : new HashSet<>(stored);
    }

    public boolean locked(String pkg) {
        if (TextUtils.isEmpty(pkg) || !hasLockPassword()) {
            return false;
        }
        Set<String> stored = sp.getStringSet(LOCKED_APPS, null);
        return stored != null && stored.contains(pkg);
    }

    public void setLocked(String pkg, boolean locked) {
        if (TextUtils.isEmpty(pkg)) {
            return;
        }
        Set<String> current = sp.getStringSet(LOCKED_APPS, null) == null
                ? new HashSet<String>() : new HashSet<>(sp.getStringSet(LOCKED_APPS, null));
        boolean changed = locked ? current.add(pkg) : current.remove(pkg);
        if (changed) {
            sp.edit().putStringSet(LOCKED_APPS, current).apply();
        }
    }

    public boolean folderLocked(String id) {
        if (TextUtils.isEmpty(id) || !hasLockPassword()) {
            return false;
        }
        Set<String> stored = sp.getStringSet(LOCKED_FOLDERS, null);
        return stored != null && stored.contains(id);
    }

    public void setFolderLocked(String id, boolean locked) {
        if (TextUtils.isEmpty(id)) {
            return;
        }
        Set<String> current = sp.getStringSet(LOCKED_FOLDERS, null) == null
                ? new HashSet<String>() : new HashSet<>(sp.getStringSet(LOCKED_FOLDERS, null));
        boolean changed = locked ? current.add(id) : current.remove(id);
        if (changed) {
            sp.edit().putStringSet(LOCKED_FOLDERS, current).apply();
        }
    }

    // ---------------------------------------------------------- app drawer

    /** Every package the user hid from the drawer. */
    public Set<String> hiddenApps() {
        Set<String> stored = sp.getStringSet(HIDDEN_KEY, null);
        return stored == null ? new HashSet<String>() : new HashSet<>(stored);
    }

    public boolean hidden(String pkg) {
        if (TextUtils.isEmpty(pkg)) {
            return false;
        }
        Set<String> stored = sp.getStringSet(HIDDEN_KEY, null);
        return stored != null && stored.contains(pkg);
    }

    public void setHidden(String pkg, boolean hide) {
        if (TextUtils.isEmpty(pkg)) {
            return;
        }
        Set<String> current = hiddenApps();
        boolean changed = hide ? current.add(pkg) : current.remove(pkg);
        if (changed) {
            sp.edit().putStringSet(HIDDEN_KEY, current).apply();
        }
    }

    /** 0 = alphabetical, 1 = recently opened first. */
    public int drawerSort() {
        return sp.getInt("drawerSort", 0);
    }

    public void setDrawerSort(int mode) {
        sp.edit().putInt("drawerSort", Math.max(0, Math.min(1, mode))).apply();
    }

    /** When the app was last opened from the launcher, 0 if never. */
    public long appUsedAt(String pkg) {
        return TextUtils.isEmpty(pkg) ? 0L : sp.getLong(USED_PREFIX + pkg, 0L);
    }

    public void touchApp(String pkg) {
        if (!TextUtils.isEmpty(pkg)) {
            sp.edit().putLong(USED_PREFIX + pkg, System.currentTimeMillis()).apply();
        }
    }

    public void reset() {
        sp.edit().clear().apply();
    }

    /** Whether a freshly installed app is put on the home screen automatically. */
    public boolean autoAddApps() {
        return sp.getBoolean("autoAddApps", true);
    }

    public void setAutoAddApps(boolean value) {
        sp.edit().putBoolean("autoAddApps", value).apply();
    }

    /** Newline-separated packages from the last app scan, used to spot new installs. */
    public String knownApps() {
        return sp.getString("knownApps", "");
    }

    public void setKnownApps(String value) {
        sp.edit().putString("knownApps", value).apply();
    }

    /** How far the system's package-change counter has been scanned, 0 if never. */
    public int scanSequence() {
        return sp.getInt("scanSequence", 0);
    }

    public void setScanSequence(int value) {
        sp.edit().putInt("scanSequence", value).apply();
    }
}
