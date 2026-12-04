#!/usr/bin/env bash
# Reproducible ARM64 Android build: preflight -> HLE tests -> native core -> APK.
set -euo pipefail

here=$(cd "$(dirname "$0")/../.." && pwd)
mode=${1:-debug}
case "$mode" in
  debug|Debug|assembleDebug)
    gradle_tasks=(testDebugUnitTest assembleDebug)
    apk_variant=debug
    native_build_type=RelWithDebInfo
    native_lto=OFF
    keep_debug_symbols=1
    native_build_dir=core-debug
    ;;
  release|Release|assembleRelease)
    gradle_tasks=(testDebugUnitTest assembleRelease)
    apk_variant=release
    native_build_type=Release
    native_lto=ON
    keep_debug_symbols=0
    native_build_dir=core-release
    ;;
  *) echo "Usage: $0 [debug|release]" >&2; exit 2;;
esac

fail() { echo "build-android: $*" >&2; exit 1; }
need() { command -v "$1" >/dev/null 2>&1 || fail "missing command '$1'"; }

for cmd in java javac cmake ninja cc c++ python3; do need "$cmd"; done

java_version=$(java -version 2>&1 | sed -n '1s/.*version "\([0-9][0-9]*\).*/\1/p')
javac_version=$(javac -version 2>&1 | sed -n 's/^javac \([0-9][0-9]*\).*/\1/p')
[ -n "$java_version" ] || fail "could not determine Java runtime version"
[ -n "$javac_version" ] || fail "could not determine Java compiler version"
[ "$java_version" -ge 21 ] || fail "JDK 21 or newer is required (found Java runtime $java_version)"
[ "$javac_version" -ge 21 ] || fail "JDK 21 or newer is required (found javac $javac_version)"
[ "$java_version" = "$javac_version" ] || fail "java ($java_version) and javac ($javac_version) use different JDK versions"

cmake_version=$(cmake --version | sed -n '1s/.*version \([0-9][0-9]*\.[0-9][0-9]*\).*/\1/p')
[ -n "$cmake_version" ] || fail "could not determine CMake version"
python3 - "$cmake_version" <<'PY'
import sys
found = tuple(int(x) for x in sys.argv[1].split('.')[:2])
if found < (3, 20):
    raise SystemExit(f"CMake 3.20 or newer is required (found {sys.argv[1]})")
PY

sdk=${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}
[ -n "$sdk" ] || fail "set ANDROID_SDK_ROOT (or ANDROID_HOME) to the Android SDK directory"
[ -d "$sdk" ] || fail "Android SDK directory does not exist: '$sdk'"
sdk=$(cd "$sdk" && pwd)
ndk=${ANDROID_NDK:-${ANDROID_NDK_HOME:-$sdk/ndk/30.0.16248370}}
[ -d "$ndk" ] || fail "Android NDK 30.0.16248370 directory not found at '$ndk'"
ndk=$(cd "$ndk" && pwd)
[ -f "$ndk/build/cmake/android.toolchain.cmake" ] || fail "Android NDK 30.0.16248370 toolchain is missing at '$ndk'"
ndk_revision=$(sed -n 's/^Pkg.Revision[[:space:]]*=[[:space:]]*//p' "$ndk/source.properties" 2>/dev/null | head -n1)
[ "$ndk_revision" = "30.0.16248370" ] || fail "expected NDK 30.0.16248370, found '${ndk_revision:-unknown}' at '$ndk'"
[ -f "$sdk/platforms/android-36/android.jar" ] || fail "Android SDK platform 36 is missing under '$sdk'"
aapt2="$sdk/build-tools/36.1.0/aapt2"
[ -x "$aapt2" ] || [ -x "$aapt2.exe" ] || fail "Android Build Tools 36.1.0 (aapt2) are missing under '$sdk'"
[ -f "$here/android/gradlew" ] || fail "Gradle Wrapper script is missing"
[ -f "$here/android/gradle/wrapper/gradle-wrapper.jar" ] || fail "Gradle Wrapper JAR is missing"
[ -f "$here/android/gradle/wrapper/gradle-wrapper.properties" ] || fail "Gradle Wrapper properties are missing"

# Keep the Android build plugin tuple pinned as a tested unit. AGP 8.13.2
# bundles R8 8.13.19 (Kotlin 2.3 line); KGP 2.3.10 matches that R8 generation.
app_build="$here/android/build.gradle.kts"
grep -Fq 'id("com.android.application") version "8.13.2"' "$app_build" || fail "expected Android Gradle Plugin 8.13.2 in android/build.gradle.kts"
grep -Fq 'id("org.jetbrains.kotlin.android") version "2.3.10"' "$app_build" || fail "expected Kotlin Android plugin 2.3.10 in android/build.gradle.kts"
grep -Fq 'id("org.jetbrains.kotlin.plugin.compose") version "2.3.10"' "$app_build" || fail "expected Kotlin Compose plugin 2.3.10 in android/build.gradle.kts"

# Validate the exact wrapper and download/verify Gradle 8.13 before native
# dependency preparation or compilation. This makes network/bootstrap errors
# fail early instead of after a long C/C++ build.
bash "$here/tools/native/verify-gradle-wrapper.sh" --repair
chmod +x "$here/android/gradlew"
gradle_info=$(cd "$here/android" && ./gradlew --no-daemon --version 2>&1) || {
  printf '%s\n' "$gradle_info" >&2
  fail "Gradle Wrapper could not start; check network access and GRADLE_USER_HOME"
}
printf '%s\n' "$gradle_info"
printf '%s\n' "$gradle_info" | grep -Fq 'Gradle 8.13' || fail "Wrapper did not start Gradle 8.13"

NC_DEPS=${NC_DEPS:-$here/native-deps}
HAKUX_FEX_DIR=${HAKUX_FEX_DIR:-$here/external/fex}
case "$NC_DEPS" in /*) ;; *) NC_DEPS="$here/$NC_DEPS";; esac
case "$HAKUX_FEX_DIR" in /*) ;; *) HAKUX_FEX_DIR="$here/$HAKUX_FEX_DIR";; esac
export NC_DEPS ANDROID_NDK="$ndk" HAKUX_FEX_DIR

# Fresh source archives intentionally omit downloaded native dependencies.
# Fetch the pinned dependencies on the first build; existing partial folders
# are never deleted or silently overwritten.
if [ ! -e "$NC_DEPS/volk/volk.c" ]; then
  need git
  printf '\n==> Preparing pinned native dependencies\n'
  HAKUX_FEX_DIR="$HAKUX_FEX_DIR" bash "$here/tools/native/prepare-deps.sh" "$NC_DEPS"
fi

# Validate the exact headers/sources used by the CMake targets and HLE tests.
missing=()
for path in \
  "$NC_DEPS/volk/volk.c" \
  "$NC_DEPS/volk/volk.h" \
  "$NC_DEPS/glslang/CMakeLists.txt" \
  "$NC_DEPS/spirv_reflect/spirv_reflect.c" \
  "$NC_DEPS/spirv_reflect/spirv_reflect.h" \
  "$NC_DEPS/vma/include/vk_mem_alloc.h" \
  "$NC_DEPS/root/subprojects/nv2a_vsh_cpu/src/nv2a_vsh_disassembler.c" \
  "$NC_DEPS/root/subprojects/nv2a_vsh_cpu/src/nv2a_vsh_cpu.c" \
  "$NC_DEPS/root/subprojects/nv2a_vsh_cpu/src/nv2a_vsh_emulator.c" \
  "$NC_DEPS/root/subprojects/nv2a_vsh_cpu/src/nv2a_vsh_emulator_execution_state.c" \
  "$NC_DEPS/libslirp/src/libslirp.h" \
  "$NC_DEPS/libslirp/src/libslirp-version.h.in" \
  "$NC_DEPS/libslirp/src/arp_table.c" \
  "$NC_DEPS/libslirp/src/bootp.c" \
  "$NC_DEPS/libslirp/src/cksum.c" \
  "$NC_DEPS/libslirp/src/dhcpv6.c" \
  "$NC_DEPS/libslirp/src/dnssearch.c" \
  "$NC_DEPS/libslirp/src/if.c" \
  "$NC_DEPS/libslirp/src/ip6_icmp.c" \
  "$NC_DEPS/libslirp/src/ip6_input.c" \
  "$NC_DEPS/libslirp/src/ip6_output.c" \
  "$NC_DEPS/libslirp/src/ip_icmp.c" \
  "$NC_DEPS/libslirp/src/ip_input.c" \
  "$NC_DEPS/libslirp/src/ip_output.c" \
  "$NC_DEPS/libslirp/src/mbuf.c" \
  "$NC_DEPS/libslirp/src/misc.c" \
  "$NC_DEPS/libslirp/src/ncsi.c" \
  "$NC_DEPS/libslirp/src/ndp_table.c" \
  "$NC_DEPS/libslirp/src/sbuf.c" \
  "$NC_DEPS/libslirp/src/slirp.c" \
  "$NC_DEPS/libslirp/src/socket.c" \
  "$NC_DEPS/libslirp/src/state.c" \
  "$NC_DEPS/libslirp/src/stream.c" \
  "$NC_DEPS/libslirp/src/tcp_input.c" \
  "$NC_DEPS/libslirp/src/tcp_output.c" \
  "$NC_DEPS/libslirp/src/tcp_subr.c" \
  "$NC_DEPS/libslirp/src/tcp_timer.c" \
  "$NC_DEPS/libslirp/src/tftp.c" \
  "$NC_DEPS/libslirp/src/udp.c" \
  "$NC_DEPS/libslirp/src/udp6.c" \
  "$NC_DEPS/libslirp/src/util.c" \
  "$NC_DEPS/libslirp/src/version.c" \
  "$NC_DEPS/libslirp/src/vmstate.c" \
  "$NC_DEPS/SDL3/CMakeLists.txt" \
  "$NC_DEPS/SDL3/src/video/khronos/vulkan/vulkan.h" \
  "$HAKUX_FEX_DIR/CMakeLists.txt" \
  "$HAKUX_FEX_DIR/Source/Common/HostFeatures.cpp" \
  "$HAKUX_FEX_DIR/Source/Common/CPUInfo.cpp" \
  "$HAKUX_FEX_DIR/Source/Common/Linux/LinuxVersion.cpp" \
  "$HAKUX_FEX_DIR/External/fmt/include/fmt/format.h" \
  "$HAKUX_FEX_DIR/External/range-v3/include/range/v3/all.hpp" \
  "$HAKUX_FEX_DIR/External/rpmalloc/rpmalloc/rpmalloc.h" \
  "$HAKUX_FEX_DIR/External/unordered_dense/include/ankerl/unordered_dense.h" \
  "$HAKUX_FEX_DIR/External/xxhash/xxhash.h" \
  "$HAKUX_FEX_DIR/Source/Common/cpp-optparse/CMakeLists.txt"; do
  [ -e "$path" ] || missing+=("$path")
done
if [ "${#missing[@]}" -gt 0 ]; then
  printf 'build-android: missing build inputs:\n' >&2
  printf '  %s\n' "${missing[@]}" >&2
  echo "Run tools/native/prepare-deps.sh and check the vendored FEX source tree; see BUILDING_XBX16.md." >&2
  exit 1
fi

# The savestate schema must stay in sync with its generated lock.
python3 "$here/tools/native/statelock.py"

# The Wrapper and its checksum-pinned Gradle distribution were verified above,
# before dependency acquisition and compilation.
jobs=${BUILD_JOBS:-2}
case "$jobs" in *[!0-9]*|'') fail "BUILD_JOBS must be a positive integer";; esac
[ "$jobs" -ge 1 ] || fail "BUILD_JOBS must be at least 1"

build="$here/build/native/$native_build_dir"
hle_tests="$here/build/hle-tests"

printf '\n==> Building host HLE regression tests\n'
cmake -S "$here/tests/hle" -B "$hle_tests" -G Ninja -DNC_DEPS="$NC_DEPS"
cmake --build "$hle_tests" --parallel "$jobs"
ctest --test-dir "$hle_tests" --output-on-failure

printf '\n==> Configuring Android ARM64 native core (%s, LTO=%s)\n' "$native_build_type" "$native_lto"
cmake -S "$here/native" -B "$build" -G Ninja \
  -DCMAKE_TOOLCHAIN_FILE="$ndk/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a \
  -DANDROID_PLATFORM=android-28 \
  -DCMAKE_BUILD_TYPE="$native_build_type" \
  -DHAKUX_LTO="$native_lto" \
  -DNC_DEPS="$NC_DEPS" \
  -DHAKUX_FEX_DIR="$HAKUX_FEX_DIR"

printf '\n==> Building hakuxcore and SDL3\n'
cmake --build "$build" --target hakuxcore --parallel "$jobs"

printf '\n==> Staging freshly built ARM64 libraries\n'
KEEP_DEBUG_SYMBOLS="$keep_debug_symbols" ANDROID_NDK="$ndk" \
  bash "$here/tools/native/app-libs.sh" "$build"

printf '\n==> Building Android APK (%s)\n' "$apk_variant"
apk_dir="$here/android/app/build/outputs/apk/$apk_variant"
mkdir -p "$apk_dir"
# Do not let an old APK make a failed/incomplete package step look successful.
find "$apk_dir" -maxdepth 1 -type f -name '*.apk' -delete
chmod +x "$here/android/gradlew"
if [ -n "${GRADLE_INIT_SCRIPT:-}" ]; then
  (cd "$here/android" && ./gradlew --no-daemon --stacktrace --warning-mode all \
    --init-script "$GRADLE_INIT_SCRIPT" "${gradle_tasks[@]}")
else
  (cd "$here/android" && ./gradlew --no-daemon --stacktrace --warning-mode all "${gradle_tasks[@]}")
fi

found_apk=$(find "$apk_dir" -maxdepth 1 -type f -name '*.apk' -print -quit 2>/dev/null || true)
[ -n "$found_apk" ] || fail "Gradle completed but no APK was found under $apk_dir"

printf '\n==> Verifying APK contents and ARM64 libraries\n'
python3 "$here/tools/native/verify-apk.py" "$found_apk"

if [ "$apk_variant" = release ] && [ ! -f "$here/android/key.properties" ]; then
  echo "BUILD SUCCESS (UNSIGNED RELEASE APK): $found_apk" >&2
  echo "Configure android/key.properties before distributing or normally installing this release." >&2
else
  printf '\nBUILD SUCCESS: %s\n' "$found_apk"
fi
