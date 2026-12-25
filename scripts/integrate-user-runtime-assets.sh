#!/usr/bin/env bash
# Integrate user-supplied NovaHub runtime archives into a staging rootfs.
# This script prepares files only; it does not certify Android execution.
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
INPUT="${1:-$ROOT/runtime/input-assets}"
OUT="${2:-$ROOT/build/runtime/user-assets}"
TMP="$OUT/.extract"
ROOTFS="$OUT/rootfs"
mkdir -p "$INPUT" "$OUT" "$TMP" "$ROOTFS"

BOX="$INPUT/box64-bundle-x86-libs-v0.4.4.tar.gz"
FEX="$INPUT/FEX-FEX-2612.1.zip"
DXVK="$INPUT/dxvk-3.2.1.tar.gz"
VKD3D="$INPUT/vkd3d-proton-3.2.tar.zst"
PROOT="$INPUT/proot"

for f in "$BOX" "$FEX" "$DXVK" "$VKD3D" "$PROOT"; do
  [[ -s "$f" ]] || { echo "Missing input asset: $f" >&2; exit 2; }
done
command -v tar >/dev/null
command -v unzip >/dev/null
command -v readelf >/dev/null
command -v sha256sum >/dev/null
tar --help | grep -q -- --zstd || { echo "tar with zstd support is required" >&2; exit 2; }

safe_tar_list() {
  local archive="$1"
  shift
  local listing
  listing="$(tar "$@" -tf "$archive")"
  if printf '%s\n' "$listing" | grep -Eq '(^/|(^|/)\.\.(/|$))'; then
    echo "Unsafe archive path detected in $archive" >&2
    return 1
  fi
}
safe_tar_list "$BOX" -z
safe_tar_list "$DXVK" -z
safe_tar_list "$VKD3D" --zstd
unzip -tq "$FEX" >/dev/null
file "$PROOT"
readelf -h "$PROOT" | grep -q 'AArch64' || { echo "PRoot is not an AArch64 ELF" >&2; exit 2; }

rm -rf "$TMP"
mkdir -p "$TMP/box" "$TMP/dxvk" "$TMP/vkd3d" "$TMP/fex"
tar -xzf "$BOX" -C "$TMP/box"
tar -xzf "$DXVK" -C "$TMP/dxvk"
tar --zstd -xf "$VKD3D" -C "$TMP/vkd3d"
unzip -q "$FEX" -d "$TMP/fex"

# Verify expected upstream archive layouts before copying anything.
BOX64_LIB="$TMP/box/usr/lib/box64-x86_64-linux-gnu"
BOX32_LIB="$TMP/box/usr/lib/box64-i386-linux-gnu"
DXVK_DIR="$TMP/dxvk/dxvk-3.2.1"
VKD3D_DIR="$TMP/vkd3d/vkd3d-proton-3.2"
FEX_DIR="$TMP/fex/FEX-FEX-2612.1"
[[ -d "$BOX64_LIB" && -d "$BOX32_LIB" ]] || { echo "Unexpected Box64 library bundle layout" >&2; exit 2; }
[[ -s "$DXVK_DIR/x64/d3d11.dll" && -s "$DXVK_DIR/x32/d3d11.dll" ]] || { echo "DXVK x32/x64 DLLs missing" >&2; exit 2; }
[[ -s "$VKD3D_DIR/x64/d3d12.dll" && -s "$VKD3D_DIR/x86/d3d12.dll" ]] || { echo "VKD3D-Proton x86/x64 DLLs missing" >&2; exit 2; }
[[ -s "$FEX_DIR/CMakeLists.txt" ]] || { echo "FEX source tree incomplete" >&2; exit 2; }

mkdir -p "$ROOTFS/usr/lib" "$ROOTFS/opt/novahub" "$OUT/runtime/proot"
cp -a "$BOX64_LIB" "$ROOTFS/usr/lib/box64-x86_64-linux-gnu"
cp -a "$BOX32_LIB" "$ROOTFS/usr/lib/box64-i386-linux-gnu"
mkdir -p "$ROOTFS/opt/dxvk" "$ROOTFS/opt/vkd3d-proton"
cp -a "$DXVK_DIR/x32" "$DXVK_DIR/x64" "$ROOTFS/opt/dxvk/"
cp -a "$VKD3D_DIR/x86" "$VKD3D_DIR/x64" "$ROOTFS/opt/vkd3d-proton/"
install -m 0755 "$PROOT" "$OUT/runtime/proot/proot"

# Keep FEX source separate: it is an alternative CPU translator, not a Box64 plugin.
rm -rf "$OUT/third_party/fex-source"
mkdir -p "$OUT/third_party"
cp -a "$FEX_DIR" "$OUT/third_party/fex-source"

{
  echo "NovaHub user-supplied runtime asset inventory"
  echo "Generated: $(date -u +%Y-%m-%dT%H:%M:%SZ)"
  echo "PRoot: Android ARM64 ELF; source bundle: user supplied"
  echo "Box64 libraries: x86_64 and i386 guest libraries; Box64 executable is NOT included"
  echo "DXVK: x32/x64 DLLs staged; Vulkan compatibility is NOT certified"
  echo "VKD3D-Proton: x86/x64 DLLs staged; D3D12 compatibility is NOT certified"
  echo "FEX: source only; not built and not selected as active translator"
  echo
  sha256sum "$BOX" "$FEX" "$DXVK" "$VKD3D" "$PROOT"
} > "$OUT/ASSET-INVENTORY.txt"

echo "Prepared user assets under: $OUT"
echo "Rootfs additions: $ROOTFS/usr/lib and $ROOTFS/opt"
echo "PRoot staged at: $OUT/runtime/proot/proot"
echo "FEX source staged separately at: $OUT/third_party/fex-source"
echo "NOT READY: Box64 executable, Wine rootfs, Android display/audio/input bridge, Vulkan interop, and physical-device tests remain separate requirements."
