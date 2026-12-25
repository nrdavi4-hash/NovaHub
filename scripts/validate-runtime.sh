#!/usr/bin/env bash
# Structural and ABI validation. Passing this script is not physical-device certification.
set -Eeuo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUNTIME="${1:-$ROOT/build/runtime/package}"
ROOTFS="${2:-$ROOT/build/runtime/rootfs}"
errors=0
check_file(){ if [[ -s "$1" ]]; then echo "FOUND $1"; else echo "MISSING $1"; errors=$((errors+1)); fi; }
check_exec(){ if [[ -x "$1" ]]; then echo "EXECUTABLE $1"; else echo "NOT EXECUTABLE $1"; errors=$((errors+1)); fi; }
check_exec "$RUNTIME/bin/box64"
check_exec "$RUNTIME/bin/proot"
check_file "$ROOTFS/lib64/ld-linux-x86-64.so.2"
check_exec "$ROOTFS/opt/wine/bin/wine"
check_file "$ROOT/app/src/main/assets/runtime/run-windows-game.sh"

for binary in "$RUNTIME/bin/box64" "$RUNTIME/bin/proot"; do
  if [[ -s "$binary" ]]; then
    echo "--- ELF inspection: $binary"
    file "$binary" || true
    header="$(readelf -h "$binary" 2>/dev/null || true)"
    printf '%s\n' "$header" | grep -E 'Class:|Machine:' || true
    if ! printf '%s\n' "$header" | grep -q 'AArch64'; then
      echo "ERROR: $binary is not identified as AArch64"
      errors=$((errors+1))
    fi
  fi
done

if (( errors )); then
  echo "Runtime package incomplete or ABI-invalid: $errors checks failed."
  exit 1
fi
echo "Structural checks passed. Physical Android tests for PRoot/Box64/Wine/display/audio remain mandatory."
