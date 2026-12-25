#!/usr/bin/env bash
# Attempt a dedicated Android/Bionic PRoot build. Compilation is not runtime certification.
set -Eeuo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SRC="$ROOT/third_party/proot"
OUT="$ROOT/build/runtime/proot-android"
NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
[[ -n "$NDK" && -d "$NDK/toolchains/llvm" ]] || { echo "Android NDK not configured" >&2; exit 2; }
[[ -f "$SRC/configure" ]] || { echo "PRoot source/configure missing; prepare upstream source first" >&2; exit 2; }
API="${ANDROID_API_LEVEL:-26}"
HOST=aarch64-linux-android
TOOLBIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
export CC="$TOOLBIN/${HOST}${API}-clang"
export CXX="$TOOLBIN/${HOST}${API}-clang++"
export AR="$TOOLBIN/llvm-ar"
export RANLIB="$TOOLBIN/llvm-ranlib"
mkdir -p "$OUT"
cd "$OUT"
"$SRC/configure" --host=aarch64-linux-android --prefix="$ROOT/build/runtime/package"
make -j"${BUILD_JOBS:-2}"
make install
echo "PRoot compiled. REQUIRED: test ptrace, bind mounts, signals and exec on physical Android before enabling."
