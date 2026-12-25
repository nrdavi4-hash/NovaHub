#!/usr/bin/env bash
# Install Debian amd64 Wine packages into a prepared amd64 rootfs.
set -Eeuo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ROOTFS="\${1:-$ROOT/build/runtime/rootfs}"
[[ -x "$ROOTFS/bin/bash" ]] || { echo "Rootfs not found; run create-x86_64-rootfs.sh first" >&2; exit 2; }
sudo chroot "$ROOTFS" /usr/bin/env bash -lc '
  set -Eeuo pipefail
  dpkg --add-architecture i386
  apt-get update
  DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends wine wine64 wine32:i386
  mkdir -p /opt/wine/bin
  ln -sf /usr/bin/wine /opt/wine/bin/wine

  echo "Installed Wine loader files:"
  find /usr/lib /lib -name ntdll.so -printf "%h\n" 2>/dev/null | sort -u

  # Debian multiarch packages place the Unix ntdll loaders below
  # architecture-specific directories such as .../wine/x86_64-unix.
  # WINEDLLPATH expects their common parent (the .../wine directory).
  mapfile -t WINE_DLL_DIRS < <(
    find /usr/lib /lib -name ntdll.so -printf "%h\n" 2>/dev/null |
      sed -E "s#/(x86_64|i386|aarch64)-unix$##" |
      sort -u
  )
  if [[ \${#WINE_DLL_DIRS[@]} -eq 0 ]]; then
    echo "ERROR: Wine ntdll.so loader files were not found in the rootfs." >&2
    dpkg -L libwine:amd64 libwine:i386 2>/dev/null | grep -E "ntdll\.so$" || true
    exit 1
  fi
  export WINEDLLPATH="$(IFS=:; echo "\${WINE_DLL_DIRS[*]}")"
  echo "WINEDLLPATH=$WINEDLLPATH"
  dpkg-query -W -f="\${db:Status-Status} \${Architecture} \${Version}\\n" wine wine64 wine32:i386
  wine --version
'
echo "Wine package install and loader smoke test finished in guest rootfs. GUI backend and Box64 execution still require separate validation."
