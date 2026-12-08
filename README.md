# Vita3K Android — G88 Edition

Android-focused Vita3K emulator source based on the official Vita3K project, with Android interface, controller, and performance customizations maintained in this repository.

## Build target

- GitHub Actions builds Android ARM64 APK only.
- No Linux, macOS, or Windows build artifacts are produced by this repository's CI.
- Shared Vita3K C++ core, CMake files, and third-party dependencies remain because the Android native target requires them.

## Build with GitHub Actions

Open Actions → Vita3K Android CI and use the artifact named vita3k-<commit>-android-arm64.

Pushes to main and pull requests targeting main run the Android build. A newer run cancels the older Android CI run so the runner queue does not fill with stale builds.

## Local Android build

Requirements: Android SDK/NDK, Java 17, Gradle, CMake, vcpkg, and the pinned Git submodules.

    git submodule update --init --recursive --depth 1 --jobs 8
    bash ./.ci/setup-android.sh
    bash ./.ci/build-android.sh artifacts

The app's configured native ABI is arm64-v8a. Check the Android Gradle configuration before changing supported ABIs.

## Firmware and games

No commercial games or PlayStation Vita firmware are included in this source tree. Use firmware and game dumps that you are legally entitled to use; do not commit personal PUP files, keys, or game data to this public repository.

## Upstream and license

This repository is an independent Android-focused derivative, not an official Vita3K release. The upstream Vita3K project is licensed under GPL-2.0. Preserve upstream and third-party license notices when redistributing modified builds.
