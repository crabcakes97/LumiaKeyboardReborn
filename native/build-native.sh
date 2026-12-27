#!/usr/bin/env bash
# Build libcronchwhisper.so (whisper.cpp, MIT) for arm64-v8a + armeabi-v7a.
# Pinned whisper.cpp commit; clones it if missing. Needs Android NDK + cmake.
# Output: ../lib/<abi>/libcronchwhisper.so (stripped)
set -euo pipefail
cd "$(dirname "$0")"

WHISPER_COMMIT="c331e9ca30b539cb5104150cabd654b6d6cd011c"
NDK="${ANDROID_NDK:-$HOME/workspace/onelineage/android-sdk/ndk/28.2.13676358}"
TOOLCHAIN="$NDK/build/cmake/android.toolchain.cmake"
LLVM="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"

if [ ! -d whisper.cpp ]; then
    git clone https://github.com/ggml-org/whisper.cpp whisper.cpp
    git -C whisper.cpp checkout "$WHISPER_COMMIT"
fi
actual=$(git -C whisper.cpp rev-parse HEAD)
[ "$actual" = "$WHISPER_COMMIT" ] ||
    { echo "whisper.cpp checkout is not the pinned commit; refusing build"; exit 1; }
[ -z "$(git -C whisper.cpp status --porcelain --untracked-files=no)" ] ||
    { echo "whisper.cpp tracked files are modified; refusing build"; exit 1; }

for ABI in arm64-v8a armeabi-v7a; do
    BUILD="build-$ABI"
    cmake -S whisper.cpp -B "$BUILD" -G "Unix Makefiles" \
        -DCMAKE_TOOLCHAIN_FILE="$TOOLCHAIN" \
        -DANDROID_ABI="$ABI" -DANDROID_PLATFORM=android-21 \
        -DCMAKE_BUILD_TYPE=Release -DBUILD_SHARED_LIBS=OFF -DANDROID_STL=c++_static \
        -DWHISPER_BUILD_EXAMPLES=OFF -DWHISPER_BUILD_TESTS=OFF \
        -DWHISPER_BUILD_SERVER=OFF -DGGML_OPENMP=OFF -DGGML_LLAMAFILE=OFF \
        > "$BUILD-configure.log" 2>&1 || { tail -20 "$BUILD-configure.log"; exit 1; }
    cmake --build "$BUILD" -j"$(nproc)" > "$BUILD-build.log" 2>&1 \
        || { tail -20 "$BUILD-build.log"; exit 1; }
    case "$ABI" in
        arm64-v8a)   TRIPLE=aarch64-linux-android26 ;;
        armeabi-v7a) TRIPLE=armv7a-linux-androideabi26 ;;
    esac
    mkdir -p "../lib/$ABI"
    "$LLVM/$TRIPLE-clang++" -O3 -fPIC -shared -std=c++17 -static-libstdc++ \
        -I whisper.cpp/include -I whisper.cpp/ggml/include \
        jni/cronch_whisper.cpp \
        -Wl,--start-group \
        "$BUILD/src/libwhisper.a" \
        "$BUILD/ggml/src/libggml.a" \
        "$BUILD/ggml/src/libggml-base.a" \
        "$BUILD/ggml/src/libggml-cpu.a" \
        -Wl,--end-group \
        -llog -landroid -lm -ldl \
        -o "../lib/$ABI/libcronchwhisper.so"
    "$LLVM/llvm-strip" "../lib/$ABI/libcronchwhisper.so"
    ls -l "../lib/$ABI/libcronchwhisper.so"
done
echo "native build ok"
