#!/usr/bin/env bash
# Verify the Gradle 8.13 Wrapper JAR against Gradle's published SHA-256.
# --repair downloads the matching upstream wrapper and only replaces the local
# file after the downloaded bytes match the published checksum. The source is
# the official Gradle v8.13.0 tag; the checksum is checked against Gradle's
# published release-checksum catalog.
set -euo pipefail

here=$(cd "$(dirname "$0")/../.." && pwd)
jar="$here/android/gradle/wrapper/gradle-wrapper.jar"
expected='81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f'
legacy_gradle_86='d3b261c2820e9e3d8d639ed084900f11f4a86050a8f83342ade7b6bc9b0d2bdd'
expected_distribution='20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78'
url='https://raw.githubusercontent.com/gradle/gradle/v8.13.0/gradle/wrapper/gradle-wrapper.jar'
mode=${1:---check}

[ -f "$jar" ] || { echo "Gradle wrapper JAR not found: $jar" >&2; exit 1; }
properties="$here/android/gradle/wrapper/gradle-wrapper.properties"
[ -f "$properties" ] || { echo "Gradle wrapper properties not found: $properties" >&2; exit 1; }
grep -Fqx 'distributionUrl=https\://services.gradle.org/distributions/gradle-8.13-bin.zip' "$properties" || {
  echo "Gradle wrapper distributionUrl is not pinned to Gradle 8.13 -bin." >&2
  exit 1
}
grep -Fqx "distributionSha256Sum=$expected_distribution" "$properties" || {
  echo "Gradle 8.13 distribution SHA-256 is missing or incorrect." >&2
  exit 1
}
case "$mode" in
  --check|--repair) ;;
  *) echo "Usage: $0 [--check|--repair]" >&2; exit 2;;
esac

sha256() {
  if command -v sha256sum >/dev/null 2>&1; then
    sha256sum "$1" | awk '{print $1}'
  elif command -v shasum >/dev/null 2>&1; then
    shasum -a 256 "$1" | awk '{print $1}'
  elif command -v python3 >/dev/null 2>&1; then
    python3 - "$1" <<'PYHASH'
import hashlib, sys
h = hashlib.sha256()
with open(sys.argv[1], "rb") as f:
    for chunk in iter(lambda: f.read(1024 * 1024), b""):
        h.update(chunk)
print(h.hexdigest())
PYHASH
  else
    echo "Need sha256sum, shasum, or Python 3 to verify Gradle wrapper integrity." >&2
    return 1
  fi
}

actual=$(sha256 "$jar")
if [ "$actual" = "$expected" ]; then
  echo "Gradle 8.13 Wrapper JAR checksum: OK"
  exit 0
fi

if [ "$mode" = --check ]; then
  echo "Gradle Wrapper JAR is not the pinned Gradle 8.13 binary." >&2
  echo "  expected Gradle 8.13: $expected" >&2
  echo "  current checksum:     $actual" >&2
  if [ "$actual" = "$legacy_gradle_86" ]; then
    echo "  note: current JAR matches the official Gradle 8.6 Wrapper, not a corrupt/random file." >&2
  fi
  echo "Run tools/native/verify-gradle-wrapper.sh --repair with internet access." >&2
  exit 1
fi

command -v curl >/dev/null 2>&1 || {
  echo "curl is required to repair the Gradle Wrapper JAR; install curl or replace it manually." >&2
  exit 1
}
tmp="$jar.download.$$"
trap 'rm -f "$tmp"' EXIT HUP INT TERM
curl --fail --location --silent --show-error --retry 3 \
  --proto '=https' --proto-redir '=https' \
  --connect-timeout 15 --max-time 120 "$url" --output "$tmp"
actual_download=$(sha256 "$tmp")
if [ "$actual_download" != "$expected" ]; then
  echo "Downloaded Gradle Wrapper JAR failed SHA-256 verification." >&2
  echo "  expected: $expected" >&2
  echo "  actual:   $actual_download" >&2
  exit 1
fi
chmod 0644 "$tmp"
mv -f "$tmp" "$jar"
trap - EXIT HUP INT TERM
echo "Repaired Gradle 8.13 Wrapper JAR; published SHA-256 verified."
