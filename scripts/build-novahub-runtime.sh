#!/usr/bin/env bash
# NovaHub Runtime master orchestrator.
# This prepares and audits the source/toolchain environment. It deliberately
# refuses to fabricate runtime binaries when target-specific build recipes are absent.
set -Eeuo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
LOG_DIR="$ROOT_DIR/build/novahub-runtime"
REPORT="$LOG_DIR/runtime-report.txt"
MODE="${1:-prepare}"

mkdir -p "$LOG_DIR"
exec > >(tee "$LOG_DIR/master.log") 2>&1

log() { printf '[NovaHub Runtime] %s\n' "$*"; }
fail() { log "ERRO: $*"; exit 1; }
has() { command -v "$1" >/dev/null 2>&1; }

log "Modo: $MODE"
log "Raiz: $ROOT_DIR"

case "$MODE" in
  prepare|doctor|build) ;;
  *) fail "Uso: bash scripts/build-novahub-runtime.sh [prepare|doctor|build]" ;;
esac

for tool in bash git python3; do
  has "$tool" || fail "Ferramenta obrigatória ausente: $tool"
done

[[ -f "$ROOT_DIR/runtime/sources.json" ]] || fail "runtime/sources.json não encontrado"
[[ -f "$ROOT_DIR/runtime/manifest.json" ]] || fail "runtime/manifest.json não encontrado"
[[ -f "$ROOT_DIR/scripts/run-windows-game.sh" ]] || fail "scripts/run-windows-game.sh não encontrado"

log "Validando JSON dos manifestos"
python3 - "$ROOT_DIR/runtime/sources.json" "$ROOT_DIR/runtime/manifest.json" <<'PY'
import json, pathlib, sys
for name in sys.argv[1:]:
    data = json.loads(pathlib.Path(name).read_text(encoding="utf-8"))
    print(f"OK JSON: {name}")
sources = json.loads(pathlib.Path(sys.argv[1]).read_text())
for item in sources.get("sources", []):
    if not item.get("url", "").startswith("https://"):
        raise SystemExit(f"URL não HTTPS: {item.get('name')}")
    if not item.get("ref"):
        raise SystemExit(f"Ref ausente: {item.get('name')}")
print(f"OK: {len(sources.get('sources', []))} repositórios upstream declarados")
PY

if [[ "$MODE" == "prepare" || "$MODE" == "build" ]]; then
  log "Clonando/atualizando fontes upstream"
  bash "$ROOT_DIR/scripts/clone-runtime-sources.sh"
fi

log "Launcher Windows encontrado: scripts/run-windows-game.sh"
log "Verificando ferramentas de compilação"
TOOLS=(cmake ninja make clang clang++ meson pkg-config)
{
  echo "NovaHub Runtime diagnostic"
  echo "Timestamp UTC: $(date -u +%Y-%m-%dT%H:%M:%SZ)"
  echo "Host: $(uname -a)"
  echo "Mode: $MODE"
  echo
  for tool in "${TOOLS[@]}"; do
    if has "$tool"; then printf 'FOUND  %s: %s\n' "$tool" "$(command -v "$tool")"
    else printf 'MISSING %s\n' "$tool"; fi
  done
  echo
  for var in ANDROID_NDK_HOME ANDROID_NDK_ROOT ANDROID_HOME; do
    printf '%s=%s\n' "$var" "${!var:-not-set}"
  done
} | tee "$REPORT"

if [[ "$MODE" == "doctor" ]]; then
  log "Diagnóstico concluído. Consulte $REPORT"
  exit 0
fi

if [[ "$MODE" == "build" ]]; then
  BUILD_DIR="$ROOT_DIR/runtime/build"
  [[ -d "$BUILD_DIR" ]] || fail "Receitas específicas ainda não existem em runtime/build/. Nenhum binário será declarado pronto."
  mapfile -t recipes < <(find "$BUILD_DIR" -maxdepth 1 -type f -name 'build-*.sh' -print | sort)
  (("${#recipes[@]}" > 0)) || fail "Nenhuma receita build-*.sh encontrada. Runtime continua incompleto."
  for recipe in "${recipes[@]}"; do
    log "Executando receita: $recipe"
    bash "$recipe"
  done
  log "Receitas concluídas; isso ainda não substitui testes no Galaxy A17."
else
  log "Preparação de fontes concluída."
fi

log "Status honesto: fontes preparadas não são binários Android. O runtime só pode ser marcado funcional após PRoot + Box64 + Wine + bridge gráfica/áudio e teste real."
log "Relatório: $REPORT"
