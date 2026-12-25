#!/usr/bin/env bash
# Install Debian amd64 Wine packages into a prepared amd64 rootfs.
set -Eeuo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ROOTFS="${1:-$ROOT/build/runtime/rootfs}"
[[ -x "$ROOTFS/bin/bash" ]] || { echo "Rootfs not found; run create-x86_64-rootfs.sh first" >&2; exit 2; }
sudo chroot "$ROOTFS" /usr/bin/env bash -lc '
  dpkg --add-architecture i386
  apt-get update
  DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends wine wine64 wine32:i386
  mkdir -p /opt/wine/bin
  ln -sf /usr/bin/wine /opt/wine/bin/wine
  dpkg-query -W -f="\${db:Status-Status} \${Architecture} \${Version}\\n" wine wine64 wine32:i386
  wine --version
'
echo "Wine package install finished in guest rootfs. Validate architecture, dependencies and GUI backend before shipping."
