# Building hakuX / XBx16

The Android application does not compile the native core itself. The native
ARM64 core and SDL3 must be built first and staged into
`app/src/main/jniLibs/arm64-v8a`; the build script below performs this in order.

## Recommended build path

Clone the repository normally. The Stage 7.4 package tracks `external/fex`
as a vendored source tree because the supplied source ZIP does not contain the
upstream Gitlink metadata. `tools/native/prepare-deps.sh` detects a real FEX
Git submodule if one is used; otherwise it validates and uses the vendored
source files already tracked by this repository.

```bash
git clone https://github.com/dzullzulianty-eng/XBx16-Stage5. XBx16
cd XBx16
```

Install the toolchain below, then prepare pinned third-party sources and build:

```bash
bash tools/native/prepare-deps.sh "$PWD/native-deps"
export ANDROID_SDK_ROOT="$HOME/Android/Sdk"
export ANDROID_NDK="$ANDROID_SDK_ROOT/ndk/30.0.16248370"
export NC_DEPS="$PWD/native-deps"
export BUILD_JOBS=2
bash tools/native/build-android.sh debug
```

The script checks the JDK/SDK/NDK versions, verifies and bootstraps the pinned
Gradle 8.13 Wrapper before native compilation, checks source/dependency
completeness and savestate schema locks, builds and runs the HLE host tests,
configures and builds `hakuxcore`, validates ARM64/16 KiB ELF layout, stages
fresh native libraries, then assembles and inspects the APK. Debug native
outputs use a separate `RelWithDebInfo` build with LTO disabled and symbols
preserved; release outputs use a separate optimized build directory. The
script fails early with missing paths instead of silently packaging old or
absent `.so` files.

For a release APK, use `bash tools/native/build-android.sh release`. Configure
`android/key.properties` and a release keystore to obtain an installable signed
release APK. The debug variant is the one used for regular testing and CI.

## Toolchain versions

- Android SDK Platform 36
- Android Build Tools 36.1.0
- NDK 30.0.16248370
- CMake 3.20 or later, Ninja
- JDK 21 or later
- Gradle Wrapper 8.13
- Android Gradle Plugin 8.13.2
- Kotlin Gradle Plugin + Compose compiler plugin 2.3.10
- ABI: `arm64-v8a`

The Kotlin plugin version is intentionally aligned with the configured AGP and
Gradle versions; do not update only one of these build plugins independently.

## Pinned native dependencies

`tools/native/prepare-deps.sh` retrieves the same revisions as the CI workflow:

| Dependency | Revision |
|---|---|
| volk | 1.4.304 |
| glslang | 16.1.0 |
| SPIRV-Reflect | vulkan-sdk-1.4.328.0 |
| Vulkan Memory Allocator | v3.3.0 |
| SDL3 | release-3.4.18 |
| adrenotools | 8fae8ce254dfc1344527e05301e43f37dea2df80 + project patch |
| nv2a_vsh_cpu | 561fe80da57a881f89000256b459440c0178a7ce |
| libslirp | 26be815b |

adrenotools is optional at CMake level; without it, the core can still be
built against the system Vulkan driver, but custom-driver hook features are
not included. SDL3 and the other dependencies above are required.

## Manual native build (advanced)

From the repository root, with the native deps at `NC_DEPS`:

```bash
cmake -S native -B build/native/core-release -G Ninja \
  -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-28 \
  -DCMAKE_BUILD_TYPE=Release -DHAKUX_LTO=ON \
  -DNC_DEPS="$NC_DEPS" -DHAKUX_FEX_DIR="$PWD/external/fex"
cmake --build build/native/core-release --target hakuxcore --parallel 2
ANDROID_NDK="$ANDROID_NDK" bash tools/native/app-libs.sh "$PWD/build/native/core-release"
cd android
./gradlew --no-daemon testDebugUnitTest assembleDebug
python3 ../tools/native/verify-apk.py app/build/outputs/apk/debug/app-debug.apk
```

## Host tests

The build script runs the full pure HLE test suite before compiling the Android
core. To run it by hand:

```bash
cmake -S tests/hle -B build/hle-tests -G Ninja -DNC_DEPS="$NC_DEPS"
cmake --build build/hle-tests --parallel 2
ctest --test-dir build/hle-tests --output-on-failure
```

## Debug builds

`tools/native/build-android.sh debug` builds the native core as `RelWithDebInfo`
without LTO and keeps native symbols in the APK for crash diagnostics. Gradle's
Android `debug` variant still uses the app's configured R8 rules and bundled
Khronos validation layer; see
`app/src/debug/jniLibs/arm64-v8a/README.md` for enabling it on a device.
