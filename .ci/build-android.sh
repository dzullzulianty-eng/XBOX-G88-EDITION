#!/usr/bin/env bash
set -euo pipefail

source "$(dirname "$0")/common.sh"

OUTPUT_DIR="${1:-}"
if [[ -z "$OUTPUT_DIR" ]]; then
    echo "Usage: $0 <output-dir>" >&2
    exit 1
fi

mkdir -p android/app/assets
rm -rf android/app/assets/data android/app/assets/shaders-builtin
cp -r data android/app/assets/data
cp -r vita3k/shaders-builtin android/app/assets/shaders-builtin

download_android_strings android/app/src/main/res

chmod +x android/gradlew

# Release is the default so Android native code uses full compiler
# optimizations and the APK can use R8/resource shrinking. Override with
# ANDROID_BUILD_TYPE=Reldebug when debugging is required.
BUILD_TYPE="${ANDROID_BUILD_TYPE:-Release}"
case "$BUILD_TYPE" in
    Release|Reldebug|Debug) ;;
    *)
        echo "Unsupported ANDROID_BUILD_TYPE: $BUILD_TYPE (use Release, Reldebug, or Debug)" >&2
        exit 1
        ;;
esac

pushd android > /dev/null
./gradlew --stacktrace ":app:assemble${BUILD_TYPE}"
popd > /dev/null

APK_PATH="android/app/build/outputs/apk/${BUILD_TYPE,,}/app-${BUILD_TYPE,,}.apk"
mkdir -p "$OUTPUT_DIR"
cp "$APK_PATH" "$OUTPUT_DIR/app.apk"
