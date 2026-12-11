#!/usr/bin/env python3
"""Generates kiosk-satellite-plugin.{en,fr,es}.json, and the root kiosk-satellite-plugin.json in the default language, from one table, so the three never drift apart.

Kiosk Satellite's SDK 1 reads one fixed manifest, so the text of the settings page is chosen when the plugin
is built (see build-lang.sh). Everything the plugin says while it runs follows the kiosk's language on its own.

Run from the project root:  python3 locales/gen_manifests.py
"""
import json
import pathlib

LANGS = ("en", "fr", "es")
DEFAULT_LANG = "fr"   # the manifest at the root, the one releases are built from

DESCRIPTION = {
    "en": "Colors the LED ring of a reSpeaker XVF3800 USB microphone plugged into the kiosk according to Voice Satellite's state (idle, listening, thinking, answering), and lets you set the microphone's output levels.",
    "fr": "Colore l'anneau de LEDs d'un micro USB reSpeaker XVF3800 branché sur le kiosk selon l'état de Voice Satellite (repos, écoute, réflexion, réponse), et règle les niveaux de sortie du micro.",
    "es": "Colorea el anillo de LEDs de un micrófono USB reSpeaker XVF3800 conectado al kiosk según el estado de Voice Satellite (reposo, escucha, reflexión, respuesta) y ajusta los niveles de salida del micrófono.",
}

# Effect labels. The Java code recognises all of them in every language, so a saved choice survives a rebuild
# in another language.
EFFECTS = {
    "en": ["Off", "Breathing", "Solid", "Rainbow"],
    "fr": ["Éteint", "Respiration", "Fixe", "Arc-en-ciel"],
    "es": ["Apagado", "Respiración", "Fijo", "Arcoíris"],
}

STOP = {
    "en": ["Turn the LEDs off", "Leave them as they are"],
    "fr": ["Éteindre les LEDs", "Les laisser telles quelles"],
    "es": ["Apagar los LEDs", "Dejarlos como están"],
}

GROUPS = {
    "leds": {"en": "LEDs", "fr": "LEDs", "es": "LEDs"},
    "idle": {"en": "By default (idle)", "fr": "Par défaut (au repos)", "es": "Por defecto (reposo)"},
    "listening": {"en": "Listening", "fr": "À l'écoute", "es": "Escuchando"},
    "processing": {"en": "Thinking", "fr": "Réflexion", "es": "Reflexión"},
    "responding": {"en": "Answering", "fr": "Réponse", "es": "Respuesta"},
    "night": {"en": "Night mode", "fr": "Mode nuit", "es": "Modo noche"},
    "look": {"en": "Look", "fr": "Apparence", "es": "Aspecto"},
    "audio": {"en": "Audio level", "fr": "Niveau audio", "es": "Nivel de audio"},
}

TEXT = {
    "ledControl": {
        "title": {"en": "Let the plugin control the LEDs", "fr": "Laisser le plugin contrôler les LEDs", "es": "Dejar que el plugin controle los LEDs"},
        "description": {
            "en": "Off: the plugin sends no LED command and leaves the microphone's own behavior untouched. Audio levels are still applied.",
            "fr": "Désactivé : le plugin n'envoie aucune commande aux LEDs et laisse le micro faire ce qu'il veut. Les niveaux audio restent appliqués.",
            "es": "Desactivado: el plugin no envía ningún comando a los LEDs y deja el micrófono como está. Los niveles de audio se siguen aplicando.",
        },
    },
    "stopBehavior": {
        "title": {"en": "When the plugin stops", "fr": "À l'arrêt du plugin", "es": "Al detenerse el plugin"},
        "description": {
            "en": "What the LEDs do when the plugin is stopped, disabled or updated.",
            "fr": "Ce que font les LEDs quand le plugin est arrêté, désactivé ou mis à jour.",
            "es": "Qué hacen los LEDs cuando el plugin se detiene, se desactiva o se actualiza.",
        },
    },
    "ledsOn": {
        "title": {"en": "LEDs on", "fr": "LEDs allumées", "es": "LEDs encendidos"},
        "description": {
            "en": "Off: the LEDs stay dark whatever the assistant does. Also available as a switch in Home Assistant.",
            "fr": "Désactivé : les LEDs restent éteintes quoi que fasse l'assistant. Existe aussi comme interrupteur dans Home Assistant.",
            "es": "Desactivado: los LEDs permanecen apagados haga lo que haga el asistente. También existe como interruptor en Home Assistant.",
        },
    },
    "nightMode": {
        "title": {"en": "Turn the LEDs off at night", "fr": "Éteindre les LEDs la nuit", "es": "Apagar los LEDs por la noche"},
        "description": {
            "en": "Between the two times below the LEDs stay dark, whatever the assistant does.",
            "fr": "Entre les deux heures ci-dessous, les LEDs restent éteintes quoi que fasse l'assistant.",
            "es": "Entre las dos horas siguientes los LEDs permanecen apagados haga lo que haga el asistente.",
        },
    },
    "nightStart": {
        "title": {"en": "Night starts (HH:MM)", "fr": "Début de la nuit (HH:MM)", "es": "Inicio de la noche (HH:MM)"},
    },
    "nightEnd": {
        "title": {"en": "Night ends (HH:MM)", "fr": "Fin de la nuit (HH:MM)", "es": "Fin de la noche (HH:MM)"},
    },
    "brightness": {
        "title": {"en": "Brightness", "fr": "Luminosité", "es": "Brillo"},
        "description": {
            "en": "From 1 (very dim) to 255 (full brightness). Applies to all effects.",
            "fr": "De 1 (très faible) à 255 (maximum). S'applique à tous les effets.",
            "es": "De 1 (muy tenue) a 255 (máximo). Se aplica a todos los efectos.",
        },
    },
    "swapRedBlue": {
        "title": {"en": "Swap red and blue (if the colors are wrong)", "fr": "Inverser rouge et bleu (si les couleurs sont fausses)", "es": "Intercambiar rojo y azul (si los colores son erróneos)"},
    },
    "asrOutGain": {
        "title": {"en": "Output gain of the ASR channel (1.0 = factory; lower it to avoid clipping)", "fr": "Gain de sortie du canal ASR (1,0 = usine ; baisse pour éviter la saturation)", "es": "Ganancia de salida del canal ASR (1,0 = fábrica; bájala para evitar saturación)"},
    },
    "micGain": {
        "title": {"en": "Microphone gain before processing (90 = factory)", "fr": "Gain des micros avant traitement (90 = usine)", "es": "Ganancia de los micrófonos antes del procesado (90 = fábrica)"},
    },
}

STATE_TITLES = {
    "idle": {"effect": {"en": "Effect: by default", "fr": "Effet : par défaut", "es": "Efecto: por defecto"},
             "color": {"en": "Color: by default", "fr": "Couleur : par défaut", "es": "Color: por defecto"},
             "description": {
                 "en": "What the LEDs do when the assistant is doing nothing. \"Off\" switches the microphone's own animation off, so the LEDs are kept for the assistant.",
                 "fr": "Ce que font les LEDs quand l'assistant ne fait rien. « Éteint » coupe l'animation d'origine du micro : les LEDs sont alors réservées à l'assistant.",
                 "es": "Qué hacen los LEDs cuando el asistente no hace nada. «Apagado» desactiva la animación propia del micrófono: así los LEDs quedan reservados para el asistente.",
             }},
    "listening": {"effect": {"en": "Effect: listening", "fr": "Effet : à l'écoute", "es": "Efecto: escuchando"},
                  "color": {"en": "Color: listening", "fr": "Couleur : à l'écoute", "es": "Color: escuchando"}},
    "processing": {"effect": {"en": "Effect: thinking", "fr": "Effet : réflexion", "es": "Efecto: reflexión"},
                   "color": {"en": "Color: thinking", "fr": "Couleur : réflexion", "es": "Color: reflexión"}},
    "responding": {"effect": {"en": "Effect: answering", "fr": "Effet : réponse", "es": "Efecto: respuesta"},
                   "color": {"en": "Color: answering", "fr": "Couleur : réponse", "es": "Color: respuesta"}},
}

STATE_DEFAULTS = {
    "idle": (0, "#0080FF"),
    "listening": (2, "#0080FF"),
    "processing": (1, "#0080FF"),
    "responding": (2, "#00C070"),
}


def build(lang):
    t = lambda d: d[lang]
    settings = [
        {"key": "ledControl", "title": t(TEXT["ledControl"]["title"]), "description": t(TEXT["ledControl"]["description"]),
         "type": "boolean", "default": True, "group": t(GROUPS["leds"])},
        {"key": "ledsOn", "title": t(TEXT["ledsOn"]["title"]), "description": t(TEXT["ledsOn"]["description"]),
         "type": "boolean", "default": True, "group": t(GROUPS["leds"])},
        {"key": "stopBehavior", "title": t(TEXT["stopBehavior"]["title"]), "description": t(TEXT["stopBehavior"]["description"]),
         "type": "select", "options": STOP[lang], "default": STOP[lang][0], "group": t(GROUPS["leds"])},
    ]
    for state in ("idle", "listening", "processing", "responding"):
        effect_index, color = STATE_DEFAULTS[state]
        titles = STATE_TITLES[state]
        effect = {"key": state + "Effect", "title": t(titles["effect"]), "type": "select",
                  "options": EFFECTS[lang], "default": EFFECTS[lang][effect_index], "group": t(GROUPS[state])}
        if "description" in titles:
            effect["description"] = t(titles["description"])
        settings.append(effect)
        settings.append({"key": state + "Color", "title": t(titles["color"]), "type": "color",
                         "default": color, "group": t(GROUPS[state])})
    settings += [
        {"key": "nightMode", "title": t(TEXT["nightMode"]["title"]), "description": t(TEXT["nightMode"]["description"]),
         "type": "boolean", "default": False, "group": t(GROUPS["night"])},
        {"key": "nightStart", "title": t(TEXT["nightStart"]["title"]), "type": "string",
         "default": "23:00", "group": t(GROUPS["night"])},
        {"key": "nightEnd", "title": t(TEXT["nightEnd"]["title"]), "type": "string",
         "default": "07:00", "group": t(GROUPS["night"])},
        {"key": "brightness", "title": t(TEXT["brightness"]["title"]), "description": t(TEXT["brightness"]["description"]), "type": "number",
         "min": 1, "max": 255, "step": 1, "default": 128, "group": t(GROUPS["look"])},
        {"key": "swapRedBlue", "title": t(TEXT["swapRedBlue"]["title"]), "type": "boolean",
         "default": False, "group": t(GROUPS["look"])},
        {"key": "asrOutGain", "title": t(TEXT["asrOutGain"]["title"]), "type": "number",
         "min": 0.1, "max": 2.0, "step": 0.05, "default": 1.0, "group": t(GROUPS["audio"])},
        {"key": "micGain", "title": t(TEXT["micGain"]["title"]), "type": "number",
         "min": 10, "max": 150, "step": 5, "default": 90, "group": t(GROUPS["audio"])},
    ]
    return {
        "schemaVersion": 1,
        "apiVersion": 1,
        "id": "respeaker-xvf3800-led-state",
        "name": "Voice Ring – LED status for reSpeaker XVF3800",
        "version": "1.0.0",
        "minAndroidSdk": 24,
        "minAppVersion": "2026.11.14",
        "entryClass": "fr.fabou.kiosk.respeakerled.RespeakerLedPlugin",
        "description": DESCRIPTION[lang],
        "author": "Fabou",
        "license": "Apache-2.0",
        "icon": "icon.png",
        "capabilities": ["host.read", "overlay", "entities"],
        "settings": settings,
        "commands": [],
    }


def main():
    root = pathlib.Path(__file__).resolve().parent
    for lang in LANGS:
        manifest = build(lang)
        keys = [s["key"] for s in manifest["settings"]]
        assert len(keys) == len(set(keys)) <= 50
        for s in manifest["settings"]:
            assert len(s["title"]) <= 120 and len(s.get("description", "")) <= 400, s["key"]
            if s["type"] == "select":
                assert s["default"] in s["options"] and len(set(s["options"])) == len(s["options"]), s["key"]
        (root / f"kiosk-satellite-plugin.{lang}.json").write_text(
            json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        print("écrit", f"kiosk-satellite-plugin.{lang}.json", len(manifest["settings"]), "réglages")
        if lang == DEFAULT_LANG:
            (root.parent / "kiosk-satellite-plugin.json").write_text(
                json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
            print("écrit kiosk-satellite-plugin.json (langue par défaut :", lang + ")")


if __name__ == "__main__":
    main()
