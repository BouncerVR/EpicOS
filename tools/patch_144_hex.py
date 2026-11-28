"""1.44: the accent picker accepts a typed hex code next to the wheel."""
import io
import re
import sys

MAIN = 'app/src/main/java/com/bouncerz/ui/MainActivity.java'
STRINGS = 'app/src/main/res/values/strings.xml'
LOCALES = ['app/src/main/res/values-%s/strings.xml' % l for l in ('es', 'fr', 'de')]
BUILD = 'build.sh'
README = 'README.md'


def read(path):
    return io.open(path, encoding='utf-8').read()


def write(path, text):
    io.open(path, 'w', encoding='utf-8').write(text)


def once(text, old, new, name):
    if text.count(old) != 1:
        sys.exit('anchor count %d for %s' % (text.count(old), name))
    return text.replace(old, new)


source = read(MAIN)

# ------------------------------------------------------------------ imports
for name in ('android.text.Editable', 'android.text.TextWatcher',
             'android.text.method.DigitsKeyListener', 'android.view.KeyEvent',
             'android.view.inputmethod.EditorInfo',
             'android.view.inputmethod.InputMethodManager'):
    if 'import %s;' % name not in source:
        source = once(source, 'import android.widget.EditText;\n',
                      'import %s;\nimport android.widget.EditText;\n' % name, name)

# Writing the field from the wheel must not bounce back through the text watcher.
source = once(source, '    private boolean resumed;\n',
              '    private boolean resumed;\n    private boolean hexSyncing;\n', 'field')

# --------------------------------------------------------- accent picker body
start = source.index('    private View buildAccentPicker() {')
end = source.index('    private void paintAccentPreview(TextView chip, TextView hex, int color) {')

PICKER = '''    private View buildAccentPicker() {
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
        hexField.setKeyListener(DigitsKeyListener.getInstance("0123456789abcdefABCDEF#"));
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
                int color = parseHex(s.toString());
                if (color < 0) {
                    // Half a code: wait for the sixth digit instead of guessing.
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

'''

source = source[:start] + PICKER + source[end:]

HELPERS = '''    private void paintAccentPreview(TextView chip, int color) {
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
'''

old_preview = '''    private void paintAccentPreview(TextView chip, TextView hex, int color) {
        chip.setBackground(Ui.round(0xFF000000 | (color & 0xFFFFFF), Ui.dp(this, 14)));
        chip.setTextColor(Theme.isLight(color) ? 0xFF08090C : 0xFFFFFFFF);
        hex.setText(String.format(Locale.US, "#%06X", color & 0xFFFFFF));
    }
'''
source = once(source, old_preview, HELPERS, 'preview helper')
write(MAIN, source)

# ------------------------------------------------------------------ strings
NEW = {
    'en': ('Hex code', '#RRGGBB'),
    'es': ('Código hex', '#RRGGBB'),
    'fr': ('Code hex', '#RRGGBB'),
    'de': ('Hex-Code', '#RRGGBB'),
}
for lang, path in [('en', STRINGS)] + list(zip(('es', 'fr', 'de'), LOCALES)):
    text = read(path)
    label, hint = NEW[lang]
    accent = re.search(r'    <string name="section_accent">[^<]*</string>\n', text)
    if not accent:
        sys.exit('no section_accent in ' + path)
    block = ('    <string name="setting_accent_hex">%s</string>\n'
             '    <string name="accent_hex_hint">%s</string>\n' % (label, hint))
    if 'name="setting_accent_hex"' not in text:
        text = text[:accent.end()] + block + text[accent.end():]
    text = text.replace('v1.43', 'v1.44')
    write(path, text)

# ------------------------------------------------------------------- version
build = read(BUILD)
build = once(build, 'VERSION_NAME="1.43"', 'VERSION_NAME="1.44"', 'version name')
build = once(build, 'VERSION_CODE="47"', 'VERSION_CODE="48"', 'version code')
write(BUILD, build)

readme = read(README)
readme = once(readme,
              '- Accent colour wheel in Settings: pick any hue and brightness, not just the presets,',
              '- Accent colour wheel in Settings: pick any hue and brightness, not just the presets,\n'
              '  or type the hex code straight in and the wheel follows,',
              'readme accent')
write(README, readme)

print('patched: typed hex accent alongside the wheel, 1.44 / 48')
