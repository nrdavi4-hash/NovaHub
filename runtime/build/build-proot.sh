#!/usr/bin/env bash
# Attempt a dedicated Android/Bionic PRoot build. Compilation is not a runtime certification.
set -Eeuo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SRC="$ROOT/third_party/proot"
OUT="$ROOT/build/runtime/proot-android"
NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
[[ -n "$NDK" && -d "$NDK/toolchains/llvm" ]] || { echo "Android NDK not configured" >&2; exit 2; }
[[ -f "$SRC/configure" ]] || { echo "PRoot source/configure missing; prepare upstream source first" >&2; exit 2; }
API="${ANDROID_API_LEVEL:-26}"
HOST=aarch64-linux-android
export CC="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/${HOST}${API}-clang"
export CXX="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/${HOST}${API}-clang++"
export AR="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-ar"
export RANLIB="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-ranlib"
mkdir -p "$OUT"
cd "$OUT"
"$SRC/configure" --host=aarch64-linux-android --prefix="$ROOT/build/runtime/package"
make -C "$SRC" -j"${BUILD_JOBS:-2}"
make -C "$SRC" install
echo "PRoot compiled. REQUIRED: test ptrace, bind mounts, signals and exec on physical Android before enabling."
