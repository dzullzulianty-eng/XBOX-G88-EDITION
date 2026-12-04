# Xbx16 — Stage 3: CPU/GPU Stability and Thermal Management

> **Historical note:** Stage 6.2 supersedes the live thermal scale / 45-second restore behavior below. Current Vulkan render scale is selected at launch and remains session-locked across `DEVICE_RESET`; see `XBX16_STAGE6_2_NOTES.md`.

## Goal

Stage 3 adds a conservative, Android-aware performance policy for long gaming sessions. It is designed to reduce avoidable heat build-up and large thermal FPS swings without changing the Xbox emulation architecture or deleting saved global/per-game settings.

## Changes

### 1. Android sustained-performance request

- Added the **Adaptive CPU / GPU thermal management** setting (enabled by default).
- While the game activity is in the foreground, Xbx16 checks whether Android reports sustained-performance support.
- If supported and enabled, it requests `Window.setSustainedPerformanceMode(true)`.
- The request is removed when the game activity is paused or destroyed.
- The operating system / device vendor decides how to implement this policy. Xbx16 does not set CPU or GPU frequencies and cannot force a particular power limit.

### 2. Thermal status monitoring

- On Android 10 / API 29 and later, Xbx16 reads `PowerManager.currentThermalStatus` and registers a thermal status listener on the main executor.
- Android thermal status is a coarse level, not a temperature in degrees Celsius.
- At `MODERATE` or higher, the emulator disables uncapped presentation through an atomic native override and requests a 1x HLE GPU render scale.
- The uncapped presentation override is read atomically by the NV2A vblank thread. The HLE render-scale request is also stored atomically and is consumed when the HLE GPU receives its next `DEVICE_CREATE` or `DEVICE_RESET` command. A title that never resets its HLE GPU device may therefore keep its previous render scale until it does.
- At `SEVERE` or higher, the user receives a warning to pause and cool the device. The FPS overlay shows the current thermal level when the FPS display is enabled.
- Once the device remains below `MODERATE` for 45 seconds, Xbx16 restores the previously selected game/global render scale and uncapped preference.

### 3. Saved settings are preserved

- No global or per-game graphics override is rewritten by thermal adaptation.
- The thermal cap is temporary. The previous effective profile is captured at launch and restored after the cooldown period.
- Stage 2's **Force low-load for every game** continues to take precedence. When it is enabled, the profile restored after cooling remains the conservative profile.

### 4. Native thread-safety

- `g_render_scale` uses compiler atomic acquire/release operations because Android's thermal callback can update it while the HLE GPU thread is active.
- The runtime uncapped override uses the same atomic pattern because the value is read from the vblank thread.
- The JNI functions are declared on `NativeCoreActivity` and call explicit native APIs declared in the native headers.

### 5. Diagnostics and UI

- The Settings screen exposes the adaptive manager toggle and reports when Android does not declare sustained-performance support.
- Device diagnostics report the current thermal status and support state.
- Thermal warnings avoid presenting Android's status value as a Celsius reading.

## Expected behavior on Mali / Helio G70-class phones

- Keep the system Vulkan driver unless a third-party driver is confirmed for the exact GPU and Android build.
- Start with 1x render scale, uncapped presentation off, FXAA off, and bilinear upscaling. Stage 2's Mali/low-load profile already offers these settings.
- Avoid 2x–4x render scale on a GPU that is already missing its frame-time budget. Higher render scale increases the number of pixels shaded and can raise GPU load substantially.
- Sustained-performance mode is vendor-dependent. Some devices may deliberately run at a lower, more sustainable CPU/GPU ceiling to prevent a large later throttle. It is not a promise of a locked 60 FPS.

## Validation performed

- Parsed all Android XML resource files successfully.
- Checked for duplicate Android string resource names.
- Checked that Kotlin JNI declarations match the exported JNI functions in `native/app/app_main.c`.
- Checked that native functions are declared through `native/hle/hle_native.h` and `native/dev/dev.h`.
- Checked that the atomic render-scale and uncapped override paths are present and connected to the Android activity.
- Verified the generated ZIP archive integrity.

## Not verified in this environment

- A complete APK build was not possible because the required Gradle 9.1.0 distribution was not cached and this build environment could not resolve `services.gradle.org`. The full Android SDK/NDK and native submodule dependencies were also not available here.
- No physical device or Mali Helio G70 benchmark was available. FPS, frame-time, power draw, and surface temperature have **not** been measured.
- Runtime GPU render-scale changes are applied at the next HLE GPU `DEVICE_CREATE` / `DEVICE_RESET`; they are not guaranteed to resize the current title immediately.

## Important limitations

Xbx16 is an ordinary Android application. It cannot safely or portably set CPU/GPU clocks, change thermal HAL limits, control the phone's cooling system, or prevent the operating system from throttling the device. Android's thermal APIs report status levels, not exact chip temperature. Actual results depend on the phone vendor's Power HAL, Vulkan driver, game workload, ambient temperature, cooling design, and display refresh rate.

A lower but stable frame rate can be preferable to a short burst at a high FPS followed by severe thermal throttling. This stage aims to reduce those large swings; it cannot guarantee that every Xbox game will maintain a fixed FPS or run without crashes.
