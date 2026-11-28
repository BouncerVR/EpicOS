#!/usr/bin/env python3
"""1.39: widgets live on the app home screen, in free space above the clock, instead of
behind their own page."""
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
    assert found == count, "expected %d of %r, found %d" % (count, old[:80], found)
    return text.replace(old, new, count)


# ---------------------------------------------------------------- layout
LAYOUT = "app/src/main/res/layout/activity_main.xml"
layout = read(LAYOUT)
layout = sub(layout, """        <Space
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="1" />

        <LinearLayout
            android:id="@+id/clockBlock\"""", """        <FrameLayout
            android:id="@+id/homeWidgetLayer"
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_marginTop="8dp"
            android:layout_weight="1.6" />

        <LinearLayout
            android:id="@+id/clockBlock\"""")
layout = sub(layout, """        <Space
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="1.15" />""", """        <Space
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="0.55" />""")
write(LAYOUT, layout)

# ---------------------------------------------------------------- activity
MAIN = "app/src/main/java/com/bouncerz/ui/MainActivity.java"
main = read(MAIN)

main = sub(main, """    private FrameLayout widgetPage;
    private LinearLayout widgetPageColumn;
    private FrameLayout widgetCanvas;
    private TextView widgetPageTitle;
    private TextView widgetPageHint;
    private TextView widgetPageClose;
    private boolean widgetPageOpen;
""", """    /** The home-screen area above the clock where widgets are placed and dragged. */
    private FrameLayout widgetCanvas;
""")

main = sub(main, "        buildWidgetPage();\n", "")

main = sub(main, """        updateStatusAction = (TextView) findViewById(R.id.updateStatusAction);
""", """        updateStatusAction = (TextView) findViewById(R.id.updateStatusAction);
        widgetCanvas = (FrameLayout) findViewById(R.id.homeWidgetLayer);
        // The layer gets its height from the layout, so paint the widgets once it has one.
        widgetCanvas.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                    widgetCanvas.post(new Runnable() {
                        @Override
                        public void run() {
                            rebuildWidgetCanvas();
                        }
                    });
                }
            }
        });
""")

main = sub(main, """                if (widgetPageColumn != null) {
                    widgetPageColumn.setPadding(horizontal, top + Ui.dp(MainActivity.this, 14),
                            horizontal, bottom + Ui.dp(MainActivity.this, 12));
                }
""", "")

main = sub(main, """        if (drawerOpen) {
            closeDrawer();
            return;
        }
        if (widgetPageOpen) {
            closeWidgetPage();
        }
        // On the home screen back does nothing, like every launcher.""", """        if (drawerOpen) {
            closeDrawer();
            return;
        }
        // On the home screen back does nothing, like every launcher.""")

main = sub(main, """    private void openDrawer(boolean focusSearch) {
        if (widgetPageOpen) {
            closeWidgetPage();
        }
        if (drawerOpen) {""", """    private void openDrawer(boolean focusSearch) {
        if (drawerOpen) {""")

main = sub(main, """                showWidgets();""", """                showWidgetPicker();""")

main = sub(main, """        styleWidgetPage();
        if (rebuild && widgetPageOpen) {
            rebuildWidgetCanvas();
        }""", """        if (rebuild) {
            rebuildWidgetCanvas();
        }""")

# Remove the whole widget page: it is now part of the home screen.
start = main.index("    /** Built once: the home page the widgets float on, shown instead of the app grid. */")
end = main.index("    /** Replaces the floating cards; positions are fractions of the free space on the page. */")
main = main[:start] + main[end:]

main = sub(main, """    /** Replaces the floating cards; positions are fractions of the free space on the page. */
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
    }""", """    /**
     * Paints the widgets that sit on the home screen. Each card floats on its own, and its
     * position is a fraction of the free space, so it survives rotation and window resizes.
     */
    private void rebuildWidgetCanvas() {
        if (widgetCanvas == null || pal == null) {
            return;
        }
        widgetCanvas.removeAllViews();
        List<WidgetStore.Item> items = widgetStore.load();
        if (items.isEmpty()) {
            widgetCanvas.addView(emptyWidgetHint(), new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            return;
        }
        final int width = widgetCanvas.getWidth();
        final int height = widgetCanvas.getHeight();
        if (width <= 0 || height <= 0) {
            // Still measuring: try again after the layer has a size.
            widgetCanvas.post(new Runnable() {
                @Override
                public void run() {
                    rebuildWidgetCanvas();
                }
            });
            return;
        }
        List<WidgetStore.Item> kept = new ArrayList<>();
        int placed = 0;
        for (WidgetStore.Item item : items) {
            View card = buildPlacedWidget(item, width, height, placed);
            if (card == null) {
                continue;
            }
            widgetCanvas.addView(card);
            kept.add(item);
            placed++;
        }
        if (kept.size() != items.size()) {
            widgetStore.save(kept);
        }
    }

    /** Empty home-screen widget area: says what belongs here and offers the picker. */
    private View emptyWidgetHint() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), 0);

        TextView hint = new TextView(this);
        hint.setText(R.string.widgets_page_hint);
        hint.setTextSize(11.5f);
        hint.setTextColor(pal.textFaint);
        hint.setGravity(Gravity.CENTER);
        hint.setLineSpacing(0f, 1.2f);
        box.addView(hint);

        TextView add = new TextView(this);
        add.setText(R.string.action_add_widget);
        add.setTextSize(13f);
        add.setGravity(Gravity.CENTER);
        add.setPadding(Ui.dp(this, 18), Ui.dp(this, 9), Ui.dp(this, 18), Ui.dp(this, 9));
        add.setTextColor(pal.onAccent);
        add.setBackground(Ui.ripple(pal.accent, Ui.dp(this, 16), pal.ripple));
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showWidgetPicker();
            }
        });
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addParams.topMargin = Ui.dp(this, 10);
        box.addView(add, addParams);
        return box;
    }""")

main = sub(main, """        card.setLayoutParams(new FrameLayout.LayoutParams(
                Math.round(canvasWidth * 0.9f), ViewGroup.LayoutParams.WRAP_CONTENT));""",
           """        card.setLayoutParams(new FrameLayout.LayoutParams(
                Math.round(canvasWidth * 0.94f), ViewGroup.LayoutParams.WRAP_CONTENT));""")

main = sub(main, """    private void refreshOpenWidgetPanel() {
        if (widgetPageOpen) {
            rebuildWidgetCanvas();
        }
    }""", """    private void refreshOpenWidgetPanel() {
        // A provider changed while the home screen is visible: repaint in place.
        rebuildWidgetCanvas();
    }""")

write(MAIN, main)
print("MainActivity: widgets now live on the home screen")

# ---------------------------------------------------------------- strings
TEXT = {
    "widget_remove_body": (
        "It disappears from your home screen. The app it came from keeps working.",
        "Desaparece de tu pantalla de inicio. La aplicaci\u00f3n de la que viene sigue funcionando.",
        "Il dispara\u00eet de votre \u00e9cran d\'accueil. L\'application d\'origine continue de fonctionner.",
        "Es verschwindet von deinem Startbildschirm. Die App, aus der es stammt, l\u00e4uft weiter."),
    "widget_already_added": (
        "That widget is already on your home screen",
        "Ese widget ya est\u00e1 en tu pantalla de inicio",
        "Ce widget est d\u00e9j\u00e0 sur votre \u00e9cran d\'accueil",
        "Dieses Widget ist bereits auf deinem Startbildschirm"),
    "widgets_page_hint": (
        "Widgets live right here. Drag one by its name bar to move it; tap the bar for size "
        "and removal.",
        "Los widgets viven aqu\u00ed. Arrastra uno por su barra de nombre para moverlo; toca la "
        "barra para cambiar el tama\u00f1o o quitarlo.",
        "Les widgets vivent ici. Faites glisser un widget par sa barre de nom pour le "
        "d\u00e9placer ; touchez la barre pour la taille et la suppression.",
        "Widgets wohnen genau hier. Ziehe eins an seiner Namensleiste, um es zu verschieben; "
        "tippe auf die Leiste f\u00fcr Gr\u00f6\u00dfe und Entfernen."),
}
LOCALES = ["values", "values-es", "values-fr", "values-de"]


def quote(value):
    return value.replace("&", "&amp;").replace("<", "&lt;").replace("'", "\\'")


for index, folder in enumerate(LOCALES):
    path = "app/src/main/res/%s/strings.xml" % folder
    text = read(path)
    for key, values in TEXT.items():
        pattern = re.compile(r'    <string name="%s">.*?</string>' % key, re.S)
        assert pattern.search(text), (path, key)
        text = pattern.sub(
            lambda m: '    <string name="%s">%s</string>' % (key, quote(values[index])), text, count=1)
    text = text.replace("Zenith OS \u00b7 v1.38", "Zenith OS \u00b7 v1.39")
    write(path, text)
print("strings updated in 4 locales")

# ---------------------------------------------------------------- version
BUILD = "build.sh"
build = read(BUILD)
build = sub(build, 'VERSION_NAME="1.38"', 'VERSION_NAME="1.39"')
build = sub(build, 'VERSION_CODE="42"', 'VERSION_CODE="43"')
write(BUILD, build)

# ---------------------------------------------------------------- readme
README = "README.md"
readme = read(README)
readme = sub(readme, """The **Widgets** chip in the home bar opens the widget page — a home screen surface that
replaces the app grid while it is open. It keeps Zenith's own clock,
battery and notes widgets, and it can host a widget published by any installed app (TikTok,
a music player, a calendar…) through the system's `AppWidgetHost`. Adding one asks Android
for permission the first time, and the picker previews every widget before you commit:
Zenith's own are drawn live, app widgets show the preview image they ship. Long-press a
card to resize it (the height is remembered) or remove it. Every widget is a floating
card: drag it by its name bar to place it anywhere on the page, and the position is
remembered as a fraction of the free space, so it survives rotation, resizes and updates.
Long-press style menu (tap the name bar) has resize, default size and remove. The page is a
separate surface rather than free placement over the app icons, so the home grid stays
usable.""", """Widgets sit on the **home screen itself**, in the free area between the top bar and the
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
covered by a widget.""")
readme = sub(readme, """| `BIND_APPWIDGET` | host widgets published by other apps on the widget panel; Android grants it through its own dialog the first time a widget is added |""",
             """| `BIND_APPWIDGET` | host widgets published by other apps on the home screen; Android grants it through its own dialog the first time a widget is added |""")
readme = sub(readme, """- No app widgets and no unread badges yet. Custom per-app icons are supported, but
  there is no system-wide icon pack support.""", """- No unread badges yet. Custom per-app icons are supported, but there is no system-wide
  icon pack support.""")
write(README, readme)
print("README + version updated")
