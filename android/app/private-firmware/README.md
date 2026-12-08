# Personal firmware APK bundling

This directory is the **local-only input folder** for a personal-use APK build.
The PUP binaries are proprietary firmware files. Do not commit them, upload them
to this public repository, or publish an APK that contains them.

## Required local files

Place the verified files in this directory using these exact filenames:

| File | Expected size (bytes) |
|---|---:|
| `PSVUPDAT.PUP` | 133,834,240 |
| `PSP2UPDAT_FONT.PUP` | 56,768,512 |
| `PSP2UPDAT_PREINST.PUP` | 128,798,720 |

Gradle verifies each file's exact size and pinned SHA-256 before copying it into
the APK assets. A missing or mismatched file stops the build. The source PUP is
never renamed, rewritten, or deleted by the build task. The font and pre-install
packages may both have the upstream download filename `PSP2UPDAT.PUP`; keep the
originals untouched and stage distinct local copies under the two names shown above.

## Build a personal APK with embedded PUP assets

From the repository's `android` directory:

```bash
./gradlew :app:verifyReleaseFirmwareAssets \
  -PprivateFirmwareBundle=true \
  -PembedPrivateFirmware=true
```

To use a different local folder without moving the original PUP files:

```bash
./gradlew :app:verifyReleaseFirmwareAssets \
  -PprivateFirmwareBundle=true \
  -PembedPrivateFirmware=true \
  -PprivateFirmwareDir=/absolute/path/to/your/private/pups
```

The resulting APK contains all three PUP assets. On first firmware setup, the
Android installer verifies each embedded asset again, copies it into the
app-private `files/private-firmware` folder, then passes the copy to Vita3K's
native installer. Existing PUPs are reused when verified. Existing files are
preserved, and PUPs are not automatically deleted after installation.

The three source files total about 305 MiB. The installed APK plus its persistent
private copies need substantial free storage; allow at least 700 MiB before
building/installing, in addition to the space required for the installed Vita
firmware and game data.

## GitHub Actions and repository privacy

The current GitHub repository is public. Its hosted workflow cannot read files
from a phone's `/sdcard/Download` directory, and GitHub Actions artifacts from a
public repository are not a safe place to distribute proprietary firmware.
The normal public workflow therefore remains a non-embedded build. Run the
embedded build locally from a private working copy with PUP files you are
authorized to use. The root `.gitignore` excludes PUP files in this directory
to prevent accidental commits.
