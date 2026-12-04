# Xbx16 Stage 6.1 — 0.5× Eco Render Profile

> **Stage 6.2 supersedes the runtime-scale behavior described in this note.**
> The first valid Vulkan `DEVICE_CREATE` now locks render scale for the full
> backend session. Thermal changes are applied to the next game launch, not
> during `DEVICE_RESET`, so render targets and the bilinear presentation path
> do not visibly switch resolution mid-game.


## Objective

Extend the existing Stage 6 half-scale support into an explicit, battery-first
launch profile for Mali-class Android devices. All Stage 1–6 systems remain in
place; this change adds a saved option and policy coverage.

## Changes

- Added `half_scale_eco_for_all_games` in `AppPrefs`, disabled by default.
- Added a Graphics settings switch for the global 0.5× Eco profile.
- When enabled, the effective HLE render scale is capped at 0.5× for every
  newly launched game, including games with a higher saved per-game scale.
  Per-game settings are not deleted or rewritten.
- FXAA is forced off and the final upscale path is forced to bilinear while
  the profile is active. The user's saved FXAA/upscale choices are preserved.
- The profile does not alter the Xbox uncapped preference, guest vblank, CPU/JIT
  clocks, audio clock, input timing, or game logic timing.
- In explicit Eco mode, Android sustained-performance mode is not requested;
  normal OEM dynamic voltage/frequency management is left in control. Android
  thermal monitoring remains available when Stage 6 adaptive thermal policy is on.
- The existing HLE surface compatibility rule remains untouched: small
  colour surfaces up to 128 pixels on the largest side that match the existing
  rule stay at 1× because some games depend on exact low-resolution texel
  positions. The change does not force those surfaces to half scale.

## What 0.5× means

For eligible render targets, width and height are each approximately halved,
so the target contains approximately one quarter as many pixels as 1×. This
can reduce GPU fill work and render-target memory traffic. It is not a promise
of 75% lower total GPU power or 75% longer battery life: CPU emulation,
composition at the phone's panel resolution, unscaled compatibility targets,
video decoding, audio, radios, driver behavior, and the title's workload still
consume power.

## Apply timing and safety

- This is a launch-time profile. Fully restart the game after changing it.
- Stage 6.2 supersedes the earlier runtime request behavior: thermal changes
  during gameplay do not publish a new native scale. The first valid Vulkan
  `DEVICE_CREATE` locks the scale, and later `DEVICE_RESET` commands retain it.
  A different thermal scale is selected on the next game launch.
- The Vulkan backend's existing rounding, minimum extent, dimension-limit
  checks, and small-surface compatibility rule are unchanged.
- The native backend already logs `scale_half_units=1` when the 0.5× scale is
  used at device creation/reset. This can be used to confirm the effective
  native scale in logs.

## Validation

- Stage 6.1 added policy tests for Eco mode while cool, with thermal monitoring
  disabled, and with the older force-low-load option. Stage 6.2 adds a native
  regression test for render-scale stability across device resets.
- Source-level checks should confirm all Android resource files parse, no
  duplicate resource names exist, the new preference is wired into the settings
  switch and `RunSettings`, and no existing files are removed.
- A full APK build and physical Helio G70 battery/temperature/FPS benchmark are
  still required. No battery-life or thermal result is claimed without those
  device measurements.

## Recommended Helio G70 starting point

Enable **Profil render Eco 0,5× untuk semua permainan**, keep the system Vulkan
driver, leave adaptive thermal monitoring enabled, keep adaptive frame pacing
enabled, and do not install Adreno/Turnip drivers on the Mali GPU. Compare the
same title and scene against 1× over equal 20–30 minute sessions. Record FPS,
frame-time, thermal status, battery temperature, battery percentage change,
GPU/device reset logs, and visible rendering defects.
