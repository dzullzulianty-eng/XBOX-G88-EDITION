# Xbx16 Stage 6.2 — Stable Vulkan 0.5× Upscaling

## Goal

Keep 0.5× render targets and their Vulkan presentation path stable for a complete game session. A title must not trigger an unexpected resolution/filter switch when it sends `DEVICE_RESET`, and thermal callbacks must not change the image dimensions under a running game.

## Implemented

### 1. Session-locked HLE render scale

- Added `native/hle/render_scale_session.h` with a side-effect-free candidate step and a commit step.
- `hw/xbox/hle/vk/back.c::cmd_device` selects the candidate and validates display plus all incoming surface extents before committing it.
- The first valid `DEVICE_CREATE` (or first valid device setup if a title begins with reset) locks the scale. Later `DEVICE_RESET` requests reuse the same half-unit scale.
- The lock resets only when `hle_back_start` starts a new backend lifetime.
- Invalid display/surface dimensions do not commit the scale. Existing Vulkan max-dimension checks remain in place.
- When a later request differs, a log reports the ignored request and the active session scale.

### 2. Stable Vulkan upscale path

- `RunSettings.stablePresenterProfile` is true for Force Low Load, Eco 0.5×, launch-time thermal-constrained profiles, and any game whose effective render scale is 0.5× (including a per-game override).
- Android passes `presentlock=1` to the native app for those profiles.
- The active profile forces FXAA off, bilinear upscaling, and a consistent averaging setting for the full session. The stored user preferences are not overwritten; a later normal-profile game in the same Android process can still restore its selected filter.
- `debug_poll` no longer applies `debug.hakux.present` overrides while the profile lock is active, preventing an unexpected switch to SGSR / FXAA / no-average during play. Cached debug overrides are cleared when the profile changes between game sessions.
- Presenter filter setters retain the requested base preference, while the effective frame path applies the lock. This avoids order-dependent behavior when the app launches another game without restarting its process.
- The existing Vulkan sampler remains linear with `CLAMP_TO_EDGE`; the bilinear shader and pipeline are reused. No per-frame pipeline rebuild or render-target resize is introduced.

### 3. Thermal behavior

- Android thermal monitoring and overlay status remain enabled.
- Thermal callbacks no longer call the native runtime render-scale setter, and the old 45-second scale-restore timer is removed.
- The launch profile chooses the scale: moderate status caps the new session at 1×; severe status caps it at 0.5× (subject to a lower saved/Eco scale).
- Once a session starts, its scale remains unchanged until the next backend session. On a severe warning, the UI advises pausing and cooling the device instead of forcing a GPU reset.
- Android's OEM thermal governor remains responsible for hardware throttling. The emulator does not claim to actively cool the phone.

## Preserved invariants

- No changes to Xbox CPU/JIT timing, NV2A vblank timing, audio clock, input timing, save-state format, dashboard, FEX interpreter/JIT, or Vulkan render algorithms.
- No `sleep`, artificial frame drop, new FPS cap, or forced `DEVICE_RESET`.
- Existing small render-target compatibility exceptions and Vulkan dimension validation remain intact.
- Existing global and per-game scale preferences are not rewritten.

## Tests and validation

- Added `tests/hle/test_render_scale_session.c` for first validated scale locking, reset stability, and invalid request fallback.
- Added the test to `tests/hle/CMakeLists.txt`.
- Executed native unit test with Clang `-Wall -Wextra -Werror`: all three render-scale session tests passed.
- Added JVM regression cases ensuring any effective 0.5× scale locks the presenter, including per-game scale selection; low-load and thermal profiles are also covered.
- Compiled the pure Kotlin `AdaptivePerformancePolicy.kt` helper with `kotlinc` successfully.
- Parsed both English and Indonesian `strings.xml` files and checked duplicate resource names: passed.
- Verified source wiring: the Android `presentlock` argument is present, no runtime thermal render-scale JNI setter remains in `NativeCoreActivity`, and Vulkan scale candidate/commit helpers are used by `cmd_device`.
- Full Android APK build, Vulkan validation on Mali-G52 MC2 / Helio G70, and physical 0.5× FPS / temperature / battery measurements remain required. No device-level performance claim is made here.
- The Android Gradle wrapper could not download Gradle 9.1.0 in this environment (`services.gradle.org` DNS unavailable), so the full Android build remains unverified.

## Recommended Helio G70 configuration

- System Vulkan driver (Mali-G52 MC2); do not use Adreno Turnip builds on Mali.
- Enable Eco 0.5× and adaptive thermal monitoring.
- Keep FXAA off and bilinear upscale selected (the low-load profile enforces both for the session).
- Start at the same Xbox video mode for comparisons. Test one game/scene for 20–30 minutes and record FPS, average/last frame time, thermal status, battery temperature, and battery percentage change.
