# Changelog

## 1.0.1

- The settings page, the plugin's name and description are now **in English** by default, as Community Plugins requires. French and Spanish builds stay available with `./build-lang.sh fr` or `./build-lang.sh es`.
- The README is in English, with a French section at the end.
- Removed files that are not part of the plugin (`.DS_Store`, `tools/community_plugins.py`) and fixed `.gitignore`.
- No change to what the plugin does. The plugin id is unchanged, so settings carry over.

## 1.0.0

First public release.

- Lights the LED ring of a reSpeaker XVF3800 from Voice Satellite's state in Kiosk Satellite: idle, listening, thinking, answering. Each state has its own effect (Off, Breathing, Solid, Rainbow) and color.
- A brightness setting for all effects, a red/blue swap, and a choice of what the LEDs do when the plugin stops.
- Settings to hand the LEDs back to the microphone or keep them dark, and a night mode between two times.
- A **LEDs** switch and a **LED effect (idle)** select for Home Assistant.
- Two audio level settings that act at the microphone: the gain before processing and the ASR channel's output gain.
- Status messages in English, French and Spanish, following the kiosk's language.
- Needs Kiosk Satellite 2026.11.14 or newer.

---

*Français : la 1.0.1 passe la page de réglages en anglais par défaut (exigence de Community Plugins). Les versions française et espagnole se compilent avec `./build-lang.sh fr` ou `es`.*
