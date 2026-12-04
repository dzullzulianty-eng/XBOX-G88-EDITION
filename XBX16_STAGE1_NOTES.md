# Xbx16 — Stage 1 notes

This source tree is a conservative first customization of the hakuX Original Xbox Android emulator. Existing package IDs, namespaces, native-core entry points, game storage, and per-game settings remain in place.

## Changes in this stage

- Renamed the Android launcher label and visible app copy to **Xbx16**. Debug builds show **Xbx16 Debug**.
- Added a dark midnight UI palette with restrained cyan and violet accents. New installs default to dark mode; a saved theme selection is preserved.
- Added Xbx16 branding above the library toolbar.
- Added **Low Load / Mali compatibility** in Settings → Graphics. It sets global render scale to 1x, turns off uncapped presentation and FXAA, and selects bilinear upscaling. Existing per-game overrides are deliberately not rewritten and can supersede these global values.
- Added a Mali-driver note when Android exposes `/dev/mali0`. This is a device-node heuristic, not a precise GPU model detector.

## Compatibility limits

The supplied project is an **Original Xbox** emulator, not Xbox 360 or Xbox One. Its Gradle configuration currently packages only `arm64-v8a`, requires Android API 28 or newer, and the native renderer requires Vulkan. This stage does not add 32-bit support, non-Vulkan rendering, or universal game compatibility.

The native GPU core has not been changed in this stage. A low-load preset can reduce rendering work, but it cannot directly control device temperature, guarantee a stable frame rate, repair unsupported game behavior, or fix driver-level GPU loss. Mali compatibility must be verified on real hardware with the actual Vulkan driver and game logs.

## Build status for the supplied archive

The archive does not contain the FEX submodule source (`external/fex` is empty), the external native dependency bundle (`NC_DEPS`), or the built `libhakuxcore.so` under `android/app/src/main/jniLibs/arm64-v8a`. The Android wrapper also needs Gradle 9.1.0 from `services.gradle.org`; this environment had no network access, so Kotlin compilation could not be run here. Consequently, this is an updated **source project**, not a verified installable APK.

Follow `android/README.md` after restoring the native dependencies and building the native core. Run `tools/native/app-libs.sh` before assembling the APK so the current native libraries, rather than stale or missing libraries, are packaged.
