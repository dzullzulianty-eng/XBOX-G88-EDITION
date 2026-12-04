# Stage 7.1 — Graphics Compatibility & Texture Upload Options

This stage adds user-selectable launch-time graphics options on top of Stage 6.2. It does not replace the Vulkan renderer, HLE GPU, CPU interpreter/JIT, dashboard, audio, controller, or the session-locked 0.5x scaling policy.

## User-facing settings

Available in **Settings → Graphics**, with per-game overrides where noted:

1. **Skip buffer effects** (`skip_buffer_effects`, per-game supported): skips only the HLE NV2A depth-to-colour (`ZREAD`) and colour-to-depth (`ZWRITE`) conversion passes. It does not disable normal render targets, clears, ordinary texture uploads, or all post-processing. Some games may lose effects that depend on reading/writing those buffers (for example reflections, shadows, masks, or screen-space effects). Default: off.
2. **Disable culling** (`disable_culling`, per-game supported): uses the existing `HAKUX_HLE_DBGFLAGS` bit 32 to disable triangle face culling. This is a compatibility/debug workaround, not a general speed optimization. More faces may reach rasterization and increase overdraw, so it can reduce performance on low-end GPUs. Default: off.
3. **Lazy texture caching** (`lazy_texture_cache`, per-game supported): hashes the current texture payload with 64-bit FNV-1a and skips a repeated Vulkan upload only when the same texture object ID, metadata and payload length/hash are still associated with the existing Vulkan image. Changed payloads still follow the normal upload path. Hashing adds CPU work, so the option is opt-in and should be compared per title. Default: off.
4. **Software skinning**: shown disabled with an explanatory message. The current backend implements fixed-function skinning in the Vulkan vertex shader (`hw/xbox/hle/shader/ffhw.c::skinning()`); there is no CPU vertex-transform implementation to connect to a real switch. No fake toggle or misleading runtime argument is added.

## Implementation path

- `AppPrefs.kt`: persistent global defaults, all three false.
- `GameSettings.kt`: per-game overrides and effective run settings.
- `NativeCoreActivity.kt`: forwards `skipbuffereffects=`, `nocull=`, and `lazytex=` at launch.
- `native/core/options.[ch]`: parses the arguments and configures launch-time environment flags.
- `hw/xbox/hle/vk/back.c`: gates only `cmd_zread()` and `cmd_zwrite()` conversion paths.
- `hw/xbox/hle/vk/draw.c`: disables face culling through the pre-existing debug bit and performs duplicate texture payload checks before recording upload commands.
- `native/hle/texture_cache.h` and `tests/hle/test_texture_cache.c`: deterministic hash/cache predicate helpers and unit coverage.
- Indonesian and default Android string resources include descriptions and warnings.

## Validation performed

- Native texture-cache helper test compiled with Clang using `-std=c11 -Wall -Wextra -Werror`: **3 tests passed**.
- All Android resource XML files parsed successfully; both `values/strings.xml` and `values-b+id/strings.xml` have 523 unique string names.
- Source wiring checks confirmed the UI → preferences/per-game settings → launch arguments → native option/backend path.
- Re-extraction comparison against the Stage 6.2 archive: 7,448 original files, 13 modified, 2 added, **0 deleted**.
- ZIP archive validation is performed when packaging this stage.

## Build and device-test limitations

The Android Kotlin/Gradle build could not run in this environment: Gradle 9.1.0 wrapper attempted to reach `services.gradle.org` and DNS access failed (`UnknownHostException`). The native app/backend was therefore not fully compiled or linked here. No APK build, physical-device Vulkan test, FPS benchmark, battery test, or Helio G70 thermal test is claimed.

## Suggested per-device rollout

- Start with all three options off.
- Test **Skip buffer effects** per game only when visual output remains acceptable.
- Keep **Disable culling** off unless a title has missing/inverted geometry; it is not the default performance recommendation.
- Test **Lazy texture caching** with identical scenes and compare frame-time/CPU load before keeping it enabled for that title.
- Leave **Software skinning** unavailable until a correct CPU skinning implementation and conformance tests exist.

Xbox CPU/JIT timing, guest vblank, audio timing, and game timing are not modified by these settings.
