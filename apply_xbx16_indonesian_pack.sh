#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
MANIFEST="$ROOT/android/app/src/main/AndroidManifest.xml"
LOCALES="$ROOT/android/app/src/main/res/xml/locales_config.xml"
if [[ ! -f "$MANIFEST" || ! -f "$LOCALES" ]]; then
  echo "ERROR: jalankan script dari root proyek Xbx16 setelah ZIP diekstrak."
  exit 1
fi
python3 - "$MANIFEST" <<'PYCODE'
from pathlib import Path
import sys
p=Path(sys.argv[1])
s=p.read_text(encoding='utf-8')
attr='android:localeConfig="@xml/locales_config"'
if attr in s:
    print('OK: localeConfig sudah terpasang; manifest tidak diubah.')
else:
    anchor='    android:roundIcon="@mipmap/ic_launcher_round"\n'
    if s.count(anchor)!=1:
        raise SystemExit('ERROR: baris roundIcon tidak ditemukan secara unik; manifest dibiarkan tanpa perubahan.')
    p.write_text(s.replace(anchor,anchor+'    '+attr+'\n',1),encoding='utf-8')
    print('OK: localeConfig ditambahkan ke tag application.')
PYCODE
cd "$ROOT"
git diff --check
printf '\nPemeriksaan perubahan:\n'
git status --short
