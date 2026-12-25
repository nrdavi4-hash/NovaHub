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
# Upstream Box64 hardcodes Android libc++_shared.so installation under
# /data/data/com.termux/... even when TERMUX=OFF. Redirect that one file
# into the NovaHub staging prefix so CI never writes to a device/system path.
python3 - "$SRC/CMakeLists.txt" <<'PY'
from pathlib import Path
import sys
p = Path(sys.argv[1])
s = p.read_text()
old = 'install(FILES ${CMAKE_SOURCE_DIR}/x64android/libc++_shared.so DESTINATION ${TERMUX_PATH}${INSTALL_PATH})'
new = 'install(FILES ${CMAKE_SOURCE_DIR}/x64android/libc++_shared.so DESTINATION lib/box64-x86_64-linux-gnu)'
if old not in s:
    raise SystemExit('Expected Android libc++ install rule not found; upstream CMakeLists changed')
p.write_text(s.replace(old, new, 1))
PY
command -v cmake >/dev/null && command -v ninja >/dev/null
mkdir -p "$OUT"
cmake -S "$SRC" -B "$OUT" -G Ninja \
  -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM="android-${API}" \
  -DCMAKE_BUILD_TYPE=Release -DANDROID=ON -DTERMUX=OFF -DARM_DYNAREC=ON -DNO_CONF_INSTALL=ON \
  -DCMAKE_INSTALL_PREFIX="$ROOT/build/runtime/package"
# Build for Android/Bionic without Box64's Termux-specific paths or the
# android-sysv-semaphore linker dependency. API 28 provides the needed pthread APIs.
cmake --build "$OUT" --parallel "${BUILD_JOBS:-2}"
cmake --install "$OUT"
echo "Box64 build completed. Inspect build/runtime/package and run Android ABI/dependency tests before packaging."
