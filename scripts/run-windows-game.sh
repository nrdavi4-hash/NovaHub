#!/system/bin/sh
# NovaHub Windows launcher contract.
# Called by the Android app's process supervisor; not a Termux script.
set -eu

RUNTIME_ROOT="${NOVAHUB_RUNTIME_ROOT:-}"
GAMES_ROOT="${NOVAHUB_GAMES_ROOT:-}"
GAME_EXE="${1:-}"
ACTION="${2:---check}"
LOG_DIR="${NOVAHUB_LOG_DIR:-}"

fail() { echo "[NovaHub] ERRO: $*" >&2; exit 1; }
info() { echo "[NovaHub] $*"; }
need_file() { [ -f "$1" ] && [ -s "$1" ] || fail "Arquivo ausente ou vazio: $1"; }

[ -n "$RUNTIME_ROOT" ] || fail "NOVAHUB_RUNTIME_ROOT não foi definido pelo aplicativo."
[ -n "$GAMES_ROOT" ] || fail "NOVAHUB_GAMES_ROOT não foi definido pelo aplicativo."
[ -d "$RUNTIME_ROOT" ] || fail "Pasta runtime não existe."
[ -d "$GAMES_ROOT" ] || fail "Pasta games não existe."

PROOT="$RUNTIME_ROOT/proot/proot"
BOX64="$RUNTIME_ROOT/box64/box64"
ROOTFS="$RUNTIME_ROOT/rootfs"
WINE="$ROOTFS/opt/wine/bin/wine"
DISPLAY_BRIDGE="$RUNTIME_ROOT/graphics/libnovahub_display.so"

need_file "$PROOT"
[ -x "$PROOT" ] || fail "PRoot não tem permissão de execução."
need_file "$BOX64"
[ -x "$BOX64" ] || fail "Box64 host ARM64/Bionic não tem permissão de execução."
[ -d "$ROOTFS" ] || fail "Rootfs Linux não instalado."
need_file "$ROOTFS/lib64/ld-linux-x86-64.so.2" 2>/dev/null || {
  [ -s "$ROOTFS/lib/x86_64-linux-gnu/ld-linux-x86-64.so.2" ] ||
    fail "Loader glibc x86_64 não encontrado no rootfs."
}
need_file "$WINE"

if [ "$ACTION" = "--check" ]; then
  info "Componentes essenciais encontrados."
  info "PRoot: $PROOT"
  info "Box64 host: $BOX64"
  info "Wine: $WINE"
  if [ -s "$DISPLAY_BRIDGE" ]; then info "Bridge gráfica presente."
  else info "Bridge gráfica AUSENTE; execução de jogos com interface ainda bloqueada."; fi
  info "Este diagnóstico não prova que o runtime consegue executar um jogo."
  exit 0
fi

[ "$ACTION" = "--launch" ] || fail "Uso: run-windows-game.sh /caminho/jogo.exe --check|--launch"
[ -n "$GAME_EXE" ] || fail "Informe o caminho do .exe."
[ -f "$GAME_EXE" ] || fail "Executável não encontrado: $GAME_EXE"
case "$GAME_EXE" in "$GAMES_ROOT"/*) ;; *) fail "Por segurança, importe o jogo para a pasta privada games do NovaHub."; esac

# A bridge é criada/gerenciada pelo processo Android. O script não inventa um DISPLAY.
[ -s "$DISPLAY_BRIDGE" ] || fail "Bridge gráfica do NovaHub ainda não instalada."
[ "${NOVAHUB_DISPLAY_READY:-0}" = "1" ] || fail "O aplicativo ainda não confirmou uma Surface/display ativo (NOVAHUB_DISPLAY_READY=1)."

MAGIC="$(dd if="$GAME_EXE" bs=2 count=1 2>/dev/null || true)"
[ "$MAGIC" = "MZ" ] || fail "O arquivo não possui cabeçalho PE/Windows MZ."

GUEST_NAME="${GAME_EXE##*/}"
GUEST_EXE="/games/$GUEST_NAME"
[ -n "$LOG_DIR" ] && mkdir -p "$LOG_DIR"
info "Iniciando $GUEST_EXE"
info "O processo será supervisionado pelo aplicativo Android."

# PRoot supplies the Linux filesystem view. Box64 itself must be an Android
# ARM64/Bionic executable; Wine and its x86_64 glibc libraries stay in rootfs.
set -- "$PROOT" -0 -r "$ROOTFS" -w /   -b "$GAMES_ROOT:/games"   -b "$RUNTIME_ROOT:/novahub-runtime"   -b /dev -b /proc -b /sys   -b /system:/system -b /apex:/apex   /novahub-runtime/box64/box64 /opt/wine/bin/wine "$GUEST_EXE"

if [ -n "${DISPLAY:-}" ]; then export DISPLAY; fi
export BOX64_LOG="${BOX64_LOG:-0}"
exec "$@"
