# Voice Ring – LED status for reSpeaker XVF3800

<p align="center"><img src="assets/icon.png" alt="Voice Ring icon" width="128" /></p>

A plugin for [Kiosk Satellite](https://kiosksatellite.com) that lights the LED ring of a **reSpeaker XVF3800** USB microphone plugged into your kiosk according to what Voice Satellite is doing: idle, listening, thinking, answering. It also sets the microphone's input levels.

Not affiliated with Seeed Studio, XMOS or Kiosk Satellite.

*Français : la documentation en français se trouve [plus bas](#documentation-en-français).*

## Installation

### Community Plugins (recommended)

Voice Ring is listed in [Community Plugins](https://kiosksatellite.com/plugins/). The button below opens it in your Kiosk Satellite so you can install it.

[![Install in Kiosk Satellite](https://kiosksatellite.com/img/badges/plugin-add.svg)](https://kiosksatellite.com/redirect/plugin/?repository=faduchesne/kiosk-satellite-voice-ring)

Or search for `Voice Ring` in **Settings > Plugin Manager > Browse plugins** in Kiosk Satellite.

### Manual

1. Open **Settings > Plugin Manager** in Kiosk Satellite and turn on **Enable Plugins**.
2. Choose **Add plugin**, paste `https://github.com/faduchesne/kiosk-satellite-voice-ring` and choose **Preview**.
3. Review the plugin and choose **Trust and install**.

## Requirements

- A reSpeaker XVF3800 (USB `2886:001a`) plugged into the kiosk.
- Kiosk Satellite 2026.11.14 or newer, with the built-in Voice Satellite turned on.
- Android asks once for USB access to the microphone. Tick "Always use for this device".

The LED ring needs microphone firmware 2.0.x.

## What it does

- Follows Kiosk Satellite's `voice.state` (no Home Assistant entity to pick).
- Sends the LED effect, color and brightness to the microphone over USB (vendor control transfers, the same commands as XMOS's `xvf_host`).
- Takes over the microphone's own animation: with **By default (idle)** set to Off, the ring stays dark until the assistant needs it.
- Sends the two audio level settings when the microphone connects and whenever you change them.
- Applies everything again when the plugin starts and when the microphone is replugged. Nothing is written to the microphone's flash memory: unplugged, it returns to its factory values until the plugin next starts.

## Settings

| Group | Setting | What it does |
| --- | --- | --- |
| LEDs | Let the plugin control the LEDs | Off: no LED command is sent and the microphone does what it wants. Audio levels are still applied |
| LEDs | LEDs on | Off: the LEDs stay dark whatever the assistant does. Same as the Home Assistant switch |
| LEDs | When the plugin stops | Turn the LEDs off (default) or leave them as they are |
| By default (idle), Listening, Thinking, Answering | Effect and color | Off, Breathing, Solid or Rainbow, plus a color (used by Breathing and Solid) |
| Night mode | Turn the LEDs off at night, Night starts, Night ends | Keeps the LEDs dark between two times (`HH:MM`, may span midnight) |
| Look | Brightness | 1 to 255, sent to the microphone as its LED brightness. The color itself is never changed. The microphone's documentation only mentions Breathing and Rainbow for this setting: check it with Solid |
| Look | Swap red and blue | Turn it on if the colors come out with red and blue exchanged |
| Audio level | Output gain of the ASR channel | `AEC_ASROUTGAIN`, the fixed gain of the microphone's channel 2 (1.0 = factory). Lower it if the sound clips |
| Audio level | Microphone gain before processing | `AUDIO_MGR_MIC_GAIN` (90 = factory). The only gain that acts before the microphone clips |

Defaults: dark when idle, solid blue while listening, breathing blue while thinking, solid green while answering. Thinking is short, often about a second: give it a color of its own, for example orange, if you want to see it.

## Home Assistant

With ESPHome turned on in Kiosk Satellite, two entities appear in Home Assistant and on the plugin's page in Kiosk Satellite:

- **LEDs**, a switch: same as the *LEDs on* setting.
- **LED effect (idle)**, a select: same as the default effect. Its names follow the kiosk's language.

A change made from Home Assistant is saved in the plugin's settings.

## Languages

English, French and Spanish.

- What the plugin shows while it runs (status line, Home Assistant entity names) **follows the kiosk's language**. Any other language falls back to English.
- The text of the **settings page** cannot follow the kiosk's language: plugin SDK 1 has no translated manifest, so a single text is fixed when the plugin is built. The published plugin is **in English**. For the settings page in French or Spanish, build your own copy: see below.

### Build your own language version

You build the plugin yourself, once. Allow about ten minutes, mostly to install the Android SDK.

**1. Install the tools** (once)

- Python 3 and JDK 17 or newer.
- An Android SDK with platform 35 and build-tools 35.0.0, and `ANDROID_HOME` pointing to it.

Example on macOS with Homebrew (the folder may differ; `brew --prefix` helps you find it):

```sh
brew install --cask android-commandlinetools temurin
export ANDROID_HOME="$(brew --prefix)/share/android-commandlinetools"
SDKM="$(command -v sdkmanager || find "$ANDROID_HOME" -name sdkmanager -type f | head -1)"
yes | "$SDKM" --sdk_root="$ANDROID_HOME" "platforms;android-35" "build-tools;35.0.0"
export JAVA_HOME="$(/usr/libexec/java_home)"
```

**2. Get the code**

```sh
git clone https://github.com/faduchesne/kiosk-satellite-voice-ring
cd kiosk-satellite-voice-ring
```

**3. Build in your language**: `en` for English, `es` for Spanish, `fr` for French.

```sh
./build-lang.sh fr
```

The ZIP is in `dist/fr/` (`dist/es/`, `dist/en/`). The repository's English manifest is left untouched.

**4. Install it on the kiosk**

In Kiosk Satellite: **Settings > Plugin Manager > Developer Tools > Install from ZIP**, then choose `dist/fr/respeaker-xvf3800-led-state-<version>.zip`. If Voice Ring is already installed from Community Plugins, this copy replaces it and keeps its settings.

**5. Check the effect settings**

Open the plugin's page and check each state's effect: Kiosk Satellite may reset them to their default when the build's language changes. The plugin understands effects saved in all three languages, but not necessarily the list offered by the new manifest.

**Updates**: a copy you built does not update itself. For each new Voice Ring version, repeat steps 2 to 4 (`git pull` instead of `git clone`).

### Add another language

No other language is provided, but adding one is only translation work:

1. In `src/fr/fabou/kiosk/respeakerled/Msg.java`: add the language code (for example `"de"`) to `LANGUAGES`, a row to `EFFECTS` and `LEAVE_AS_IS`, and a text at the end of each row of `TABLE`, in the same order.
2. In `locales/gen_manifests.py`: add the code to `LANGS` and a translation to each row of the tables (`DESCRIPTION`, `EFFECTS`, `STOP`, `GROUPS`, `TEXT`, `STATE_TITLES`). The `EFFECTS` and `STOP` lists must match the texts in `Msg.java`.
3. Run `python3 locales/gen_manifests.py`, then `python3 tools/test.py`, which checks that everything is consistent, then `./build-lang.sh de`.

Pull requests with new languages are welcome.

## Privacy

The plugin only reads Voice Satellite's state (idle, listening, thinking, answering) and only talks to the USB microphone. It sends nothing over the network and reads no audio, speech or text.

## Notes

- The plugin takes an invisible 1 dp overlay to obtain an Android `Context`, which the plugin SDK does not expose otherwise.
- The icon is an original drawing, made by `locales/make_icon.py`. It uses no Seeed Studio, XMOS or Kiosk Satellite logo.

## Building

Requirements: see "Build your own language version" above. Then:

```sh
python3 tools/test.py              # checks the manifests and the plugin's logic
python3 tools/build.py             # English settings page, ZIP in dist/
./build-lang.sh fr                 # another language (en, es, fr), ZIP in dist/fr/
```

Install the ZIP with **Settings > Plugin Manager > Developer Tools > Install from ZIP**.

## Releases

GitHub Actions builds a release when you publish one on a `v` tag, for example `v1.0.1`. The workflow attaches the manifest, the ZIP and its checksum.

## License

Apache-2.0. See [LICENSE](LICENSE).

---

# Documentation en français

Voice Ring allume l'anneau de LEDs d'un micro USB **reSpeaker XVF3800** branché sur ton kiosk selon ce que fait Voice Satellite dans Kiosk Satellite : repos, écoute, réflexion, réponse. Il règle aussi les niveaux d'entrée du micro.

La page de réglages du plugin publié est **en anglais** : le SDK 1 des plugins n'a pas de manifeste traduit. Les messages affichés pendant que le plugin tourne (ligne d'état, noms des entités Home Assistant) suivent la langue du kiosk.

Pour avoir la page de réglages en français ou en espagnol, compile ta propre version :

```sh
git clone https://github.com/faduchesne/kiosk-satellite-voice-ring
cd kiosk-satellite-voice-ring
./build-lang.sh fr
```

Il faut Python 3, un JDK 17 ou plus récent et le SDK Android (plateforme 35, build-tools 35.0.0, variable `ANDROID_HOME`). Le détail des étapes, l'installation du ZIP (`dist/fr/`) et la façon d'ajouter une autre langue sont expliqués plus haut, dans « Build your own language version ». Installe le ZIP avec **Settings > Plugin Manager > Developer Tools > Install from ZIP**, puis vérifie les effets de chaque état dans les réglages.

Réglages : un effet (Éteint, Respiration, Fixe, Arc-en-ciel) et une couleur par état (au repos, à l'écoute, réflexion, réponse), la luminosité, un mode nuit, un interrupteur « LEDs » et un sélecteur d'effet pour Home Assistant, et deux réglages de gain audio du micro.
