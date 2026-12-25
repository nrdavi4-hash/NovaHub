#!/usr/bin/env bash
# Create a minimal Debian amd64 rootfs. Requires debootstrap and qemu-user-static on Linux.
set -Eeuo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEST="${1:-$ROOT/build/runtime/rootfs}"
command -v debootstrap >/dev/null || { echo "Install debootstrap on the Linux build host" >&2; exit 2; }
command -v qemu-debootstrap >/dev/null || { echo "Install qemu-user-static/qemu-debootstrap" >&2; exit 2; }
mkdir -p "$DEST"
sudo qemu-debootstrap --arch=amd64 --variant=minbase bookworm "$DEST" https://deb.debian.org/debian
sudo chroot "$DEST" /usr/bin/env bash -lc 'apt-get update && apt-get install -y ca-certificates libc6 libstdc++6 libgcc-s1'
sudo chroot "$DEST" /usr/bin/env bash -lc 'mkdir -p /opt/wine/bin /opt/novahub'
echo "Created amd64/glibc rootfs at $DEST. Wine is NOT installed by this script."
