package com.bouncerz.ui;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/** Reads a small latest.json feed so the launcher can say when a newer build exists. */
public final class UpdateChecker {

    /** One release as advertised by the feed. */
    public static final class Info {
        public final int versionCode;
        public final String versionName;
        public final String url;
        public final String notes;

        Info(int versionCode, String versionName, String url, String notes) {
            this.versionCode = versionCode;
            this.versionName = versionName == null ? "" : versionName;
            this.url = url == null ? "" : url;
            this.notes = notes == null ? "" : notes;
        }
    }

    /** Called from the network thread; hop to the UI thread before touching views. */
    public interface Callback {
        void onResult(Info info, String error);
    }

    private UpdateChecker() {
    }

    public static void check(final String feedUrl, final Callback callback) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                Info info = null;
                String error = null;
                HttpURLConnection connection = null;
                try {
                    connection = (HttpURLConnection) new URL(feedUrl).openConnection();
                    connection.setConnectTimeout(8000);
                    connection.setReadTimeout(8000);
                    connection.setInstanceFollowRedirects(true);
                    connection.setRequestProperty("Accept", "application/json");
                    connection.setRequestProperty("User-Agent", "EpicOS");
                    // The feed points at the very latest build: never answer from a cache.
                    connection.setUseCaches(false);
                    connection.setRequestProperty("Cache-Control", "no-cache");
                    int code = connection.getResponseCode();
                    if (code / 100 != 2) {
                        error = "HTTP " + code;
                    } else {
                        BufferedReader reader = new BufferedReader(
                                new InputStreamReader(connection.getInputStream(), "UTF-8"));
                        try {
                            StringBuilder text = new StringBuilder();
                            String line;
                            while ((line = reader.readLine()) != null) {
                                text.append(line);
                            }
                            JSONObject json = new JSONObject(text.toString());
                            // A feed may give a relative APK path; resolve it against the feed.
                            String url = json.optString("url", "");
                            if (!url.isEmpty() && !url.startsWith("http")) {
                                try {
                                    url = new URL(new URL(feedUrl), url).toString();
                                } catch (Throwable ignored) {
                                    // keep the feed value as-is
                                }
                            }
                            info = new Info(json.optInt("versionCode", 0),
                                    json.optString("versionName", ""),
                                    url,
                                    json.optString("notes", ""));
                        } finally {
                            reader.close();
                        }
                    }
                } catch (Throwable t) {
                    error = t.getClass().getSimpleName();
                } finally {
                    if (connection != null) {
                        connection.disconnect();
                    }
                }
                callback.onResult(info, error);
            }
        }, "update-check").start();
    }
}
