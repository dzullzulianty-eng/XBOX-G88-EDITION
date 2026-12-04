# Xbx16 — Stage 6: Adaptive FPS & Thermal

> **Stage 6.2 supersedes the runtime-scale behavior described in this note.**
> The first valid Vulkan `DEVICE_CREATE` now locks render scale for the full
> backend session. Thermal changes are applied to the next game launch, not
> during `DEVICE_RESET`, so render targets and the bilinear presentation path
> do not visibly switch resolution mid-game.


## Scope

Stage 6 extends the existing Android thermal manager and native NV2A/video
mode reporting. It does not replace the app, dashboard, FEX CPU/JIT, HLE GPU,
Vulkan renderer, audio path, controller path, game storage, or per-game settings.

The supplied ZIP contains explicit engineering notes for Stages 1–3. It also
contains the existing `OverlayPacer`, frame statistics, and thermal manager;
separate Stage 4/5 note files were not present in this snapshot. Stage 6 was
based on the implementation found in this ZIP, not on assumptions about
missing stage documents.

## Implemented

### 1. Xbox-mode-aware Android frame pacing hint

- Added the saved **Adaptive frame pacing** option (enabled by default) in
  Settings → Graphics.
- Native NV2A exposes a read-only effective display rate: the selected Xbox
  video mode (50 or 60 Hz) multiplied by the title's existing refresh
  multiplier (1–4, when a supported mod uses it).
- The rate is published atomically for JNI reads. It does not write or modify
  the guest vblank period.
- On Android 11 / API 30 and newer, the activity passes that rate to the
  game's `Surface.setFrameRate` hint. Android 12 / API 31 and newer requests
  seamless-only mode changes. On older Android releases, existing
  Choreographer/vblank synchronization remains in place.
- The hint is cleared when the game activity pauses or is destroyed, and is
  reapplied if SDL replaces the Surface.
- The FPS overlay reports the Xbox display-mode rate for diagnostics.

This is a compositor/display-mode hint, not a hard FPS limiter. It does not
sleep the emulation thread, drop guest frames, change NV2A vblank, or change
Xbox CPU/device timing. A device may ignore an unsupported refresh rate or
choose a compatible display mode.

### 2. Thermal render-scale ladder (session locked by Stage 6.2)

- Below `MODERATE`, the preferred global/per-game render scale is selected at launch.
- At `MODERATE`, the next game launch limits effective render scale to at most 1×.
- At `SEVERE` or higher, the next game launch limits effective render scale to at most 0.5× and Android's severe-thermal warning is shown once per severe episode.
- The first valid Vulkan `DEVICE_CREATE` locks the chosen scale for the backend session. A game-issued `DEVICE_RESET` reuses that scale; it cannot resize the HLE surfaces mid-session.
- Thermal callbacks remain active for warnings and status display, but do not send a live render-scale update. Cooling does not trigger a live scale restoration; the preferred scale is reconsidered on the next launch.
- At launch, a thermal-constrained profile selects FXAA off and bilinear upscaling. Stage 6.2 locks that presentation path against runtime debug-property overrides for the complete session. Saved settings and game overrides are not rewritten.
- Stage 2's explicit **Force low-load for every game** remains a separate preference and still uses its existing 1× profile.

The 0.5× scale is validated against Vulkan dimension limits before it is committed. Existing small-surface compatibility exceptions remain unchanged. Stage 6.2 adds a native regression test for session locking; it does not force a GPU reset or change the guest's frame cadence.

### 3. Preserve Xbox timing

- Thermal adaptation no longer calls `nativeSetUncapped(false)` at runtime.
- `RunSettings` no longer treats a thermal state by itself as a request to
  change the title's uncapped/vblank behavior.
- Thermal adaptation changes output render quality only. It does not modify
  the guest vblank period, the guest clock, CPU/JIT speed, audio sample clock,
  or game logic timing.
- The user's explicit uncapped setting and explicit Force low-load setting
  retain their pre-existing behavior. This stage does not silently rewrite
  either preference.

### 4. Policy tests

Added JVM unit tests for:

- 50/60/120/240 Hz frame-rate hints and the invalid-rate fallback;
- disabling the frame-rate hint;
- render-scale limits at moderate and severe thermal states;
- low-load precedence and disabling thermal adaptation.

## Helio G70 profile guidance

For a Mali-G52 MC2 phone such as a Helio G70 device, start with the system
Vulkan driver, 1× render scale, FXAA off, bilinear upscaling, and adaptive
thermal management enabled. Avoid 2×–4× render scale until a game has been
measured on the actual device. Do not install an Adreno/Turnip driver on a
Mali device.

The policy cannot force CPU/GPU frequencies or cool the phone. Android's
thermal status is a coarse platform level, not a Celsius temperature. The
result still depends on the OEM thermal policy, display, driver, workload,
ambient temperature, and game.

## Validation performed for this source update

- Checked the settings key, UI switch, JNI declaration, and exported JNI
  implementation are connected.
- Checked the native refresh hint is atomically published and read-only; it is
  not used to change `g_frame_ns` or the guest vblank period.
- Checked the thermal callback and launch policy no longer override the
  uncapped/vblank option based only on thermal state.
- Compiled the pure Kotlin adaptive policy with the local Kotlin compiler and
  ran a standalone harness: all 13 boundary checks passed. JUnit test source
  cases were added, but the Gradle test task could not run in this environment.
- Ran a Clang syntax-only check on the modified `native/dev/nv2a.c` using a
  small local stub for Android's system-property header; it passed.
- Parsed Android string resources and checked for duplicate string names.
- Compared the working tree against a fresh extraction of the uploaded ZIP;
  confirmed only the listed Stage 6 files were added or changed and no files
  were deleted. Changed text files have no trailing whitespace.

## Not verified in this environment

- A full Android Kotlin/Gradle build was not available because this runtime
  does not contain the Android SDK platform/build-tools or a cached Gradle
  9.1.0 distribution.
- A complete native `hakuxcore` rebuild was not available because the archive
  still lacks the configured external dependency bundle and built native
  libraries required by `android/README.md`.
- No APK was produced, and no Helio G70 physical-device test was performed.
  SurfaceFlinger behavior, actual FPS, frame-time stability, heat, and battery
  use still need validation on the target phone.

## Next device validation

1. Build the native core from this source and run `tools/native/app-libs.sh`
   before building the APK; otherwise the APK may contain an older JNI library
   without `nativeGetConsoleRefreshRate`.
2. On Android 11+, verify the log line `frame pacing: Surface hint ...` and
   compare Xbox 50/60 Hz video modes. Test a 120 Hz mod only on a panel that
   supports a compatible refresh mode.
3. Run the same game for at least 20–30 minutes at 1× and record FPS, average
   and last frame time, Android thermal status, battery temperature as shown
   by the phone's own diagnostics, and whether the HLE GPU device resets.
4. Verify the initial launch selects the expected scale for the current Android
   thermal status, then trigger a game DEVICE_RESET and confirm the logged
   session scale does not change.
5. Confirm the bilinear path remains selected despite changes to
   `debug.hakux.present`; then verify gameplay speed, audio pitch, input
   response, and save/load behavior remain unchanged through thermal events.


## Stage 6.1 follow-up

See `XBX16_STAGE6_ECO_NOTES.md` for the opt-in 0.5× Eco render profile. The
original 1× Helio G70 guidance remains a conservative compatibility baseline;
the new Eco profile is the battery-first alternative to A/B test on the actual
phone.
