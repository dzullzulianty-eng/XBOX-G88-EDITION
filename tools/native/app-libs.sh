#!/usr/bin/env bash
# Stage the freshly built ARM64 core, SDL3 and optional driver hooks into JNI.
# KEEP_DEBUG_SYMBOLS=1 preserves unstripped symbols for debug APKs.
set -euo pipefail

here=$(cd "$(dirname "$0")/../.." && pwd)
build=${1:-$here/build/native/core-release}
ndk=${ANDROID_NDK:-${ANDROID_NDK_HOME:-}}
if [ -z "$ndk" ]; then
  sdk=${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}
  [ -n "$sdk" ] && ndk="$sdk/ndk/30.0.16248370"
fi
[ -n "$ndk" ] || {
  echo "app-libs.sh: set ANDROID_NDK (or ANDROID_NDK_HOME / ANDROID_SDK_ROOT) to NDK 30.0.16248370" >&2
  exit 1
}

for lib in "$build/libhakuxcore.so" "$build/sdl3/libSDL3.so"; do
  [ -s "$lib" ] || {
    echo "app-libs.sh: required build output is missing or empty: $lib" >&2
    echo "Build target 'hakuxcore' first; do not package older JNI libraries." >&2
    exit 1
  }
done

host_tags=()
case "$(uname -s)-$(uname -m)" in
  Linux-x86_64) host_tags+=(linux-x86_64);;
  Darwin-arm64) host_tags+=(darwin-arm64 darwin-x86_64);;
  Darwin-x86_64) host_tags+=(darwin-x86_64);;
  MINGW*-x86_64|MSYS*-x86_64|CYGWIN*-x86_64) host_tags+=(windows-x86_64);;
esac
host_tags+=(linux-x86_64 darwin-arm64 darwin-x86_64 windows-x86_64)

llvm_bin=
for host in "${host_tags[@]}"; do
  candidate="$ndk/toolchains/llvm/prebuilt/$host/bin"
  if [ -x "$candidate/llvm-readelf" ] || [ -x "$candidate/llvm-readelf.exe" ]; then
    llvm_bin=$candidate
    break
  fi
done
[ -n "$llvm_bin" ] || {
  echo "app-libs.sh: could not locate NDK llvm-readelf under $ndk" >&2
  exit 1
}
if [ -x "$llvm_bin/llvm-readelf" ]; then
  readelf="$llvm_bin/llvm-readelf"
else
  readelf="$llvm_bin/llvm-readelf.exe"
fi
if [ -x "$llvm_bin/llvm-strip" ]; then
  strip="$llvm_bin/llvm-strip"
else
  strip="$llvm_bin/llvm-strip.exe"
fi
keep_symbols=${KEEP_DEBUG_SYMBOLS:-0}

stage_one() {
  local source=$1
  local target=$2
  if [ "$keep_symbols" = 1 ]; then
    cp -f "$source" "$target"
  else
    [ -x "$strip" ] || {
      echo "app-libs.sh: NDK llvm-strip is missing: $strip" >&2
      exit 1
    }
    "$strip" -o "$target" "$source"
  fi

  python3 "$here/tools/native/verify-android-elf.py" "$readelf" "$target"
}

out="$here/android/app/src/main/jniLibs/arm64-v8a"
mkdir -p "$out"
# Remove optional hooks from a previous build before staging this build's set.
for hook in main_hook file_redirect_hook gsl_alloc_hook kgsl_context_hook hook_impl; do
  rm -f "$out/lib$hook.so"
done

stage_one "$build/libhakuxcore.so" "$out/libhakuxcore.so"
stage_one "$build/sdl3/libSDL3.so" "$out/libSDL3.so"

# The debug-only Khronos validation layer is a prebuilt dependency and must
# meet the same ABI/page-alignment requirements as the libraries we compile.
debug_lib_dir="$here/android/app/src/debug/jniLibs/arm64-v8a"
if [ -d "$debug_lib_dir" ]; then
  for debug_lib in "$debug_lib_dir"/*.so; do
    [ -s "$debug_lib" ] || continue
    python3 "$here/tools/native/verify-android-elf.py" "$readelf" "$debug_lib"
  done
fi

# adrenotools hook libraries are optional when custom-driver support is absent.
for hook in main_hook file_redirect_hook gsl_alloc_hook kgsl_context_hook hook_impl; do
  source="$build/adrenotools/src/hook/lib$hook.so"
  [ -s "$source" ] || continue
  stage_one "$source" "$out/lib$hook.so"
done

for lib in libhakuxcore.so libSDL3.so; do
  [ -s "$out/$lib" ] || {
    echo "app-libs.sh: failed to stage $lib into $out" >&2
    exit 1
  }
done

printf 'Staged verified ARM64 libraries in %s (debug symbols: %s)\n' "$out" "$keep_symbols"
ls -lh "$out"
