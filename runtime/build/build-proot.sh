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
s = s.replace(old, new, 1)
# This generated-source rule is also relative to the caller's working directory
# in upstream PRoot; make it resolve the AWK script from the source tree.
old_awk = 'awk -f loader/loader-info.awk > $@'
new_awk = 'awk -f $(SRC)loader/loader-info.awk > $@'
if old_awk not in s:
    raise SystemExit('Expected PRoot loader-info AWK rule not found')
p.write_text(s.replace(old_awk, new_awk, 1))
PY
API="${ANDROID_API_LEVEL:-28}"
HOST=aarch64-linux-android
TOOLBIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
export CC="$TOOLBIN/${HOST}${API}-clang"
export CXX="$TOOLBIN/${HOST}${API}-clang++"
export AR="$TOOLBIN/llvm-ar"
export RANLIB="$TOOLBIN/llvm-ranlib"
export STRIP="$TOOLBIN/llvm-strip"
# PRoot's loader-wrapping rule inspects the target object architecture and
# converts the stripped loader binary into an Android ELF object. Host GNU
# objcopy/objdump report an unknown architecture for this cross-built object.
export OBJCOPY="$TOOLBIN/llvm-objcopy"
export OBJDUMP="$TOOLBIN/llvm-objdump"
PKG="$ROOT/build/runtime/package"
TALLOC_VERSION=2.5.0
TALLOC_SHA256=912afa237510ae542a7733998eb18a12bcda35ab6729c8e2ddb43e8d0ebab007
TALLOC_ROOT="$ROOT/build/runtime/talloc"
TALLOC_PREFIX="$TALLOC_ROOT/prefix"
mkdir -p "$OUT" "$PKG/lib" "$PKG/bin" "$TALLOC_ROOT"
# Build the exact PRoot dependency for Android ARM64; a host libtalloc-dev
# package would be x86_64 and cannot be linked into the Android executable.
if [[ ! -f "$TALLOC_ROOT/talloc-$TALLOC_VERSION.tar.gz" ]]; then
  curl -fsSL "https://www.samba.org/ftp/talloc/talloc-$TALLOC_VERSION.tar.gz" \
    -o "$TALLOC_ROOT/talloc-$TALLOC_VERSION.tar.gz"
fi
echo "$TALLOC_SHA256  $TALLOC_ROOT/talloc-$TALLOC_VERSION.tar.gz" | sha256sum -c -
if [[ ! -f "$TALLOC_ROOT/source/configure" ]]; then
  mkdir -p "$TALLOC_ROOT/source"
  tar -xzf "$TALLOC_ROOT/talloc-$TALLOC_VERSION.tar.gz" \
    --strip-components=1 -C "$TALLOC_ROOT/source"
fi
cat > "$TALLOC_ROOT/source/cross-answers.txt" <<'ANSWERS'
Checking uname sysname type: "Linux"
Checking uname machine type: "dontcare"
Checking uname release type: "dontcare"
Checking uname version type: "dontcare"
Checking simple C program: OK
building library support: OK
Checking for large file support: OK
Checking for -D_FILE_OFFSET_BITS=64: OK
Checking for WORDS_BIGENDIAN: OK
Checking for C99 vsnprintf: OK
Checking for HAVE_SECURE_MKSTEMP: OK
rpath library support: OK
-Wl,--version-script support: FAIL
Checking correct behavior of strtoll: OK
Checking correct behavior of strptime: OK
Checking for HAVE_IFACE_GETIFADDRS: OK
Checking for HAVE_IFACE_IFCONF: OK
Checking for HAVE_IFACE_IFREQ: OK
Checking getconf LFS_CFLAGS: OK
Checking for large file support without additional flags: OK
Checking for working strptime: OK
Checking for HAVE_SHARED_MMAP: OK
Checking for HAVE_MREMAP: OK
Checking for HAVE_INCOHERENT_MMAP: OK
Checking getconf large file support flags work: OK
ANSWERS
(
  cd "$TALLOC_ROOT/source"
  ./configure --prefix="$TALLOC_PREFIX" --disable-rpath --disable-python \
    --without-gettext --cross-compile --cross-answers=cross-answers.txt
  make -j"${BUILD_JOBS:-2}"
  make install
  # Provide a static archive for a self-contained PRoot executable.
  cd bin/default
  # Match the upstream Termux package recipe: archive the Talloc objects only.
  "$AR" rcs "$TALLOC_PREFIX/lib/libtalloc.a" talloc*.o
)
# PRoot's upstream makefile uses VPATH for source discovery. Its compile rule
# is patched above to avoid prefixing already-resolved absolute source paths.
cd "$OUT"
make -f "$SRC/src/GNUmakefile" -j"${BUILD_JOBS:-2}" \
  CC="$CC" LD="$CC" AR="$AR" STRIP="$STRIP" \
  OBJCOPY="$OBJCOPY" OBJDUMP="$OBJDUMP" \
  CPPFLAGS="-D_FILE_OFFSET_BITS=64 -D_GNU_SOURCE -I. -I$SRC/src -I$TALLOC_PREFIX/include" \
  CFLAGS="-O2 -fPIC -Wall -Wextra" \
  LDFLAGS="-L$TALLOC_PREFIX/lib -ltalloc -Wl,-z,noexecstack"
install -D -m 0755 proot "$PKG/bin/proot"
echo "PRoot compiled. REQUIRED: test ptrace, bind mounts, signals and exec on physical Android before enabling."
