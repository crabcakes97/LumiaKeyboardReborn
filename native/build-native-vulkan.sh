#!/usr/bin/env bash
# Experimental .26 only; never replaces either CPU library.
set -euo pipefail
cd "$(dirname "$0")"
COMMIT=c331e9ca30b539cb5104150cabd654b6d6cd011c
: "${ANDROID_NDK:?Official Android NDK r28c path required}"
: "${SPIRV_HEADERS_DIR:?Installed SPIRV-Headers CMake config directory required}"
: "${GLSLC:?Absolute executable host glslc path required}"
: "${VULKAN_HEADERS_INCLUDE:?Official Vulkan-Headers include directory (vulkan.hpp) required}"
test -f "$VULKAN_HEADERS_INCLUDE/vulkan/vulkan.hpp"
: "${WHISPER_SOURCE:=$PWD/whisper.cpp}"
test -x "$GLSLC"
test "$(git -C "$WHISPER_SOURCE" rev-parse HEAD)" = "$COMMIT"
test -z "$(git -C "$WHISPER_SOURCE" status --porcelain --untracked-files=no)"
WHISPER_SOURCE=$(realpath "$WHISPER_SOURCE")
BUILD="$PWD/build-vulkan-arm64-api28"
cmake -S vulkan -B "$BUILD" -G Ninja \
    -DWHISPER_SOURCE="$WHISPER_SOURCE" \
    -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-28 \
    -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release \
    -DVulkan_GLSLC_EXECUTABLE="$GLSLC" \
    -DVulkan_INCLUDE_DIR="$VULKAN_HEADERS_INCLUDE" \
    -DSPIRV-Headers_DIR="$SPIRV_HEADERS_DIR"
cmake --build "$BUILD" -j"${JOBS:-4}" --target cronchwhispervk
LLVM="$ANDROID_NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
SO="$BUILD/libcronchwhispervk.so"
"$LLVM/llvm-strip" "$SO"
"$LLVM/llvm-readelf" -h -d -Ws "$SO" > "$BUILD/elf-verification.txt"
grep -q 'AArch64' "$BUILD/elf-verification.txt"
grep -q 'Java_com_cronch_wpkeyboard_WhisperGpuNative_transcribe' "$BUILD/elf-verification.txt"
! grep -q 'libc++_shared.so' "$BUILD/elf-verification.txt"
grep -q 'libvulkan.so' "$BUILD/elf-verification.txt"
mkdir -p ../lib/arm64-v8a
install -m644 "$SO" ../lib/arm64-v8a/libcronchwhispervk.so
sha256sum ../lib/arm64-v8a/libcronchwhispervk.so
