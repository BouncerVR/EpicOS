#!/usr/bin/env python3
"""One-off: add the tutorial strings and refresh the welcome/done copy in all four locales."""
import io
import re
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LOCALES = ["values", "values-es", "values-fr", "values-de"]

# key -> (en, es, fr, de)
NEW = {
    "setup_gestures_title": (
        "Getting around",
        "Moverte por Zenith",
        r"Se repérer",
        "Zurechtkommen",
    ),
    "setup_gestures_body": (
        "Three gestures cover the whole home screen.",
        "Tres gestos cubren toda la pantalla de inicio.",
        r"Trois gestes suffisent sur l\'écran d\'accueil.",
        "Drei Gesten decken den ganzen Startbildschirm ab.",
    ),
    "setup_gestures_apps_title": (
        "All apps",
        "Todas las apps",
        "Toutes les apps",
        "Alle Apps",
    ),
    "setup_gestures_apps_body": (
        r"Swipe up, or tap the Apps pill beside the search bar. A double tap on the background does the same.",
        "Desliza hacia arriba o toca la píldora Apps junto a la búsqueda. Un doble toque en el fondo hace lo mismo.",
        r"Balayez vers le haut ou touchez la pilule Apps à côté de la recherche. Un double tap sur le fond fait la même chose.",
        "Nach oben wischen oder die Apps-Pille neben der Suche antippen. Ein Doppeltipp auf den Hintergrund tut dasselbe.",
    ),
    "setup_gestures_pages_title": (
        "Pages",
        "Páginas",
        "Pages",
        "Seiten",
    ),
    "setup_gestures_pages_body": (
        "Swipe left or right to change page. Each page holds twelve apps in three rows.",
        "Desliza a izquierda o derecha para cambiar de página. Cada página tiene doce apps en tres filas.",
        "Balayez à gauche ou à droite pour changer de page. Chaque page accueille douze apps sur trois rangées.",
        "Nach links oder rechts wischen, um die Seite zu wechseln. Jede Seite hat zwölf Apps in drei Reihen.",
    ),
    "setup_gestures_organise_title": (
        "Organise",
        "Organiza",
        "Organiser",
        "Ordnen",
    ),
    "setup_gestures_organise_body": (
        "Long-press an app to move, lock or hide it. Drag a tile into the top row to give it more room.",
        "Mantén pulsada una app para moverla, bloquearla u ocultarla. Arrastra un icono a la fila superior para darle más espacio.",
        r"Appuyez longuement sur une app pour la déplacer, la verrouiller ou la masquer. Faites glisser une icône vers la rangée du haut pour lui donner de la place.",
        "Lange auf eine App drücken, um sie zu verschieben, zu sperren oder zu verstecken. Ziehe ein Symbol in die obere Reihe, um ihm mehr Platz zu geben.",
    ),
    "setup_quick_title": (
        "Quick controls",
        "Controles rápidos",
        "Contrôles rapides",
        "Schnellzugriff",
    ),
    "setup_quick_body": (
        r"The panel with the torch, the volume slider and shortcuts into the phone. Three ways to open it:",
        "El panel con la linterna, el volumen y los accesos al teléfono. Tres formas de abrirlo:",
        r"Le panneau avec la lampe, le volume et les raccourcis du téléphone. Trois façons de l\'ouvrir :",
        "Das Panel mit Taschenlampe, Lautstärke und Handy-Verknüpfungen. Drei Wege dorthin:",
    ),
    "setup_quick_top_title": (
        "From the top strip",
        "Desde la franja superior",
        "Depuis la barre du haut",
        "Oben in der Leiste",
    ),
    "setup_quick_top_body": (
        r"Tap the toggles button beside the battery, or tap the battery percentage itself.",
        "Toca el botón de interruptores junto a la batería, o el porcentaje de batería.",
        r"Touchez le bouton d\'interrupteurs à côté de la batterie, ou le pourcentage de batterie.",
        "Tippe auf die Schalter-Schaltfläche neben dem Akku oder auf den Akku-Prozentsatz.",
    ),
    "setup_quick_swipe_title": (
        "With a swipe",
        "Con un gesto",
        "Avec un geste",
        "Mit einer Geste",
    ),
    "setup_quick_swipe_body": (
        "Swipe down anywhere on the home screen.",
        "Desliza el dedo hacia abajo en cualquier parte de la pantalla de inicio.",
        r"Balayez vers le bas n\'importe où sur l\'écran d\'accueil.",
        "Wische auf dem Startbildschirm irgendwo nach unten.",
    ),
    "setup_quick_inside_title": (
        r"What\'s inside",
        "Qué hay dentro",
        "Ce qu'il contient",
        "Was drin ist",
    ),
    "setup_quick_inside_body": (
        "Torch, media volume, and one-tap shortcuts to Wi-Fi, Bluetooth, airplane mode, battery saver and location.",
        "Linterna, volumen multimedia y accesos directos a Wi-Fi, Bluetooth, modo avión, ahorro de batería y ubicación.",
        "Lampe, volume multimédia et raccourcis vers le Wi-Fi, le Bluetooth, le mode avion, l'économie de batterie et la localisation.",
        "Taschenlampe, Medienlautstärke und Verknüpfungen zu WLAN, Bluetooth, Flugmodus, Akkuschoner und Standort.",
    ),
    "setting_tutorial": (
        "Tutorial",
        "Tutorial",
        "Tutoriel",
        "Tutorial",
    ),
    "setting_tutorial_body": (
        "Adds the gestures and quick-controls screens to setup. Turn it off to skip them.",
        "Añade las pantallas de gestos y controles rápidos a la configuración. Desactívalo para saltarlas.",
        "Ajoute les écrans gestes et contrôles rapides à la configuration. Désactivez-le pour les sauter.",
        "Fügt der Einrichtung die Bildschirme zu Gesten und Schnellzugriff hinzu. Ausschalten überspringt sie.",
    ),
    "action_show_tutorial": (
        "Show tutorial",
        "Ver tutorial",
        "Voir le tutoriel",
        "Tutorial ansehen",
    ),
}

WELCOME_OLD = {
    "values": r"A calm home screen: your apps, a clock, and nothing you didn't ask for. Four quick choices and you're done.",
    "values-es": "Un inicio tranquilo: tus apps, un reloj y nada que no hayas pedido. Cuatro elecciones y listo.",
    "values-fr": r"Un accueil calme : vos apps, une horloge, et rien de superflu. Quatre choix et c\'est prêt.",
    "values-de": "Ein ruhiger Startbildschirm: deine Apps, eine Uhr und nichts Überflüssiges. Vier Entscheidungen und fertig.",
}

WELCOME_NEW = {
    "values": r"A calm home screen: your apps, a clock, and nothing you didn't ask for. Four quick choices, then a short tour of the gestures.",
    "values-es": "Un inicio tranquilo: tus apps, un reloj y nada que no hayas pedido. Cuatro elecciones y un recorrido corto por los gestos.",
    "values-fr": r"Un accueil calme : vos apps, une horloge, et rien de superflu. Quatre choix, puis un court tour des gestes.",
    "values-de": "Ein ruhiger Startbildschirm: deine Apps, eine Uhr und nichts Überflüssiges. Vier Entscheidungen, dann eine kurze Tour durch die Gesten.",
}

DONE_OLD = {
    "values": r"Swipe up for all apps, long-press anything for options, and the gear holds every setting.",
    "values-es": "Desliza hacia arriba para ver todas las apps, mantén pulsado para opciones y la rueda guarda todos los ajustes.",
    "values-fr": r"Balayez vers le haut pour toutes les apps, appuyez longuement pour les options, et l\'engrenage contient tous les réglages.",
    "values-de": "Nach oben wischen zeigt alle Apps, langes Drücken öffnet Optionen, und das Zahnrad hält alle Einstellungen.",
}

DONE_NEW = {
    "values": r"Swipe up for all apps, tap the toggles in the top strip for quick controls, and the gear holds every setting.",
    "values-es": "Desliza hacia arriba para ver todas las apps, toca los interruptores de la franja superior para los controles rápidos y la rueda guarda todos los ajustes.",
    "values-fr": r"Balayez vers le haut pour toutes les apps, touchez les interrupteurs de la barre du haut pour les contrôles rapides, et l\'engrenage contient tous les réglages.",
    "values-de": "Nach oben wischen zeigt alle Apps, oben in der Leiste auf die Schalter tippen öffnet den Schnellzugriff, und das Zahnrad hält alle Einstellungen.",
}

SETUP_ANCHOR = re.compile(r'^[ \t]*<string name="setup_back">.*?</string>\n', re.M)
SETTINGS_ANCHOR = re.compile(r'^[ \t]*<string name="settings_subtitle">.*?</string>\n', re.M)

SETUP_KEYS = [
    "setup_gestures_title", "setup_gestures_body",
    "setup_gestures_apps_title", "setup_gestures_apps_body",
    "setup_gestures_pages_title", "setup_gestures_pages_body",
    "setup_gestures_organise_title", "setup_gestures_organise_body",
    "setup_quick_title", "setup_quick_body",
    "setup_quick_top_title", "setup_quick_top_body",
    "setup_quick_swipe_title", "setup_quick_swipe_body",
    "setup_quick_inside_title", "setup_quick_inside_body",
]
SETTINGS_KEYS = ["setting_tutorial", "setting_tutorial_body", "action_show_tutorial"]

def xesc(value):
    """Android string resources need every apostrophe escaped as \\'."""
    return re.sub(r"(?<!\\\\)'", r"\\\\'", value)


def replace_once(text, old, new, locale):
    for candidate in (old, xesc(old)):
        if text.count(candidate) == 1:
            return text.replace(candidate, xesc(new))
    raise AssertionError((locale, old))


BS = chr(92)


def xesc_safe(value):
    res = ""
    for pos, ch in enumerate(value):
        if ch == "'" and (pos == 0 or value[pos - 1] != BS):
            res += BS
        res += ch
    return res


xesc = xesc_safe


for index, locale in enumerate(LOCALES):
    path = os.path.join(ROOT, "app", "src", "main", "res", locale, "strings.xml")
    text = io.open(path, encoding="utf-8").read()

    if 'name="setup_gestures_title"' in text:
        print("already updated", locale)
        continue

    for old_map, new_map in ((WELCOME_OLD, WELCOME_NEW), (DONE_OLD, DONE_NEW)):
        text = replace_once(text, old_map[locale], new_map[locale], locale)

    setup_block = "".join(
        '    <string name="%s">%s</string>\n' % (key, xesc(NEW[key][index])) for key in SETUP_KEYS
    )
    match = SETUP_ANCHOR.search(text)
    assert match, locale
    text = text[: match.end()] + setup_block + text[match.end():]

    settings_block = "".join(
        '    <string name="%s">%s</string>\n' % (key, xesc(NEW[key][index])) for key in SETTINGS_KEYS
    )
    match = SETTINGS_ANCHOR.search(text)
    assert match, locale
    text = text[: match.end()] + settings_block + text[match.end():]

    io.open(path, "w", encoding="utf-8").write(text)
    print("updated", locale)
