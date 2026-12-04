# XBx16 — Full Source Audit & Build Stability Report

Audit baseline: `XBx16-Stage7-2-Software-Skinning.zip` (Stage 7.2 source)

## Executive result

The source tree has been audited and its build path has been made more reproducible. The project now has one documented preparation/build pipeline, early checks for missing native sources, aligned Kotlin/Gradle plugin versions, and a CI workflow that invokes the same scripts as a local build.

**A complete APK build was not achieved in this execution environment.** The Android SDK/NDK and pinned native dependency checkouts are absent, and the Gradle Wrapper cannot download Gradle because `services.gradle.org` does not resolve here. Therefore this report does not claim a successful APK build or device-level stability verification.

## Findings and changes

### 1. Android Gradle plugin compatibility

The baseline used Kotlin Gradle Plugin `2.2.21` with Android Gradle Plugin `8.13.2` and Gradle Wrapper `9.1.0`. Kotlin's compatibility table lists KGP `2.2.20–2.2.21` as fully supported only through AGP `8.11.1` and Gradle `8.14`; that pairing was outside the documented full-support range.

Stage 7.3 initially aligned both Kotlin plugins at `2.4.21`:

- `org.jetbrains.kotlin.android`: `2.4.21`
- `org.jetbrains.kotlin.plugin.compose`: `2.4.21`
- Android Gradle Plugin remains `8.13.2`
- Gradle Wrapper is aligned to `8.13` in Stage 7.4

A second check found AGP `8.13.2` bundles R8 `8.13.19`. Android documents that R8 line as supporting Kotlin `2.3`, while Kotlin `2.4` requires R8 `9.1.29`. Stage 7.4 therefore aligns the Android and Compose KGP plugins at `2.3.10`, keeps AGP `8.13.2`, and pins Gradle `8.13` (the documented AGP 8.13 default/minimum). KGP `2.3.10` supports this combination.

### 2. Native dependency discovery and preflight

The source ZIP does not contain the separately fetched `native-deps` inputs. The core build needs pinned copies of volk, glslang, SPIRV-Reflect, Vulkan Memory Allocator, SDL3, libslirp and `nv2a_vsh_cpu`. The current source archive does include the FEX nested-submodule files required by the configured CMake targets (fmt, range-v3, rpmalloc, unordered_dense, xxhash and cpp-optparse), but ZIP archives do not preserve the Gitlink metadata needed to verify their exact upstream commit revisions.

Changes:

- Replaced the Windows-only `D:/tools/native-deps` default with a portable `NC_DEPS` resolution order: CMake argument/environment, then `<repo>/native-deps`.
- Added early CMake checks for required native dependency files and FEX nested-submodule files. The current archive passes the FEX path checks; exact gitlink revisions remain unverifiable without a Git checkout.
- Missing SDL3 now causes a clear CMake fatal error. The previous behavior could return early and silently omit the `hakuxcore` target.
- Added `tools/native/prepare-deps.sh` to fetch the pinned third-party revisions used by the CI workflow. It initializes FEX nested submodules only when `external/fex` is a real Gitlink; the Stage 7.4 publish package instead tracks the source snapshot as ordinary files.
- The imported FEX file contents are pinned by the repository commit. The original upstream FEX gitlink commit IDs cannot be reconstructed from the supplied ZIP.

### 3. Native library staging

The baseline source ZIP had no main ARM64 core libraries staged in `android/app/src/main/jniLibs/arm64-v8a`. The Gradle app packages prebuilt native libraries; it does not build the emulator's C/C++ core itself.

Changes:

- `tools/native/app-libs.sh` now detects the configured NDK from `ANDROID_NDK`, `ANDROID_NDK_HOME`, or the Android SDK directory.
- It verifies that `libhakuxcore.so` and `libSDL3.so` exist before staging; it cannot silently package missing/stale native outputs.
- It removes optional hook libraries from previous staging runs before copying the currently built set.
- It supports NDK strip/readelf toolchains for Linux, macOS and Windows host tags.
- It validates ELF64/AArch64 shared-object type, 16 KiB PT_LOAD alignment and offset/address congruence, W^X, and GNU_RELRO layout before staging.

### 4. Unified build and CI path

Added `tools/native/build-android.sh` to run the build in a fixed order:

1. Validate JDK 21+, CMake, Android SDK Platform 36, Build Tools 36.1.0 and NDK 30.0.16248370.
2. Verify/repair the pinned Gradle 8.13 Wrapper JAR, then bootstrap Gradle 8.13 and verify its distribution checksum before native work.
3. Check the pinned AGP/Kotlin/Compose plugin tuple, then check required pinned native dependencies and FEX nested sources.
4. Validate the savestate schema lock.
5. Configure, build and run host HLE regression tests.
6. Configure and build `hakuxcore` for `arm64-v8a` in a Debug- or Release-specific CMake directory.
7. Validate and stage fresh ARM64 native libraries into the Android app.
8. Build the selected APK variant and verify the packaged manifest, DEX, ARM64 libraries, non-empty required entries, duplicate paths and ZIP CRC.

Before Gradle packaging, the script removes an old APK from that variant's output folder so a previous build cannot be mistaken for a newly generated artifact.

The GitHub Actions workflow now uses the same prepare/build scripts and uploads the debug APK. This reduces divergence between local and CI instructions.

## Verification performed

| Check | Result |
|---|---|
| Bash syntax for native helper/build scripts | PASS |
| Python syntax for native verification and savestate tools | PASS |
| Savestate schema lock | PASS — 17 sections match |
| Android XML parsing | PASS — 12 resource XML files |
| ELF layout validation | PASS — bundled Vulkan validation layer is ELF64/AArch64, 16 KiB aligned, W^X clean, GNU_RELRO valid |
| GitHub Actions workflow YAML parse | PASS |
| NV2A CPU skinning helper under AddressSanitizer + UndefinedBehaviorSanitizer | PASS — 5 tests |
| CMake missing-dependency preflight | PASS — exits early and lists missing required source paths |
| Full HLE CTest suite | NOT RUN — required external dependency sources unavailable |
| Android ARM64 native build | NOT RUN — Android SDK/NDK and external sources unavailable |
| Gradle APK build | NOT RUN — Android SDK/NDK are absent; this environment also cannot resolve `services.gradle.org` / `raw.githubusercontent.com` for Wrapper bootstrap |
| Real-device gameplay/thermal/battery testing | NOT RUN |

The skinning helper tests passed:

- `test_two_bone_mix`
- `test_explicit_weights`
- `test_four_bone_mix`
- `test_all_skin_modes`
- `test_invalid_input`

The CMake preflight was also intentionally run without `NC_DEPS`; it stopped at configuration and listed the absent dependency paths instead of continuing into unrelated compiler errors. The direct `build-android.sh` preflight also stopped clearly because this execution environment has no configured Android SDK/NDK. The Gradle Wrapper JAR checksum was confirmed to match the official Gradle 8.6 Wrapper; Stage 7.4 adds a verified HTTPS replacement to the official Gradle 8.13 Wrapper before starting the build.

## Source preservation

Compared against the Stage 7.2 source archive:

- No original files were deleted.
- Existing renderer, Vulkan backend, dashboard, FEX CPU/JIT integration, audio, input, save-state code and Stage 6/7 runtime features were not replaced by this build-system work.
- Runtime emulator timing and frame pacing code were not modified as part of this audit stage.
- New additions: this report, `BUILDING_XBX16.md`, `tools/native/prepare-deps.sh`, and `tools/native/build-android.sh`.

## Build instructions

Clone the Stage 7.4 repository normally. Its `external/fex` directory is
tracked as a vendored source snapshot, so a recursive submodule checkout is
not required:

```bash
git clone https://github.com/dzullzulianty-eng/XBx16-Stage5. XBx16
cd XBx16
```

Install JDK 21+, Android SDK Platform 36, Build Tools 36.1.0, NDK 30.0.16248370, CMake and Ninja. Then run:

```bash
bash tools/native/prepare-deps.sh "$PWD/native-deps"
export ANDROID_SDK_ROOT="$HOME/Android/Sdk"
export ANDROID_NDK="$ANDROID_SDK_ROOT/ndk/30.0.16248370"
export NC_DEPS="$PWD/native-deps"
export BUILD_JOBS=2
bash tools/native/build-android.sh debug
```

The expected debug APK path is under `android/app/build/outputs/apk/debug/`. For a release build, use `bash tools/native/build-android.sh release` and configure signing credentials if an installable signed release APK is required.

## Remaining work before calling the project build-verified

1. Run the preparation script from the repository checkout with working network access.
2. Complete the HLE host test suite and Android ARM64 native build.
3. Complete `assembleDebug` and inspect the APK contents for the expected ARM64 `.so` files.
4. Install on a physical Android device and test cold boot, game loading, Vulkan device reset/loss, save/load state, audio, controller, foreground/background transitions, and long sessions.
5. Measure FPS/frame-time, CPU/GPU load, RAM, battery and temperature on the Helio G70; do not infer device stability from source-only tests.

## Stage 7.4 — Pre-build hardening

Stage 7.4 tightens the final build boundary without changing runtime emulation
code. It aligns AGP 8.13.2 with the documented Gradle 8.13 baseline, verifies
and repairs the Gradle 8.13 Wrapper JAR, and bootstraps the checksum-pinned
Gradle 8.13 distribution before native work, keeps debug and release
CMake outputs isolated, validates ARM64 16 KiB ELF/RELRO layout before JNI
staging, and checks APK entries/CRC after packaging. The dependency preflight
now covers all 31 libslirp C files used by native CMake, all six required FEX
nested-source paths, and the three FEX `.cpp` files compiled into `nc_fex`.

Compared with the Stage 7.3 archive, Stage 7.4 retains every original file:
zero deleted, four added and ten updated. See
`XBX16_STAGE7_4_PREBUILD_HARDENING.md` for the complete verification record.

