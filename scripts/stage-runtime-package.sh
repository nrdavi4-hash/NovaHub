#!/usr/bin/env bash
# Stage compiled ARM64 tools and amd64 Wine rootfs in the exact layout expected by the app.
# This does not create the Android graphics/audio/input bridge.
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PACKAGE="${1:-$ROOT/build/runtime/package}"
ROOTFS="${2:-$ROOT/build/runtime/rootfs}"
DEST="${3:-$ROOT/build/runtime/staged}"

BOX64="$PACKAGE/bin/box64"
PROOT="$PACKAGE/bin/proot"
[[ -x "$BOX64" ]] || { echo "Missing executable: $BOX64" >&2; exit 2; }
[[ -x "$PROOT" ]] || { echo "Missing executable: $PROOT" >&2; exit 2; }
[[ -x "$ROOTFS/opt/wine/bin/wine" ]] || { echo "Missing Wine in rootfs" >&2; exit 2; }
[[ -e "$ROOTFS/lib64/ld-linux-x86-64.so.2" || -e "$ROOTFS/lib/x86_64-linux-gnu/ld-linux-x86-64.so.2" ]] || {
  echo "Missing x86_64 glibc loader in rootfs" >&2; exit 2;
}

rm -rf "$DEST"
mkdir -p "$DEST/runtime/proot" "$DEST/runtime/box64"
install -m 0755 "$PROOT" "$DEST/runtime/proot/proot"
install -m 0755 "$BOX64" "$DEST/runtime/box64/box64"
cp -a "$ROOTFS" "$DEST/runtime/rootfs"
install -m 0644 "$ROOT/app/src/main/assets/runtime/run-windows-game.sh" "$DEST/runtime/run-windows-game.sh"

cat > "$DEST/STATUS.txt" <<'EOF'
NovaHub runtime staging report
Included: Android ARM64 PRoot binary (build output)
Included: Android ARM64 Box64 binary (build output)
Included: Debian amd64/glibc rootfs with Wine
Not included: NovaHub Android display/input/audio bridge
Not certified: Android PRoot/Box64 runtime behavior on physical devices
Not certified: launching any Windows game
Do not mark Windows game execution ready until bridge integration and device tests pass.
EOF

echo "Staged runtime layout at $DEST"
find "$DEST/runtime" -maxdepth 3 -type f -printf '%P %s bytes\n' | sort
