#!/usr/bin/env bash
# Attempt a dedicated Android/Bionic PRoot build. Compilation is not runtime certification.
set -Eeuo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SRC="$ROOT/third_party/proot"
OUT="$ROOT/build/runtime/proot-android"
NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
[[ -n "$NDK" && -d "$NDK/toolchains/llvm" ]] || { echo "Android NDK not configured" >&2; exit 2; }
[[ -f "$SRC/src/GNUmakefile" ]] || { echo "PRoot src/GNUmakefile missing; prepare upstream source first" >&2; exit 2; }
# Upstream VPATH already resolves source prerequisites. Its COMPILE rule
# prepends SRC again, which duplicates absolute paths in out-of-tree builds.
python3 - "$SRC/src/GNUmakefile" <<'PY'
from pathlib import Path
import sys
p = Path(sys.argv[1])
s = p.read_text()
old = '-MD -c $(SRC)$< -o $@'
new = '-MD -c $< -o $@'
if old not in s:
    raise SystemExit('Expected PRoot COMPILE source-prefix rule not found')
p.write_text(s.replace(old, new, 1))
PY
API="${ANDROID_API_LEVEL:-28}"
HOST=aarch64-linux-android
TOOLBIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
export CC="$TOOLBIN/${HOST}${API}-clang"
export CXX="$TOOLBIN/${HOST}${API}-clang++"
export AR="$TOOLBIN/llvm-ar"
export RANLIB="$TOOLBIN/llvm-ranlib"
PKG="$ROOT/build/runtime/package"
mkdir -p "$OUT" "$PKG/lib" "$PKG/bin"
# Termux/PRoot upstream uses src/GNUmakefile, not an Autoconf ./configure script.
# Build against the Android cross compiler and stage only into NovaHub's package.
cd "$OUT"
make -f "$SRC/src/GNUmakefile" -j"${BUILD_JOBS:-2}" \
  CC="$CC" LD="$CC" AR="$AR" STRIP="$TOOLBIN/llvm-strip" \
  CPPFLAGS="-D_FILE_OFFSET_BITS=64 -D_GNU_SOURCE" \
  CFLAGS="-O2 -fPIC -Wall -Wextra" \
  LDFLAGS="-ltalloc -Wl,-z,noexecstack"
install -D -m 0755 proot "$PKG/bin/proot"
echo "PRoot compiled. REQUIRED: test ptrace, bind mounts, signals and exec on physical Android before enabling."
