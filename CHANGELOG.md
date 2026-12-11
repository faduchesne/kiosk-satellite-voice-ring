# Journal des modifications

## 1.0.0

Première version publique.

- Allume l'anneau de LEDs d'un reSpeaker XVF3800 d'après l'état de Voice Satellite dans Kiosk Satellite : repos, écoute, réflexion, réponse. Chaque état a son effet (Éteint, Respiration, Fixe, Arc-en-ciel) et sa couleur.
- Un réglage de luminosité pour tous les effets, une inversion du rouge et du bleu, et le choix de ce que font les LEDs à l'arrêt du plugin.
- Des réglages pour rendre les LEDs au micro ou les garder noires, et un mode nuit entre deux heures.
- Un interrupteur **LEDs** et un sélecteur **Effet des LEDs (repos)** pour Home Assistant.
- Deux réglages de niveau audio qui agissent au niveau du micro : le gain avant traitement et le gain de sortie du canal ASR.
- Messages d'état en français, anglais et espagnol, selon la langue du kiosk. Pages de réglages dans les trois langues, choisies à la compilation, en français par défaut.
- Demande Kiosk Satellite 2026.11.14 ou plus récent.

---

*English: first public release. Drives the LED ring of a reSpeaker XVF3800 from the Voice Satellite state, with per-state effects and colors, brightness, night mode, a Home Assistant switch and select, and microphone level settings. Status messages follow the kiosk's language (English, French, Spanish); the settings page is French by default. Needs Kiosk Satellite 2026.11.14 or newer.*
