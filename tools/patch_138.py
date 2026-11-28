#!/usr/bin/env python3
"""1.38: updates download themselves, then hand over to the installer, with a live
status bar under the top row and a manual fallback when something goes wrong."""
import io
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def read(rel):
    return io.open(os.path.join(ROOT, rel), encoding="utf-8").read()


def write(rel, text):
    io.open(os.path.join(ROOT, rel), "w", encoding="utf-8").write(text)


def sub(text, old, new, count=1):
    found = text.count(old)
    assert found == count, "expected %d of %r, found %d" % (count, old[:70], found)
    return text.replace(old, new, count)


# ---------------------------------------------------------------- layout
LAYOUT = "app/src/main/res/layout/activity_main.xml"
layout = read(LAYOUT)
layout = sub(layout, """                android:src="@drawable/ic_sliders" />
        </LinearLayout>

        <Space
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="1" />""", """                android:src="@drawable/ic_sliders" />
        </LinearLayout>

        <LinearLayout
            android:id="@+id/updateStatus"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginTop="10dp"
            android:clickable="true"
            android:focusable="true"
            android:gravity="center_vertical"
            android:orientation="horizontal"
            android:paddingLeft="14dp"
            android:paddingTop="9dp"
            android:paddingRight="12dp"
            android:paddingBottom="9dp"
            android:visibility="gone">

            <TextView
                android:id="@+id/updateStatusText"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_weight="1"
                android:textSize="12.5sp" />

            <TextView
                android:id="@+id/updateStatusAction"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:layout_marginLeft="10dp"
                android:paddingLeft="11dp"
                android:paddingTop="5dp"
                android:paddingRight="11dp"
                android:paddingBottom="5dp"
                android:textSize="12sp"
                android:textStyle="bold" />
        </LinearLayout>

        <Space
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="1" />""")
write(LAYOUT, layout)

# ---------------------------------------------------------------- prefs
PREFS = "app/src/main/java/com/bouncerz/ui/Prefs.java"
prefs = read(PREFS)
prefs = sub(prefs, """    public int skippedUpdate() {""", """    /** 0 idle, 1 downloading, 2 ready, 3 waiting for install permission, 4 failed. */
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

    public int skippedUpdate() {""")
write(PREFS, prefs)

# ---------------------------------------------------------------- activity
MAIN = "app/src/main/java/com/bouncerz/ui/MainActivity.java"
main = read(MAIN)

main = sub(main, "    private TextView batteryChip;\n", """    private TextView batteryChip;
    /** The update status strip under the top row; hidden unless an update is in flight. */
    private LinearLayout updateStatusBar;
    private TextView updateStatusText;
    private TextView updateStatusAction;
    private int updatePct = -1;
""")

main = sub(main, "        widgetsButton = (TextView) findViewById(R.id.widgetsButton);\n",
           """        widgetsButton = (TextView) findViewById(R.id.widgetsButton);
        updateStatusBar = (LinearLayout) findViewById(R.id.updateStatus);
        updateStatusText = (TextView) findViewById(R.id.updateStatusText);
        updateStatusAction = (TextView) findViewById(R.id.updateStatusAction);
""")

main = sub(main, """        widgetsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showWidgets();
            }
        });
""", """        widgetsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showWidgets();
            }
        });

        updateStatusBar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showUpdateStatusSheet();
            }
        });
""")

main = sub(main, """        if (rebuild && widgetPageOpen) {
            rebuildWidgetCanvas();
        }
        updateBattery();""", """        if (rebuild && widgetPageOpen) {
            rebuildWidgetCanvas();
        }
        refreshUpdateStatus();
        updateBattery();""")

main = sub(main, """    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
""", """    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
        handler.removeCallbacks(updatePoll);
""")

main = sub(main, """        checkForUpdates(false);
        checkDownloadedUpdate();
""", """        checkForUpdates(false);
        checkDownloadedUpdate();
        refreshUpdateStatus();
""")

start = main.index("    // -------------------------------------------------------------- updates\n")
end = main.index("    // -------------------------------------------------------------- widgets\n")
old_section = main[start:end]
assert "showUpdateSheet" in old_section, "update section moved"

NEW = r'''    // -------------------------------------------------------------- updates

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
                String name = "ZenithOS-" + (TextUtils.isEmpty(info.versionName)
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
                        installDownloadedUpdate(id);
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

    /** Hands the finished APK to the system installer; Android shows its own confirm. */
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
            // Android 8+ asks the user to trust Zenith as an installer once. Keep the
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
                installDownloadedUpdate(id);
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
        updateStatusBar.setVisibility(View.VISIBLE);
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

'''
main = main[:start] + NEW + main[end:]
write(MAIN, main)
print("MainActivity: automatic update download + status strip + manual fallback")

# ---------------------------------------------------------------- strings
STRINGS = {
    "update_status_starting": (
        "Starting the update\u2026",
        "Preparando la actualizaci\u00f3n\u2026",
        "Pr\u00e9paration de la mise \u00e0 jour\u2026",
        "Update wird vorbereitet\u2026"),
    "update_status_downloading": (
        "Downloading update \u00b7 %1$d%%",
        "Descargando la actualizaci\u00f3n \u00b7 %1$d%%",
        "T\u00e9l\u00e9chargement de la mise \u00e0 jour \u00b7 %1$d%%",
        "Update wird geladen \u00b7 %1$d%%"),
    "update_status_ready": (
        "Update %1$s ready to install",
        "Actualizaci\u00f3n %1$s lista para instalar",
        "Mise \u00e0 jour %1$s pr\u00eate \u00e0 installer",
        "Update %1$s bereit zur Installation"),
    "update_status_permission": (
        "Allow installs to finish updating",
        "Permite las instalaciones para terminar la actualizaci\u00f3n",
        "Autorisez les installations pour terminer la mise \u00e0 jour",
        "Installationen erlauben, um das Update abzuschlie\u00dfen"),
    "update_status_failed": (
        "Update failed \u2014 manual install",
        "La actualizaci\u00f3n fall\u00f3: instalaci\u00f3n manual",
        "\u00c9chec de la mise \u00e0 jour : installation manuelle",
        "Update fehlgeschlagen \u2013 manuelle Installation"),
    "update_status_install": ("Install", "Instalar", "Installer", "Installieren"),
    "update_status_allow": ("Allow", "Permitir", "Autoriser", "Erlauben"),
    "update_status_manual": ("Manual", "Manual", "Manuel", "Manuell"),
    "update_status_title": (
        "Update to %1$s",
        "Actualizar a %1$s",
        "Mettre \u00e0 jour vers %1$s",
        "Auf %1$s aktualisieren"),
    "update_install_body": (
        "The new version is downloaded. Android will now ask you to confirm the install, "
        "which replaces this copy of Zenith OS.",
        "La nueva versión ya está descargada. Android te pedirá que confirmes la instalación, "
        "que sustituye esta copia de Zenith OS.",
        "La nouvelle version est téléchargée. Android va vous demander de confirmer "
        "l'installation, qui remplace cette copie de Zenith OS.",
        "Die neue Version ist geladen. Android fragt dich jetzt nach der Bestätigung; die "
        "Installation ersetzt diese Kopie von Zenith OS."),
    "update_manual_body": (
        "The automatic download didn't finish. Install the new version by hand: download "
        "the APK, then open it.",
        "La descarga automática no terminó. Instala la nueva versión a mano: descarga el APK "
        "y ábrelo.",
        "Le téléchargement automatique n'a pas abouti. Installez la nouvelle version à la "
        "main : téléchargez l'APK, puis ouvrez-le.",
        "Der automatische Download wurde nicht fertig. Installiere die neue Version von "
        "Hand: APK herunterladen und öffnen."),
    "action_install_now": (
        "Install now", "Instalar ahora", "Installer maintenant", "Jetzt installieren"),
    "action_install_manually": (
        "Install manually", "Instalar manualmente", "Installer manuellement",
        "Manuell installieren"),
    "action_retry_download": (
        "Download again", "Descargar de nuevo", "T\u00e9l\u00e9charger \u00e0 nouveau",
        "Erneut herunterladen"),
    "action_cancel_download": (
        "Cancel download", "Cancelar descarga", "Annuler le t\u00e9l\u00e9chargement",
        "Download abbrechen"),
    "action_details": ("Details", "Detalles", "D\u00e9tails", "Details"),
    "update_manual_opened": (
        "Opening the download in your browser",
        "Abriendo la descarga en el navegador",
        "Ouverture du t\u00e9l\u00e9chargement dans le navigateur",
        "Download wird im Browser ge\u00f6ffnet"),
    "update_download_cancelled": (
        "Update download cancelled",
        "Descarga de la actualizaci\u00f3n cancelada",
        "T\u00e9l\u00e9chargement de la mise \u00e0 jour annul\u00e9",
        "Update-Download abgebrochen"),
}
LOCALES = ["values", "values-es", "values-fr", "values-de"]


def escape(value):
    return value.replace("&", "&amp;").replace("<", "&lt;").replace("'", "\\'")


for index, folder in enumerate(LOCALES):
    path = "app/src/main/res/%s/strings.xml" % folder
    text = read(path)
    lines = []
    for key in [
        "update_status_starting", "update_status_downloading", "update_status_ready",
        "update_status_permission", "update_status_failed", "update_status_install",
        "update_status_allow", "update_status_manual", "update_status_title",
        "update_install_body", "update_manual_body", "action_install_now",
        "action_install_manually", "action_retry_download", "action_cancel_download",
        "action_details", "update_manual_opened", "update_download_cancelled",
    ]:
        assert ('name="%s"' % key) not in text, (path, key)
        lines.append('    <string name="%s">%s</string>' % (key, escape(STRINGS[key][index])))
    text = sub(text, "</resources>", "\n".join(lines) + "\n</resources>")
    text = text.replace("Zenith OS \u00b7 v1.37", "Zenith OS \u00b7 v1.38")
    write(path, text)
print("strings updated in 4 locales")

# ---------------------------------------------------------------- version
BUILD = "build.sh"
build = read(BUILD)
build = sub(build, 'VERSION_NAME="1.37"', 'VERSION_NAME="1.38"')
build = sub(build, 'VERSION_CODE="41"', 'VERSION_CODE="42"')
write(BUILD, build)

# ---------------------------------------------------------------- readme
README = "README.md"
readme = read(README)
readme = sub(readme, """- Update notices: point Settings -> Tools -> **Update link** at a small latest.json and the
  launcher offers the new build (with **Download update**, **Later** and **Skip this version**)
  after it checks on launch""", """- Self-installing updates: a newer build downloads itself when the launcher checks the
  built-in feed, then Android's own install confirmation appears. A status strip under
  the top row shows the percentage, then *ready to install*; if anything goes wrong it
  turns into **manual install** so the new version can still be fetched and opened by hand""")
readme = sub(readme, """Zenith OS checks its update feed on launch (at most once every 12 hours) and, when a
newer build is published, shows a sheet with the version, the release notes and
**Download update** / **Later** / **Skip this version**. There is nothing to set up and
no link to paste: the feed address is built into the app, and Settings -> Tools carries
only an **Update notifications** switch and a **Check for updates** row for a
manual look (it answers "on the latest version" or opens the update sheet).

Android still asks you to confirm each install, because a sideloaded app cannot silently
replace itself: "Download update" opens the APK link and you tap the downloaded file.""",
"""Zenith OS checks its update feed on launch (at most once every 30 minutes) and, when a
newer build is published, **downloads it by itself** - there is no download prompt. A
status strip appears under the top row and follows the work:

| Strip | Meaning |
| --- | --- |
| *Downloading update · 42%* | the APK is being fetched; tap for details or to cancel |
| *Update 1.38 ready to install* | downloaded; Android's installer opens on its own, tap to reopen it |
| *Allow installs to finish updating* | Android 8+ needs the "install unknown apps" switch once |
| *Update failed — manual install* | the automatic route failed; tap it for **Install manually**, **Download again** or **Skip this version** |

The tap-opened sheet is also where **Install manually** lives: it opens the APK link in
your browser, so you download it and open the file yourself. Nothing to set up, no link
to paste: the feed address is built into the app, and Settings -> Tools carries an **Update
notifications** switch and a **Check for updates** row for a manual look.

Android always asks you to confirm the install - a sideloaded app cannot silently replace
itself - so the last step is the system's own "do you want to update this app" screen,
which Zenith sends you to as soon as the download finishes.""")
readme = sub(readme, """| `REQUEST_INSTALL_PACKAGES` | hand a downloaded update to the system installer; Android asks for it once, the first time an update is downloaded |""",
             """| `REQUEST_INSTALL_PACKAGES` | hand the automatically downloaded update to the system installer; Android asks for it once, the first time an update arrives |""")
write(README, readme)
print("README + version updated")
