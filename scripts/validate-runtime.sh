#!/usr/bin/env bash
# Structural validation only; file presence is not game compatibility.
set -Eeuo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUNTIME="${1:-$ROOT/build/runtime/package}"
ROOTFS="${2:-$ROOT/build/runtime/rootfs}"
errors=0
check_file(){ if [[ -s "$1" ]]; then echo "FOUND $1"; else echo "MISSING $1"; errors=$((errors+1)); fi; }
check_file "$RUNTIME/bin/box64"
check_file "$RUNTIME/bin/proot"
check_file "$ROOTFS/lib64/ld-linux-x86-64.so.2"
check_file "$ROOTFS/usr/bin/wine"
check_file "$ROOT/app/src/main/assets/runtime/run-windows-game.sh"
if [[ -s "$RUNTIME/bin/box64" ]]; then file "$RUNTIME/bin/box64" || true; readelf -h "$RUNTIME/bin/box64" 2>/dev/null | grep -E 'Class:|Machine:' || true; fi
if (( errors )); then echo "Runtime package incomplete: $errors required checks failed."; exit 1; fi
echo "Files exist. Physical Android tests for PRoot/Box64/Wine/display/audio remain mandatory."
