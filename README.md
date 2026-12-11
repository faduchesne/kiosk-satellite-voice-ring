# Voice Ring – LED status for reSpeaker XVF3800

<p align="center"><img src="assets/icon.png" alt="Icône de Voice Ring" width="128" /></p>

Un plugin pour [Kiosk Satellite](https://kiosksatellite.com) qui allume l'anneau de LEDs d'un micro USB **reSpeaker XVF3800** branché sur ton kiosk selon ce que fait Voice Satellite : repos, écoute, réflexion, réponse. Il règle aussi les niveaux d'entrée du micro.

*English: a Kiosk Satellite plugin that drives the LED ring of a reSpeaker XVF3800 from the Voice Satellite state. The settings page is in French by default; an English build is one command away (see [Langues](#langues)).*

Sans lien avec Seeed Studio, XMOS ni Kiosk Satellite.

## Installation

### Community Plugins (recommandé)

Voice Ring est listé dans [Community Plugins](https://kiosksatellite.com/plugins/). Le bouton ci-dessous l'ouvre dans ton Kiosk Satellite pour l'installer.

[![Install in Kiosk Satellite](https://kiosksatellite.com/img/badges/plugin-add.svg)](https://kiosksatellite.com/redirect/plugin/?repository=faduchesne/kiosk-satellite-voice-ring)

Ou cherche `Voice Ring` dans **Settings > Plugin Manager > Browse plugins** de Kiosk Satellite.

### Manuelle

1. Ouvre **Settings > Plugin Manager** dans Kiosk Satellite et active **Enable Plugins**.
2. Choisis **Add plugin**, colle `https://github.com/faduchesne/kiosk-satellite-voice-ring` et choisis **Preview**.
3. Relis le plugin et choisis **Trust and install**.

## Prérequis

- Un reSpeaker XVF3800 (USB `2886:001a`) branché sur le kiosk.
- Kiosk Satellite 2026.11.14 ou plus récent, avec le Voice Satellite natif activé.
- Android demande une fois l'accès USB au micro. Coche « Toujours utiliser pour cet appareil ».

L'anneau de LEDs demande le firmware 2.0.x du micro.

## Ce que fait le plugin

- Suit le `voice.state` de Kiosk Satellite (aucune entité Home Assistant à choisir).
- Envoie l'effet, la couleur et la luminosité des LEDs au micro par USB (transferts de contrôle constructeur, les mêmes commandes que `xvf_host` de XMOS).
- Prend la main sur l'animation d'origine du micro : avec **Par défaut (au repos)** sur Éteint, l'anneau reste noir tant que l'assistant n'en a pas besoin.
- Envoie les deux réglages de niveau audio à la connexion du micro et à chaque modification.
- Réapplique tout au démarrage du plugin et quand le micro est rebranché. Rien n'est enregistré dans la mémoire flash du micro : débranché, il revient aux valeurs d'usine jusqu'au prochain démarrage du plugin.

## Réglages

| Groupe | Réglage | Rôle |
| --- | --- | --- |
| LEDs | Laisser le plugin contrôler les LEDs | Désactivé : aucune commande LED n'est envoyée, le micro fait ce qu'il veut. Les niveaux audio restent appliqués |
| LEDs | LEDs allumées | Désactivé : les LEDs restent noires quoi que fasse l'assistant. Équivaut à l'interrupteur Home Assistant |
| LEDs | À l'arrêt du plugin | Éteindre les LEDs (par défaut) ou les laisser telles quelles |
| Par défaut (au repos), À l'écoute, Réflexion, Réponse | Effet et couleur | Éteint, Respiration, Fixe ou Arc-en-ciel, plus une couleur (utilisée par Respiration et Fixe) |
| Mode nuit | Éteindre les LEDs la nuit, Début de la nuit, Fin de la nuit | Garde les LEDs noires entre deux heures (`HH:MM`, peut passer minuit) |
| Apparence | Luminosité | De 1 à 255, envoyée au micro comme luminosité des LEDs. La couleur n'est jamais modifiée. La documentation du micro ne cite que Respiration et Arc-en-ciel pour ce réglage : vérifie-le en Fixe |
| Apparence | Inverser rouge et bleu | À activer si les couleurs sortent avec le rouge et le bleu échangés |
| Niveau audio | Gain de sortie du canal ASR | `AEC_ASROUTGAIN`, le gain fixe du canal 2 du micro (1,0 = usine). Baisse-le si le son sature |
| Niveau audio | Gain des micros avant traitement | `AUDIO_MGR_MIC_GAIN` (90 = usine). Le seul gain qui agit avant l'écrêtage du micro |

Par défaut : éteint au repos, bleu fixe à l'écoute, bleu en respiration pendant la réflexion, vert fixe pendant la réponse. La réflexion est brève, souvent environ une seconde : donne-lui une couleur à elle, par exemple orange, si tu veux la voir.

## Home Assistant

Avec ESPHome activé dans Kiosk Satellite, deux entités apparaissent dans Home Assistant et dans les Relevés du plugin :

- **LEDs**, un interrupteur : identique au réglage *LEDs allumées*.
- **Effet des LEDs (repos)**, un sélecteur : identique à l'effet par défaut. Ses noms suivent la langue du kiosk.

Une modification faite depuis Home Assistant est enregistrée dans les réglages du plugin.

## Langues

Français, anglais et espagnol.

- Ce que le plugin affiche pendant qu'il tourne (ligne d'état, noms des entités Home Assistant) **suit la langue du kiosk**. Toute autre langue passe en anglais.
- Le texte de la **page de réglages** ne peut pas suivre la langue du kiosk : le SDK 1 des plugins n'a pas de manifeste traduit, donc un seul texte est figé à la compilation. Le plugin publié est **en français**. Pour avoir la page dans une autre langue, compile ta propre version : voir ci-dessous.

### Construire sa version dans sa langue

Il faut compiler le plugin toi-même, une fois. Compte une dizaine de minutes, surtout pour installer le SDK Android.

**1. Installer les outils** (une seule fois)

- Python 3 et un JDK 17 ou plus récent.
- Un SDK Android avec la plateforme 35 et les build-tools 35.0.0, et la variable `ANDROID_HOME` qui pointe dessus.

Exemple sur macOS avec Homebrew (le dossier peut varier, `brew --prefix` t'aide à le trouver) :

```sh
brew install --cask android-commandlinetools temurin
export ANDROID_HOME="$(brew --prefix)/share/android-commandlinetools"
SDKM="$(command -v sdkmanager || find "$ANDROID_HOME" -name sdkmanager -type f | head -1)"
yes | "$SDKM" --sdk_root="$ANDROID_HOME" "platforms;android-35" "build-tools;35.0.0"
```

**2. Récupérer le code**

```sh
git clone https://github.com/faduchesne/kiosk-satellite-voice-ring
cd kiosk-satellite-voice-ring
```

**3. Compiler dans ta langue** : `en` pour l'anglais, `es` pour l'espagnol, `fr` pour le français.

```sh
./build-lang.sh en
```

Le ZIP est dans `dist/en/` (`dist/es/`, `dist/fr/`). Le manifeste français du dépôt n'est pas modifié.

**4. L'installer sur le kiosk**

Dans Kiosk Satellite : **Settings > Plugin Manager > Developer Tools > Install from ZIP**, puis choisis `dist/en/respeaker-xvf3800-led-state-1.0.0.zip`. Si Voice Ring est déjà installé depuis Community Plugins, cette version le remplace et garde ses réglages.

**5. Vérifier les réglages d'effets**

Ouvre la page du plugin et contrôle les effets de chaque état : Kiosk Satellite peut les remettre à leur valeur par défaut quand la langue de la compilation change. Le plugin comprend les effets enregistrés dans les trois langues, mais pas forcément la liste proposée par le nouveau manifeste.

**Les mises à jour** : une compilation maison ne se met pas à jour toute seule. À chaque nouvelle version de Voice Ring, refais les étapes 2 à 4 (`git pull` au lieu de `git clone`).

### Ajouter une autre langue

Aucune autre langue n'est fournie, mais l'ajouter ne demande que de la traduction :

1. Dans `src/fr/fabou/kiosk/respeakerled/Msg.java` : ajoute le code de la langue (par exemple `"de"`) à `LANGUAGES`, une ligne à `EFFECTS` et à `LEAVE_AS_IS`, et un texte à la fin de chaque ligne de `TABLE`, dans le même ordre.
2. Dans `locales/gen_manifests.py` : ajoute le code à `LANGS` et une traduction à chaque ligne des tables (`DESCRIPTION`, `EFFECTS`, `STOP`, `GROUPS`, `TEXT`, `STATE_TITLES`). Les listes `EFFECTS` et `STOP` doivent correspondre aux textes de `Msg.java`.
3. Lance `python3 locales/gen_manifests.py`, puis `python3 tools/test.py` qui vérifie que tout est cohérent, puis `./build-lang.sh de`.

Les pull requests avec de nouvelles langues sont les bienvenues.

## Vie privée

Le plugin ne lit que l'état de Voice Satellite (repos, écoute, réflexion, réponse) et ne parle qu'au micro USB. Il n'envoie rien sur le réseau et ne lit ni audio, ni parole, ni texte.

## Notes

- Le plugin prend un overlay invisible de 1 dp pour obtenir un `Context` Android, que le SDK des plugins n'expose pas autrement.
- L'icône est un dessin original, créé par `locales/make_icon.py`. Elle n'utilise aucun logo de Seeed Studio, XMOS ou Kiosk Satellite.

## Compilation

Prérequis : voir « Construire sa version dans sa langue » plus haut. Ensuite :

```sh
python3 tools/test.py              # vérifie les manifestes et la logique du plugin
python3 tools/build.py             # page de réglages en français, ZIP dans dist/
./build-lang.sh en                 # autre langue (en, es, fr), ZIP dans dist/en/
```

Installe le ZIP avec **Settings > Plugin Manager > Developer Tools > Install from ZIP**.

## Versions

Une version est compilée par GitHub Actions quand une release est publiée sur un tag en `v`, par exemple `v1.0.0`. Le workflow joint le manifeste, le ZIP et sa somme de contrôle.

## Licence

Apache-2.0. Voir [LICENSE](LICENSE).
