#!/usr/bin/env python3
"""Validate that a packaged APK contains the app and required ARM64 core libs."""
from __future__ import annotations

import sys
import zipfile
from pathlib import Path


def main() -> int:
    if len(sys.argv) != 2:
        print(f"usage: {Path(sys.argv[0]).name} <apk>", file=sys.stderr)
        return 2

    apk = Path(sys.argv[1])
    if not apk.is_file() or apk.stat().st_size == 0:
        print(f"APK is missing or empty: {apk}", file=sys.stderr)
        return 1

    required = {
        "AndroidManifest.xml",
        "classes.dex",
        "lib/arm64-v8a/libhakuxcore.so",
        "lib/arm64-v8a/libSDL3.so",
    }

    try:
        with zipfile.ZipFile(apk) as archive:
            names = archive.namelist()
            entries = set(names)
            duplicate_required = sorted(name for name in required if names.count(name) > 1)
            if duplicate_required:
                print("APK contains duplicate required entries:", file=sys.stderr)
                for entry in duplicate_required:
                    print(f"  {entry}", file=sys.stderr)
                return 1
            missing = sorted(required - entries)
            if missing:
                print("APK is incomplete; missing entries:", file=sys.stderr)
                for entry in missing:
                    print(f"  {entry}", file=sys.stderr)
                return 1

            empty = sorted(
                name for name in required
                if archive.getinfo(name).file_size <= 0
            )
            if empty:
                print("APK contains empty required entries:", file=sys.stderr)
                for entry in empty:
                    print(f"  {entry}", file=sys.stderr)
                return 1

            corrupt = archive.testzip()
            if corrupt:
                print(f"APK ZIP CRC verification failed at: {corrupt}", file=sys.stderr)
                return 1
    except zipfile.BadZipFile as exc:
        print(f"Invalid APK/ZIP: {exc}", file=sys.stderr)
        return 1

    print("APK verification OK: manifest, dex, ARM64 core libraries, ZIP CRC")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
