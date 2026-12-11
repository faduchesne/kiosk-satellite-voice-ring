# Changelog

## 1.1.0

- New: show a Kiosk Satellite timer on the LED ring. A running timer lights an arc that shrinks as time runs out, a paused one shows it dimmed and a ringing one blinks the whole ring. It only shows while the assistant is idle, and night mode and **LEDs on** still keep the ring dark. Off by default: turn on **Show timers on the LED ring** in the new **Timer** group, which also sets the two colors and where the arc starts.
- The arc needs the microphone's ring mode, which comes with USB firmware 2.0.7 or later. The plugin checks once per connection that the microphone reports the ring effect back. On older firmware it shows the timer on the whole ring in one color that follows the time left instead: green while more than half is left, the timer color down to a fifth, then the "ringing" color, blinking in the last 8 %. Paused: the same color, dimmed. Ringing: the "ringing" color blinks.
- Needs Kiosk Satellite 2026.12.11 or newer for timers. On an older version the plugin logs it and everything else works as before. The minimum version for the plugin itself is unchanged.
- New setting **AGC maximum gain** in the Audio level group (default 64, the microphone's factory value, so nothing changes until you touch it). The microphone's automatic gain control waits at this gain in silence and takes a moment to come down when someone speaks, which can clip the first syllables. Lowering it softens that moment. It writes `PP_AGCMAXGAIN`. Nothing is written to the microphone's flash memory.
- The plugin now reads the audio gains back from the microphone after sending them. A USB write that goes through does not prove the microphone applied the value. The `Gains:` log line gives a verdict for each of the three (`kept`, `NOT kept` or `unreadable`).
- New log lines for diagnosis, read only: `XVF3800 chain: ...` shows the microphone's firmware version, AGC (on/off, maximum gain, target level, current gain), limiter, ASR output switch and gain, and left and right outputs; `Ring mode accepted` or `Ring mode refused` says which timer display applies. When a value cannot be read, the line shows the status the microphone answered with.
- No change to the other settings. The plugin id is unchanged, so settings carry over.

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

*Français : la 1.1.0 ajoute l'affichage d'un minuteur sur l'anneau de LEDs (désactivé par défaut, Kiosk Satellite 2026.12.11 requis ; arc avec le firmware 2.0.7 ou plus, une couleur selon le temps restant avec un firmware plus ancien), un réglage « AGC maximum gain » et des lignes de diagnostic dans le journal. La 1.0.1 passe la page de réglages en anglais par défaut (exigence de Community Plugins). Les versions française et espagnole se compilent avec `./build-lang.sh fr` ou `es`.*
