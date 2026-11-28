import io, sys

MAIN = 'app/src/main/java/com/bouncerz/ui/MainActivity.java'
REPO = 'app/src/main/java/com/bouncerz/ui/AppRepo.java'
PREFS = 'app/src/main/java/com/bouncerz/ui/Prefs.java'


def read(path):
    return io.open(path, encoding='utf-8').read()


def write(path, text):
    io.open(path, 'w', encoding='utf-8').write(text)


def cut(text, old, new, path=''):
    if text.count(old) != 1:
        sys.exit('anchor count %d in %s:\n%r' % (text.count(old), path, old[:160]))
    return text.replace(old, new)


# ---------------------------------------------------------------- MainActivity
src = read(MAIN)

if 'import android.os.Build;' not in src:
    src = cut(src, 'import android.content.BroadcastReceiver;\n',
              'import android.content.BroadcastReceiver;\nimport android.os.Build;\n', MAIN)
if 'import android.content.pm.PackageManager;' not in src:
    src = cut(src, 'import android.content.BroadcastReceiver;\n',
              'import android.content.BroadcastReceiver;\nimport android.content.pm.PackageManager;\n', MAIN)

# Receiver: record the change even while the launcher is behind another app.
src = cut(src, """    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            layoutDirty = true;
            handler.removeCallbacks(refreshApps);
            handler.postDelayed(refreshApps, 400L);
        }
    };

    private final Runnable refreshApps = new Runnable() {
        @Override
        public void run() {
            repo.load();
            layoutDirty = false;
            applyTheme(true);
            refreshDrawer();
        }
    };""", """    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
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
    };""", MAIN)

src = cut(src, """    private boolean updateChecking;
""", """    private boolean updateChecking;
    /** True while this activity is on screen; package broadcasts wait for it otherwise. */
    private boolean resumed;
""", MAIN)

src = cut(src, """    protected void onResume() {
        super.onResume();
""", """    protected void onResume() {
        super.onResume();
        resumed = true;
""", MAIN)

# Installs usually finish while a store or browser is in front, which pauses the
# launcher; ask the system what changed instead of trusting a broadcast we missed.
src = cut(src, """        Fx.clearScales(homeContainer);
        if (layoutDirty || repo.all().isEmpty()) {""", """        Fx.clearScales(homeContainer);
        if (!layoutDirty && packagesChangedSinceScan()) {
            layoutDirty = true;
        }
        if (layoutDirty || repo.all().isEmpty()) {""", MAIN)

# The receiver now lives as long as the activity, so stop registering it per resume.
src = cut(src, """
        IntentFilter packages = new IntentFilter();
        packages.addAction(Intent.ACTION_PACKAGE_ADDED);
        packages.addAction(Intent.ACTION_PACKAGE_REMOVED);
        packages.addAction(Intent.ACTION_PACKAGE_CHANGED);
        packages.addAction(Intent.ACTION_PACKAGE_REPLACED);
        packages.addDataScheme("package");
        registerReceiver(packageReceiver, packages);
""", "", MAIN)

src = cut(src, """        setupWindow();
        wireListeners();
""", """        setupWindow();
        wireListeners();
        resumed = true;
        // Registered for the activity's whole life: a download+install happens while a
        // store or browser is on screen, when a resume-only receiver would miss it.
        try {
            registerReceiver(packageReceiver, packageFilter());
        } catch (Throwable ignored) {
            // already registered
        }
""", MAIN)

src = cut(src, """    protected void onPause() {
        super.onPause();
""", """    protected void onPause() {
        super.onPause();
        resumed = false;
""", MAIN)

src = cut(src, """        try {
            unregisterReceiver(packageReceiver);
        } catch (Throwable ignored) {
            // not registered
        }
""", "", MAIN)

src = cut(src, """    @Override
    protected void onNewIntent(Intent intent) {""", """    @Override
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
        try {
            PackageManager.ChangedPackages changed =
                    getPackageManager().getChangedPackages(prefs.scanSequence());
            return changed != null && !changed.getPackageNames().isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {""", MAIN)

write(MAIN, src)

# ---------------------------------------------------------------------- AppRepo
src = read(REPO)
if 'import android.os.Build;' not in src:
    src = cut(src, 'import android.net.Uri;\n', 'import android.net.Uri;\nimport android.os.Build;\n', REPO)

src = cut(src, """        String knownBefore = prefs.knownApps();
""", """        String knownBefore = prefs.knownApps();
        rememberScan(prefs);
""", REPO)

src = cut(src, """    /** Puts apps installed since the last scan on the home screen, once each. */""",
          """    /** Records how far the system's package-change counter has been scanned. */
    private void rememberScan(Prefs prefs) {
        if (Build.VERSION.SDK_INT < 26) {
            return;
        }
        try {
            PackageManager.ChangedPackages changed =
                    context.getPackageManager().getChangedPackages(prefs.scanSequence());
            if (changed != null) {
                prefs.setScanSequence(changed.getSequenceNumber());
            }
        } catch (Throwable ignored) {
            // Some OEM builds refuse the call; the package broadcast still covers installs.
        }
    }

    /** Puts apps installed since the last scan on the home screen, once each. */""", REPO)

write(REPO, src)

# ----------------------------------------------------------------------- Prefs
src = read(PREFS)
src = cut(src, """    public void setKnownApps(String value) {
        sp.edit().putString("knownApps", value).apply();
    }
""", """    public void setKnownApps(String value) {
        sp.edit().putString("knownApps", value).apply();
    }

    /** How far the system's package-change counter has been scanned, 0 if never. */
    public int scanSequence() {
        return sp.getInt("scanSequence", 0);
    }

    public void setScanSequence(int value) {
        sp.edit().putInt("scanSequence", value).apply();
    }
""", PREFS)
write(PREFS, src)

print('patched: installs detected on resume, receiver lives with the activity')
