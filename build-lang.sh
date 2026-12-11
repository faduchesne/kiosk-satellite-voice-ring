#!/bin/bash
# Builds the plugin with the settings page in one language:  ./build-lang.sh en   (en, fr, es or a language you added)
#
# Kiosk Satellite's plugin SDK 1 reads one fixed manifest, so the text of the settings page cannot follow
# the kiosk's language at run time. It is chosen here, when the plugin is built. What the plugin says while
# it runs (status line, Home Assistant entity names) does follow the kiosk's language.
#
# The project is copied to a temporary folder, so kiosk-satellite-plugin.json (the French one that GitHub
# releases are built from) is never changed. The result is in dist/<lang>/.
set -euo pipefail
cd "$(dirname "$0")"
lang="${1:-fr}"
if [ ! -f "locales/kiosk-satellite-plugin.$lang.json" ]; then
  echo "Langue inconnue : $lang. Disponibles : $(ls locales | sed -n 's/^kiosk-satellite-plugin\.\(.*\)\.json$/\1/p' | tr '\n' ' ')"
  exit 1
fi

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
cp -R . "$work/project"
rm -rf "$work/project/dist" "$work/project/.git"
cp "locales/kiosk-satellite-plugin.$lang.json" "$work/project/kiosk-satellite-plugin.json"

(cd "$work/project" && bash -c "${BUILD_CMD:-python3 tools/build.py}")

mkdir -p "dist/$lang"
cp "$work/project/dist/"* "dist/$lang/"
echo "Terminé : dist/$lang/"
ls -1 "dist/$lang/"
