# XBx16 Stage 7.2 — Optional NV2A CPU Software Skinning

## Goal

Provide a real, opt-in CPU skinning path for the NV2A push-buffer fixed-function vertex stage. This does not replace Vulkan rendering: Vulkan still rasterizes the draw and remains the fallback for unsupported input layouts.

## What is implemented

- `hw/xbox/hle/shader/skin_cpu.c/.h` implements the weighted model-view position blend and inverse-model-view normal blend used by NV2A skin modes 1–6.
- Modes 1/3/5 generate the final weight as `1 - sum(previous weights)`; modes 2/4/6 consume all 2/3/4 explicit weights.
- The push-buffer decoder can use this helper for immediate, inline, and copied vertex-array draws when they are fixed-function, within the mobile work budget, and use supported float attributes.
- CPU-pre-skinned draws use the private FF shader key value `0xFF` (not 7, which remains a possible raw register value). It skips a second bone transform but keeps the regular composite transform, lighting, fog, and Vulkan rasterization path.
- When object-coordinate texgen is active, original object-space positions are copied into the private vertex input `v13`; the visible position stream can then contain eye-space skinned positions without changing object texgen.
- Global setting and per-game override are available at Settings → Graphics → Software skinning (CPU). The default is OFF. The app passes `softskin=0|1`; the native option sets `HAKUX_HLE_SOFTWARE_SKINNING` before the game starts.

## Safety / fallback rules

CPU skinning is attempted only for NV2A fixed-function draws with skin mode 1–6. It falls back to Vulkan GPU skinning for:

- Programmable vertex shaders.
- Packed, integer, compressed, or otherwise unsupported vertex formats.
- Missing required position/weight attributes, or normals needed by lighting/normal-dependent texgen but not supplied in a supported float array.
- Guest zero-copy bindings, invalid/out-of-range buffer spans, non-finite vertex data or transform results.
- More than 4096 vertices in one draw, more than 16384 CPU-skinned vertices in one frame, or arena exhaustion for the original-position texgen stream.

All candidate streams are copied before CPU writes. The full draw is validated before any vertex stream is mutated. Arena exhaustion and unsupported layouts therefore return to the original GPU path without modifying the source vertices.

The CPU path does not modify Xbox CPU/JIT timing, vblank, audio timing, FPS policy, render scale, or Vulkan device state.

## Performance caveat

Software skinning moves vertex-transform work from the GPU to the Android CPU. It can help only if a title is limited by the GPU's vertex stage and the CPU has headroom. On CPU-bound devices such as entry-level Helio models it can reduce performance or increase heat. Keep it OFF by default and compare the same scene with the option OFF/ON, using frame-time and thermal measurements rather than assuming it is faster.

## Verification performed

- Built and ran `test_skin_cpu` with GCC `-Wall -Wextra -Werror` and AddressSanitizer/UndefinedBehaviorSanitizer. Tests cover the six skin modes, generated and explicit weights, and invalid input rejection.
- Built and ran a focused FF shader-generator check for the `0xFF` CPU-pre-skinned key, the no-double-skin branch, object-coordinate texgen through `v13`, and the raw mode-7 fallback remaining distinct from the CPU sentinel.
- Checked Android string XML parsing, settings/launch/native option references, archive integrity, and source-file preservation against Stage 7.1.

## Not verified in this environment

- The complete HLE test suite / full native build: the archive does not contain the `subprojects/nv2a_vsh_cpu` dependency source needed by the normal build/test configuration.
- Full Android APK build: Android SDK/NDK and a working Gradle distribution are not available in this build environment.
- Runtime correctness, game compatibility, FPS, battery use, and thermal behavior on physical Helio G70 hardware.

A successful helper/shader-focused test is not a substitute for the full emulator build or real-game testing.
