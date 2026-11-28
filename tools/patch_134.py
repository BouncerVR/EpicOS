#!/usr/bin/env python3
"""1.34: widget panel (Zenith widgets + hosted app widgets) and notes export."""

import io
import re

def read(p):
    return io.open(p, encoding='utf-8').read()

def write(p, s):
    io.open(p, 'w', encoding='utf-8').write(s)

def sub(s, old, new, count=1):
    assert s.count(old) == count, (s.count(old), old[:80])
    return s.replace(old, new, 1)


# =============================================================== MainActivity
M = 'app/src/main/java/com/bouncerz/ui/MainActivity.java'
s = read(M)

lines = s.split('\n')
last_import = max(i for i, l in enumerate(lines) if l.startswith('import '))
lines[last_import + 1:last_import + 1] = [
    'import android.appwidget.AppWidgetHost;',
    'import android.appwidget.AppWidgetHostView;',
    'import android.appwidget.AppWidgetManager;',
    'import android.appwidget.AppWidgetProviderInfo;',
    'import android.content.ComponentName;',
    'import android.content.DialogInterface;',
    'import android.content.pm.PackageManager;',
    'import java.util.ArrayList;',
    'import java.util.Collections;',
    'import java.util.Comparator;',
]
s = '\n'.join(lines)

s = sub(s, '    private boolean updateChecking;\n', '''    private boolean updateChecking;

    /** The widget panel: Zenith's own widgets plus app widgets hosted by the system. */
    private static final int REQUEST_BIND_WIDGET = 2105;
    private static final int WIDGET_HOST_ID = 0x5A17;
    private AppWidgetHost widgetHost;
    private WidgetStore widgetStore;
    private Dialog widgetsDialog;
    private int pendingWidgetId = -1;
    private ComponentName pendingWidgetProvider;
''')

s = sub(s, '''        prefs = new Prefs(this);
        repo = AppRepo.get(this);
''', '''        prefs = new Prefs(this);
        repo = AppRepo.get(this);
        widgetStore = new WidgetStore(prefs);
        // One host for the whole launcher. Widgets live in the panel, so the host only
        // listens while this activity exists.
        widgetHost = new AppWidgetHost(this, WIDGET_HOST_ID) {
            @Override
            public void onProviderChanged(int appWidgetId, AppWidgetProviderInfo info) {
                refreshOpenWidgetPanel();
            }

            @Override
            public void onProvidersChanged() {
                refreshOpenWidgetPanel();
            }
        };
        try {
            widgetHost.startListening();
        } catch (Throwable ignored) {
            // no app-widget service here; the panel still shows Zenith's own widgets
        }
''')

s = sub(s, '''    @Override
    protected void onNewIntent(Intent intent) {''', '''    @Override
    protected void onDestroy() {
        if (widgetHost != null) {
            try {
                widgetHost.stopListening();
            } catch (Throwable ignored) {
                // never started
            }
        }
        super.onDestroy();
    }

    @Override
    protected void onNewIntent(Intent intent) {''')

s = sub(s, '        drawerSearch = (EditText) findViewById(R.id.drawerSearch);',
        '        drawerSearch = (EditText) findViewById(R.id.drawerSearch);\n'
        '        widgetsButton = (TextView) findViewById(R.id.widgetsButton);')

s = sub(s, '''        batteryChip.setTextColor(pal.textDim);
        batteryChip.setBackground(Ui.round(pal.card, Ui.dp(this, 18)));''', '''        batteryChip.setTextColor(pal.textDim);
        batteryChip.setBackground(Ui.round(pal.card, Ui.dp(this, 18)));
        widgetsButton.setTextColor(pal.textDim);
        widgetsButton.setBackground(Ui.ripple(pal.card, Ui.dp(this, 16), pal.ripple));''')

s = sub(s, '''        settingsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSettings();
            }
        });''', '''        settingsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSettings();
            }
        });

        widgetsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showWidgets();
            }
        });''')

s = sub(s, '''    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
''', '''    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_BIND_WIDGET) {
            finishWidgetBind(resultCode);
            return;
        }
''')

s = sub(s, '    private ImageButton settingsButton;\n',
        '    private ImageButton settingsButton;\n    private TextView widgetsButton;\n')

WIDGETS = open('tools/widgets_section.java', encoding='utf-8').read()
s = sub(s, '    private void openNotepad() {', WIDGETS + '    private void openNotepad() {')
write(M, s)
print('MainActivity wired')


# ======================================================================= Prefs
P = 'app/src/main/java/com/bouncerz/ui/Prefs.java'
p = read(P)
p = sub(p, '    public void reset() {', '''    /** Widget panel contents, newline separated: clock, battery, notes, app:<hostId>. */
    public String widgets() {
        return sp.getString("widgets", "");
    }

    public void setWidgets(String value) {
        sp.edit().putString("widgets", value == null ? "" : value).apply();
    }

    public void reset() {''')
write(P, p)
print('Prefs wired')


# ================================================================ Notes export
N = 'app/src/main/java/com/bouncerz/ui/NotesActivity.java'
n = read(N)
n = sub(n, 'import android.graphics.drawable.GradientDrawable;\n',
        'import android.graphics.drawable.GradientDrawable;\nimport android.net.Uri;\n')
n = sub(n, 'import android.widget.Toast;\n', '''import android.widget.Toast;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
''')
n = sub(n, '    private LinearLayout list;\n', '''    private LinearLayout list;

    private static final int REQUEST_EXPORT_NOTES = 2201;
''')
n = sub(n, '''        header.addView(create);
        root.addView(header);''', '''        header.addView(create);

        TextView export = new TextView(this);
        export.setText(R.string.action_export_notes);
        export.setTextSize(13.5f);
        export.setGravity(Gravity.CENTER);
        export.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 14), Ui.dp(this, 11));
        export.setTextColor(pal.textDim);
        export.setBackground(Ui.ripple(pal.card, Ui.dp(this, 18), pal.ripple));
        export.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportNotes();
            }
        });
        LinearLayout.LayoutParams exportParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        exportParams.rightMargin = Ui.dp(this, 8);
        header.addView(export, exportParams);

        root.addView(header);''')

n = sub(n, '    private void openEditor(String noteId) {', open(
    'tools/notes_export_methods.java', encoding='utf-8').read() + '    private void openEditor(String noteId) {')
write(N, n)
print('NotesActivity export wired')


# ==================================================================== manifest
A = 'app/src/main/AndroidManifest.xml'
m = read(A)
m = sub(m, '    <uses-permission android:name="android.permission.QUERY_ALL_PACKAGES" />\n',
        '''    <uses-permission android:name="android.permission.QUERY_ALL_PACKAGES" />
    <!--
        Lets the widget panel host widgets published by other apps (TikTok and friends).
        The system grants it: nothing happens until the user adds a widget and Android
        shows its own "allow Zenith OS to place widgets?" dialog. A home screen is the
        intended holder of this permission, and it is used for nothing else.
    -->
    <uses-permission android:name="android.permission.BIND_APPWIDGET" />
''')
write(A, m)
print('manifest wired')


# ====================================================================== layout
L = 'app/src/main/res/layout/activity_main.xml'
x = read(L)
x = sub(x, '''            <TextView
                android:id="@+id/batteryChip"''', '''            <TextView
                android:id="@+id/widgetsButton"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:layout_marginRight="6dp"
                android:paddingLeft="12dp"
                android:paddingTop="7dp"
                android:paddingRight="12dp"
                android:paddingBottom="7dp"
                android:text="@string/action_widgets"
                android:textSize="12sp" />

            <TextView
                android:id="@+id/batteryChip"''')
write(L, x)
print('layout wired')


# ===================================================================== strings
STRINGS = [
    ('action_widgets', 'Widgets', 'Widgets', 'Widgets', 'Widgets'),
    ('widgets_title', 'Widgets', 'Widgets', 'Widgets', 'Widgets'),
    ('widgets_subtitle',
     'Clock, battery and notes from Zenith, plus widgets from your apps.',
     'Reloj, batería y notas de Zenith, y widgets de tus apps.',
     'Horloge, batterie et notes de Zenith, et les widgets de vos applications.',
     'Uhr, Akku und Notizen von Zenith, dazu Widgets deiner Apps.'),
    ('action_add_widget', 'Add a widget', 'Añadir un widget', 'Ajouter un widget', 'Widget hinzufügen'),
    ('widgets_empty',
     'No widgets yet. Add one above.',
     'Aún no hay widgets. Añade uno arriba.',
     "Aucun widget pour l\\'instant. Ajoutez-en un ci-dessus.",
     'Noch keine Widgets. Füge oben eines hinzu.'),
    ('widgets_long_press',
     'Long-press a widget to remove it.',
     'Mantén pulsado un widget para quitarlo.',
     'Appuyez longuement sur un widget pour le retirer.',
     'Widget lange drücken, um es zu entfernen.'),
    ('widgets_builtin', 'Zenith widgets', 'Widgets de Zenith', 'Widgets Zenith', 'Zenith-Widgets'),
    ('widgets_from_apps', 'From your apps', 'De tus apps', 'Depuis vos applications', 'Aus deinen Apps'),
    ('widget_clock', 'Clock', 'Reloj', 'Horloge', 'Uhr'),
    ('widget_clock_note', 'Time and date, kept current', 'Hora y fecha, siempre al día',
     'Heure et date, toujours à jour', 'Uhrzeit und Datum, immer aktuell'),
    ('widget_battery', 'Battery', 'Batería', 'Batterie', 'Akku'),
    ('widget_battery_note', 'Level and charging state', 'Nivel y estado de carga',
     'Niveau et état de charge', 'Ladestand und Ladezustand'),
    ('widget_battery_charging', 'Charging', 'Cargando', 'En charge', 'Wird geladen'),
    ('widget_battery_full', 'Full', 'Completa', 'Pleine', 'Voll'),
    ('widget_battery_state', 'On battery', 'Con batería', 'Sur batterie', 'Im Akkubetrieb'),
    ('widget_notes', 'Notes', 'Notas', 'Notes', 'Notizen'),
    ('widget_notes_note', 'Your three latest notes', 'Tus tres notas más recientes',
     'Vos trois dernières notes', 'Deine drei neuesten Notizen'),
    ('widget_no_notes', 'No notes yet', 'Aún no hay notas',
     "Aucune note pour l\\'instant", 'Noch keine Notizen'),
    ('widget_open_notepad', 'Open notepad', 'Abrir bloc de notas', 'Ouvrir le bloc-notes',
     'Notizen öffnen'),
    ('widget_remove_title', 'Remove this widget?', '¿Quitar este widget?',
     'Retirer ce widget ?', 'Dieses Widget entfernen?'),
    ('widget_remove_body',
     'It disappears from the panel. The app it came from keeps working.',
     'Desaparece del panel. La app de la que viene sigue funcionando.',
     "Il disparaît du panneau. L\\'application d\\'origine continue de fonctionner.",
     'Es verschwindet aus dem Panel. Die App dahinter funktioniert weiter.'),
    ('action_remove_widget', 'Remove widget', 'Quitar widget', 'Retirer le widget',
     'Widget entfernen'),
    ('widget_removed', 'Widget removed', 'Widget quitado', 'Widget retiré', 'Widget entfernt'),
    ('widget_added', 'Widget added', 'Widget añadido', 'Widget ajouté', 'Widget hinzugefügt'),
    ('widget_already_added', 'That widget is already in the panel',
     'Ese widget ya está en el panel', 'Ce widget est déjà dans le panneau',
     'Dieses Widget ist bereits im Panel'),
    ('widget_none_found', 'No app on this phone publishes a widget yet.',
     'Ninguna app de este teléfono publica widgets todavía.',
     'Aucune application de ce téléphone ne propose encore de widget.',
     'Keine App auf diesem Telefon bietet bisher ein Widget an.'),
    ('widget_bind_denied', 'Zenith needs permission to place that widget',
     'Zenith necesita permiso para colocar ese widget',
     "Zenith a besoin d\\'une autorisation pour placer ce widget",
     'Zenith braucht eine Berechtigung, um dieses Widget abzulegen'),
    ('widget_add_failed', 'That widget could not be added', 'No se pudo añadir ese widget',
     "Impossible d\\'ajouter ce widget", 'Dieses Widget konnte nicht hinzugefügt werden'),
    ('action_export_notes', 'Export', 'Exportar', 'Exporter', 'Exportieren'),
    ('export_notes_filename', 'Zenith notes', 'Notas de Zenith', 'Notes Zenith', 'Zenith Notizen'),
    ('export_notes_empty', 'There is nothing to export yet', 'Todavía no hay nada que exportar',
     "Il n\\'y a rien à exporter pour l\\'instant", 'Es gibt noch nichts zu exportieren'),
    ('notes_exported', 'Notes exported', 'Notas exportadas', 'Notes exportées',
     'Notizen exportiert'),
    ('notes_export_failed', 'Could not export notes', 'No se pudieron exportar las notas',
     "Impossible d\\'exporter les notes", 'Notizen konnten nicht exportiert werden'),
]

FILES = ['app/src/main/res/values/strings.xml',
         'app/src/main/res/values-es/strings.xml',
         'app/src/main/res/values-fr/strings.xml',
         'app/src/main/res/values-de/strings.xml']

for index, path in enumerate(FILES):
    text = read(path)
    assert '</resources>' in text, path
    block = []
    for row in STRINGS:
        key = row[0]
        value = row[index + 1]
        assert 'name="%s"' % key not in text, (path, key)
        block.append('    <string name="%s">%s</string>' % (key, value))
    text = sub(text, '</resources>', '\n'.join(block) + '\n</resources>')
    text = text.replace('Zenith OS · v1.33', 'Zenith OS · v1.34')
    write(path, text)
print('strings added in 4 locales')


# ===================================================================== version
b = read('build.sh')
b = sub(b, 'VERSION_NAME="1.33"', 'VERSION_NAME="1.34"')
b = sub(b, 'VERSION_CODE="37"', 'VERSION_CODE="38"')
write('build.sh', b)


# ====================================================================== README
R = 'README.md'
r = read(R)
r = sub(r, '| `SET_WALLPAPER` | "set image as system wallpaper" |',
        '''| `SET_WALLPAPER` | "set image as system wallpaper" |
| `BIND_APPWIDGET` | host widgets published by other apps on the widget panel; Android grants it through its own dialog the first time a widget is added |''')
r = sub(r, 'No other permissions, no network calls except the search page you request.',
        'That is the whole list. `BIND_APPWIDGET` is only exercised when a widget is added, and '
        'there are no network calls except the update check and the search page you request.')
r = sub(r, '## Known limits', '''## Widgets and notes export

The **Widgets** chip in the home bar opens the widget panel. It keeps Zenith's own clock,
battery and notes widgets, and it can host a widget published by any installed app (TikTok,
a music player, a calendar…) through the system's `AppWidgetHost`. Adding one asks Android
for permission the first time; long-press a card to remove it. The panel is deliberately a
panel rather than free placement on the wallpaper, so the home layout stays fixed.

The notepad's **Export** button writes every note into a plain text file through the
system's own save dialog — no storage permission, and you choose the folder. On a device
with no file picker the notes go to the share sheet instead.

## Known limits''')
r = r.replace('**v1.33**', '**v1.34**')
write(R, r)
print('README + version updated')
