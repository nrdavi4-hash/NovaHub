#!/usr/bin/env bash
# Build Box64 for Android ARM64/Bionic using an installed Android NDK.
set -Eeuo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SRC="$ROOT/third_party/box64"
OUT="$ROOT/build/runtime/box64-android"
# Bionic exposes glob/globfree and pthread mutex protocol APIs from Android API 28.
API="${ANDROID_API_LEVEL:-28}"
NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
[[ -n "$NDK" && -f "$NDK/build/cmake/android.toolchain.cmake" ]] || { echo "ANDROID_NDK_HOME/ROOT must point to a valid NDK" >&2; exit 2; }
[[ -f "$SRC/CMakeLists.txt" ]] || { echo "Box64 source missing; run scripts/clone-runtime-sources.sh" >&2; exit 2; }
command -v cmake >/dev/null && command -v ninja >/dev/null
mkdir -p "$OUT"
cmake -S "$SRC" -B "$OUT" -G Ninja \
  -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM="android-${API}" \
  -DCMAKE_BUILD_TYPE=Release -DANDROID=ON -DTERMUX=ON -DARM_DYNAREC=ON \
  -DCMAKE_INSTALL_PREFIX="$ROOT/build/runtime/package"
# TERMUX=ON enables Box64's Android/Bionic pthread compatibility guards; it does NOT
# add a Termux app/runtime dependency. NovaHub still ships and launches its own files.
cmake --build "$OUT" --parallel "${BUILD_JOBS:-2}"
cmake --install "$OUT"
echo "Box64 build completed. Inspect build/runtime/package and run Android ABI/dependency tests before packaging."
