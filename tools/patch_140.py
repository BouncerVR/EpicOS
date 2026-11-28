#!/usr/bin/env python3
"""1.40: widget support is removed entirely - host, picker, cards, store, strings,
permission and preferences. The home screen goes back to the plain launcher layout."""
import io
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def read(rel):
    return io.open(os.path.join(ROOT, rel), encoding="utf-8").read()


def write(rel, text):
    io.open(os.path.join(ROOT, rel), "w", encoding="utf-8").write(text)


def sub(text, old, new, count=1):
    found = text.count(old)
    assert found == count, "expected %d of %r, found %d" % (count, old[:90], found)
    return text.replace(old, new, count)


def cut(text, start_marker, end_marker, replacement=""):
    start = text.index(start_marker)
    end = text.index(end_marker, start)
    return text[:start] + replacement + text[end:]


# ---------------------------------------------------------------- activity
MAIN = "app/src/main/java/com/bouncerz/ui/MainActivity.java"
main = read(MAIN)

main = sub(main, "    private TextView widgetsButton;\n", "")
main = cut(main, "    /** The widget panel: Zenith's own widgets plus app widgets hosted by the system. */\n",
           "    private int pendingWidgetProvider2;\n" if "pendingWidgetProvider2" in main
           else "    private ComponentName pendingWidgetProvider;\n")
main = sub(main, "    private ComponentName pendingWidgetProvider;\n", "")

main = cut(main, "        widgetStore = new WidgetStore(prefs);\n",
           "        pal = Palette.of(prefs.accentColor(), prefs.light());\n")

main = cut(main, "    @Override\n    protected void onDestroy() {\n",
           "    @Override\n    protected void onNewIntent(Intent intent) {\n")

main = sub(main, "        widgetsButton = (TextView) findViewById(R.id.widgetsButton);\n", "")
main = cut(main, "        widgetCanvas = (FrameLayout) findViewById(R.id.homeWidgetLayer);\n",
           "    }\n\n    private void setupWindow() {\n", "    }\n\n    private void setupWindow() {\n")

main = cut(main, """        widgetsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showWidgetPicker();
            }
        });

""", "        updateStatusBar.setOnClickListener(new View.OnClickListener() {\n")

main = sub(main, """        widgetsButton.setTextColor(pal.textDim);
        widgetsButton.setBackground(Ui.ripple(pal.card, Ui.dp(this, 16), pal.ripple));
""", "")
main = sub(main, """        if (rebuild) {
            rebuildWidgetCanvas();
        }
        refreshUpdateStatus();""", """        refreshUpdateStatus();""")

main = sub(main, """        if (requestCode == REQUEST_BIND_WIDGET) {
            finishWidgetBind(resultCode);
            return;
        }
""", "")

# The whole widget section, from its banner comment to the next method.
main = cut(main, "    // -------------------------------------------------------------- widgets\n",
           "    private void openNotepad() {\n")

# Drop imports that nothing uses any more (the widget ones, plus anything they alone pulled in).
body_without_imports = "\n".join(l for l in main.split("\n") if not l.startswith("import "))
kept = []
for line in main.split("\n"):
    if line.startswith("import ") and line.strip().endswith(";"):
        simple = line.strip().split(".")[-1].rstrip(";").strip()
        if simple and not re.search(r"\b%s\b" % re.escape(simple), body_without_imports):
            continue
    kept.append(line)
main = "\n".join(kept)

leftover = [l for l in main.split("\n") if "widget" in l.lower().replace("android.widget.", "")]
assert not leftover, "widget references remain: %r" % leftover[:12]
write(MAIN, main)
print("MainActivity: widget code removed")

# ---------------------------------------------------------------- layout
LAYOUT = "app/src/main/res/layout/activity_main.xml"
layout = read(LAYOUT)
layout = cut(layout, """            <TextView
                android:id="@+id/widgetsButton"
""", """            <TextView
                android:id="@+id/batteryChip"
""", """            <TextView
                android:id="@+id/batteryChip"
""")
layout = sub(layout, """        <FrameLayout
            android:id="@+id/homeWidgetLayer"
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_marginTop="8dp"
            android:layout_weight="1.6" />""", """        <Space
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="1" />""")
layout = sub(layout, """            android:layout_weight="0.55" />""", """            android:layout_weight="1.15" />""")
assert "widget" not in layout.lower()
write(LAYOUT, layout)

# ---------------------------------------------------------------- manifest
MANIFEST = "app/src/main/AndroidManifest.xml"
manifest = read(MANIFEST)
manifest = cut(manifest, """    <!--
        Lets the widget panel host widgets published by other apps (TikTok and friends).""",
               """    <!-- Lets Zenith hand a downloaded update to the system installer itself, instead of""")
assert "widget" not in manifest.lower()
write(MANIFEST, manifest)

# ---------------------------------------------------------------- strings
KEYS = ["action_widgets", "widgets_title", "widgets_subtitle", "action_add_widget",
        "widgets_empty", "widgets_long_press", "widgets_builtin", "widgets_from_apps",
        "widget_clock", "widget_clock_note", "widget_battery", "widget_battery_note",
        "widget_battery_charging", "widget_battery_full", "widget_battery_state",
        "widget_notes", "widget_notes_note", "widget_no_notes", "widget_open_notepad",
        "widget_remove_title", "widget_remove_body", "action_remove_widget",
        "widget_removed", "widget_added", "widget_already_added", "widget_none_found",
        "widget_bind_denied", "widget_add_failed", "widget_resize_title",
        "widget_resize_value", "widget_resize_hint", "widget_resized", "widgets_page_hint"]
for folder in ["values", "values-es", "values-fr", "values-de"]:
    path = "app/src/main/res/%s/strings.xml" % folder
    text = read(path)
    for key in KEYS:
        pattern = re.compile(r'\n    <string name="%s">.*?</string>' % key, re.S)
        assert pattern.search(text), (path, key)
        text = pattern.sub("", text, count=1)
    text = text.replace("Zenith OS \u00b7 v1.39", "Zenith OS \u00b7 v1.40")
    assert "widget" not in text.lower()
    write(path, text)
print("33 widget strings removed from 4 locales")

# ---------------------------------------------------------------- prefs
PREFS = "app/src/main/java/com/bouncerz/ui/Prefs.java"
prefs = read(PREFS)
prefs = cut(prefs, "    /** Widget panel contents, newline separated: clock, battery, notes, app:<hostId>. */\n",
            "    public void reset() {\n")
assert "widget" not in prefs.lower()
write(PREFS, prefs)

# ---------------------------------------------------------------- version
build = read("build.sh")
build = sub(build, 'VERSION_NAME="1.39"', 'VERSION_NAME="1.40"')
build = sub(build, 'VERSION_CODE="43"', 'VERSION_CODE="44"')
write("build.sh", build)

# ---------------------------------------------------------------- readme
README = "README.md"
readme = read(README)
readme = sub(readme, """| `BIND_APPWIDGET` | host widgets published by other apps on the home screen; Android grants it through its own dialog the first time a widget is added |
""", "")
readme = sub(readme, """That is the whole list. `BIND_APPWIDGET` is only exercised when a widget is added, and there are no network calls except the update check and the search page you request.""",
             """That is the whole list. There are no network calls except the update check and the
search page you request.""")
readme = sub(readme, """## Widgets and notes export

Widgets sit on the **home screen itself**, in the free area between the top bar and the
clock — the space that is otherwise just a gap. The **Widgets** chip in the home bar (and
**Add a widget** in that area while it is empty) opens the picker: Zenith's own clock,
battery and notes widgets, plus a widget published by any installed app (TikTok, a music
player, a calendar…) hosted through the system's `AppWidgetHost`. Adding one asks Android
for permission the first time, and the picker previews every widget before you commit:
Zenith's own are drawn live, app widgets show the preview image they ship.

Every widget is a floating card on the home screen: drag it by its name bar to place it
anywhere in that area, and the position is stored as a fraction of the free space, so it
survives rotation, resizes and updates. Tap the name bar for the menu — resize it (the
height is remembered), reset it to its default size, or remove it. The app rows, search
pill and dock stay below the widget area, so the grid remains usable and nothing is ever
covered by a widget.

The notepad's""", """## Notes export

The notepad's""")
readme = sub(readme, """- No unread badges yet. Custom per-app icons are supported, but there is no system-wide
  icon pack support.""", """- No widgets and no unread badges. Custom per-app icons are supported, but there is no
  system-wide icon pack support.""")
assert "widget" not in readme.lower().replace("widgets and no unread", ""), "stale widget docs"
write(README, readme)
print("manifest, README and version updated")
