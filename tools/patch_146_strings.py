import io
import re
import sys

HINT = {
    "values": "Hold an app to move it — let go without moving to see its options.",
    "values-es": "Mantén pulsada una app para moverla; suéltala sin mover para ver sus opciones.",
    "values-fr": "Maintenez une app pour la déplacer ; relâchez sans bouger pour voir ses options.",
    "values-de": "Halte eine App gedrückt, um sie zu verschieben; loslassen ohne Bewegen zeigt ihre Optionen.",
}

for folder, text in HINT.items():
    path = "app/src/main/res/%s/strings.xml" % folder
    with io.open(path, encoding="utf-8") as f:
        src = f.read()

    if 'name="action_remove_from_folder"' not in src:
        sys.exit("missing action_remove_from_folder in " + path)
    if 'name="folder_hint"' in src:
        sys.exit("folder_hint already present in " + path)

    first = re.search(r'\n(\s*)<string name="settings_subtitle">[^<]*</string>', src)
    if not first:
        sys.exit("no subtitle in " + path)
    src = src[:first.start()] + \
        '\n%s<string name="settings_subtitle">Zenith OS · v1.46</string>' % first.group(1) + \
        src[first.end():]

    anchor = re.search(r'\n(\s*)<string name="folder_app_many">[^<]*</string>', src)
    if not anchor:
        sys.exit("no folder_app_many in " + path)
    insert = '\n%s<string name="folder_hint">%s</string>' % (anchor.group(1), text)
    src = src[:anchor.end()] + insert + src[anchor.end():]

    with io.open(path, "w", encoding="utf-8") as f:
        f.write(src)
    print("strings updated: " + path)

path = "build.sh"
with io.open(path, encoding="utf-8") as f:
    build = f.read()
before = build
build = build.replace('VERSION_NAME="1.45"', 'VERSION_NAME="1.46"')
build = build.replace('VERSION_CODE="49"', 'VERSION_CODE="50"')
if build == before:
    sys.exit("build.sh versions unchanged")
with io.open(path, "w", encoding="utf-8") as f:
    f.write(build)
print("build.sh bumped to 1.46 / 50")
