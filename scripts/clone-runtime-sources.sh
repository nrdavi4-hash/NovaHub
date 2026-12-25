#!/usr/bin/env bash
set -Eeuo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MANIFEST="$ROOT_DIR/runtime/sources.json"
DEST="$ROOT_DIR/third_party"

command -v git >/dev/null 2>&1 || { echo "ERRO: git não está instalado." >&2; exit 1; }
command -v python3 >/dev/null 2>&1 || { echo "ERRO: python3 não está instalado." >&2; exit 1; }
[[ -f "$MANIFEST" ]] || { echo "ERRO: manifesto não encontrado: $MANIFEST" >&2; exit 1; }

mkdir -p "$DEST"
python3 - "$MANIFEST" "$DEST" <<'PY'
import json, pathlib, subprocess, sys
manifest = json.loads(pathlib.Path(sys.argv[1]).read_text())
dest = pathlib.Path(sys.argv[2])
failed = []
for item in manifest["sources"]:
    name, url, ref = item["name"], item["url"], item["ref"]
    target = dest / name
    print(f"\n=== {name}: {url} [{ref}] ===", flush=True)
    if target.exists():
        print(f"Atualizando checkout existente: {target}", flush=True)
        commands = [
            ["git", "-C", str(target), "fetch", "--depth=1", "origin", ref],
            ["git", "-C", str(target), "checkout", "--force", "FETCH_HEAD"]
        ]
    else:
        commands = [[
            "git", "clone", "--depth=1", "--filter=blob:none",
            "--single-branch", "--branch", ref, url, str(target)
        ]]
    try:
        for cmd in commands:
            subprocess.run(cmd, check=True)
        sha = subprocess.check_output(
            ["git", "-C", str(target), "rev-parse", "HEAD"], text=True
        ).strip()
        (target / "NOVAHUB_UPSTREAM.txt").write_text(
            f"Upstream: {url}\nRef requested: {ref}\nChecked out commit: {sha}\n"
            "This checkout is source code only. Review upstream licenses before redistribution.\n"
        )
        print(f"OK {name}: {sha}", flush=True)
    except subprocess.CalledProcessError as exc:
        failed.append(name)
        print(f"FALHOU {name}: {exc}", file=sys.stderr, flush=True)
if failed:
    print("Falha nos componentes: " + ", ".join(failed), file=sys.stderr)
    sys.exit(1)
print("\nTodos os repositórios-fonte foram clonados.")
PY
