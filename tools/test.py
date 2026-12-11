#!/usr/bin/env python3
"""Checks Voice Ring without a device: the three manifests, then the plugin's logic against the SDK."""
import json
import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from android_sdk import android_platform

root = Path(__file__).resolve().parents[1]

# 1. The manifests: valid JSON, same settings in every language, labels the Java code understands.
manifest = json.loads((root / 'kiosk-satellite-plugin.json').read_text(encoding='utf-8'))
assert manifest['icon'] == 'icon.png' and (root / 'assets' / manifest['icon']).is_file()
assert len(manifest['settings']) <= 50
msg_source = (root / 'src/fr/fabou/kiosk/respeakerled/Msg.java').read_text(encoding='utf-8')
reference = None
declared = re.search(r'LANGUAGES = \{([^}]*)\}', msg_source).group(1)
languages = re.findall(r'"([a-z]{2,3})"', declared)
found = sorted(p.name.split('.')[1] for p in (root / 'locales').glob('kiosk-satellite-plugin.*.json'))
assert found == sorted(languages), f'Msg.LANGUAGES {languages} and locales/ {found} differ'
for lang in languages:
    localized = json.loads((root / 'locales' / f'kiosk-satellite-plugin.{lang}.json').read_text(encoding='utf-8'))
    for key in ('id', 'version', 'minAppVersion', 'capabilities', 'entryClass'):
        assert localized[key] == manifest[key], f'{lang}: {key} differs from kiosk-satellite-plugin.json'
    shape = [(s['key'], s['type']) for s in localized['settings']]
    assert reference is None or shape == reference, f'{lang}: settings differ'
    reference = shape
    for setting in localized['settings']:
        if setting['type'] == 'select':
            assert setting['default'] in setting['options'], setting['key']
            if setting['key'] == 'stopBehavior':
                assert f'"{setting["options"][1].lower()}"' in msg_source, f'{lang}: Msg.LEAVE_AS_IS does not know "{setting["options"][1]}"'
            if setting['key'].endswith('Effect'):
                for label in setting['options']:
                    assert f'"{label}"' in msg_source, f'{lang}: Msg.java does not know "{label}"'
english = json.loads((root / 'locales' / 'kiosk-satellite-plugin.en.json').read_text(encoding='utf-8'))
assert manifest == english, 'kiosk-satellite-plugin.json must be the English manifest (run python3 locales/gen_manifests.py)'
print('manifests ok')

# 2. The plugin's logic, compiled against the SDK and the Android platform.
java_home = os.environ.get('JAVA_HOME')
def tool(name):
    return str(Path(java_home) / 'bin' / name) if java_home else name
sdk_root = Path(os.environ.get('ANDROID_HOME', os.environ.get('ANDROID_SDK_ROOT', str(Path.home() / 'android-sdk'))))
try:
    platform = str(android_platform(sdk_root))
except ValueError as error:
    raise SystemExit(str(error)) from error
sources = [*sorted((root / 'sdk/src').rglob('*.java')), *sorted((root / 'src').rglob('*.java')), *sorted((root / 'tests').rglob('*.java'))]
with tempfile.TemporaryDirectory(prefix='voice-ring-test-') as directory:
    subprocess.run([tool('javac'), '--release', '8', '-encoding', 'UTF-8', '-cp', platform, '-d', directory, *map(str, sources)], check=True)
    subprocess.run([tool('java'), '-ea', '-Dfile.encoding=UTF-8', '-cp', os.pathsep.join([directory, platform]),
                    'fr.fabou.kiosk.respeakerled.RespeakerLedTest'], check=True, cwd=root)
