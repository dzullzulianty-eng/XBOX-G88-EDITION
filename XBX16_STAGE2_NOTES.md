# Xbx16 — Stage 2 engineering notes

Stage 2 continues the Stage 1 Xbx16 Android wrapper changes. The existing
application ID, Kotlin package, native-core entry points, game storage,
controller code, and native source are retained.

## Implemented

### 1. Device compatibility diagnostics

Added `data/DeviceDiagnostics.kt` and a read-only report in Settings →
Graphics. The report includes:

- Device model, Android version, SoC/hardware identifier, and primary ABI.
- Android's declared Vulkan hardware level and API version, when exposed.
- GPU family inferred from `/dev/mali0` or `/dev/kgsl-3d0`.
- Total RAM, app memory class, and Android's low-RAM classification.
- Current Android thermal status on API 29 and newer.
- A concise starting profile and driver guidance.

GPU family is intentionally labelled a *heuristic*. Android does not expose
a universal GPU-name API through the ordinary PackageManager interface. A
Mali-family result is not proof of a specific Mali model, such as Mali-G52.
The Vulkan API version is decoded from Android's documented feature-version
encoding.

The report can be copied to the clipboard. The same device diagnostics are
also added to the session metadata in the exported log archive.

### 2. Force low-load profile

Added an opt-in setting, **Force low-load for every game**. The one-tap
Low Load / Mali compatibility action applies the conservative global values
and enables this enforcement option.

When enabled, the effective launch arguments use:

- Render scale: 1x (native).
- Uncapped presentation: off (normal display synchronization).
- FXAA: off.
- Upscaling: bilinear.

The values stored in each game's override record are not deleted or edited.
They are temporarily ignored only for the four settings above while this
global enforcement option is enabled. Turning it off restores those saved
overrides. Other settings, including aspect ratio, shader options, and Xbox
video modes, are unchanged.

### 3. Diagnostics and branding

Exported archives are named `Xbx16-logs-...`; session metadata includes the
Xbx16 version and the device capability report. Existing crash/ANR/native
exit-reason collection is left intact.

## Validation performed

- All Android resource XML files and the manifest parse successfully.
- All string resources referenced by the edited Settings screen exist.
- No duplicate string resource names were found.
- `DeviceDiagnostics.kt` compiles against local API-shape stubs for the
  Android services it calls.
- The full Android build was attempted with `./gradlew --offline assembleDebug`
  but could not start: Gradle 9.1.0 is not cached and the environment cannot
  resolve `services.gradle.org` (`UnknownHostException`).

Therefore this deliverable is an updated **source project**, not a verified
APK. A complete Gradle build and device tests are still required.

## Compatibility limits and next checks

The supplied project remains an Original Xbox emulator requiring an
arm64-v8a Android device with Vulkan and Android API 28 or newer. This stage
does not add 32-bit support, a non-Vulkan renderer, Xbox 360/One emulation,
or universal game compatibility. It does not modify the native Vulkan/HLE
renderer, because meaningful GPU-driver or shader changes need a full native
build and tests on actual Mali hardware.

On a Mali Helio G70 device, test the system Vulkan driver first, apply the
low-load profile, launch one game at a time, and capture the exported logs
when a game stutters or crashes. Do not install an Adreno Turnip package on a
Mali device. Record the exact device/Android build, game title, graphics
settings, FPS/stutter overlay, and whether the crash is repeatable.
