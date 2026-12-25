# NovaHub — Windows runtime launcher

## Scripts

- `scripts/build-novahub-runtime.sh`: master preparation/diagnostic orchestrator.
- `scripts/run-windows-game.sh`: guarded launcher contract for the Android process supervisor.

The launcher is designed for NovaHub's app-private storage and does not require Termux.

## Required app-private layout

```text
files/runtime/
  proot/proot                 # Android ARM64/Bionic executable
  box64/box64                  # Android ARM64/Bionic Box64 executable
  rootfs/
    lib64/ld-linux-x86-64.so.2
    opt/wine/bin/wine          # x86_64/glibc Wine
  graphics/libnovahub_display.so
files/games/
  example.exe
```

The host Box64 binary must be built for Android ARM64/Bionic. Wine and its x86_64 Linux dependencies belong inside the glibc rootfs. Do not copy a desktop Linux Box64 binary into the host slot.

## Environment supplied by the Android app

Before starting the script, the app must set:

- `NOVAHUB_RUNTIME_ROOT`: absolute path to `files/runtime`.
- `NOVAHUB_GAMES_ROOT`: absolute path to `files/games`.
- `NOVAHUB_LOG_DIR`: app-private log directory.
- `NOVAHUB_DISPLAY_READY=1`: only after the Android Surface and native display bridge are actually initialized.
- `DISPLAY`: display endpoint exported by the bridge, if the selected backend uses it.

## Modes

Check installed files without launching:

```sh
NOVAHUB_RUNTIME_ROOT=/data/user/0/<package>/files/runtime \
NOVAHUB_GAMES_ROOT=/data/user/0/<package>/files/games \
sh scripts/run-windows-game.sh --check
```

Launch an imported executable:

```sh
NOVAHUB_RUNTIME_ROOT=/data/user/0/<package>/files/runtime \
NOVAHUB_GAMES_ROOT=/data/user/0/<package>/files/games \
NOVAHUB_DISPLAY_READY=1 \
sh scripts/run-windows-game.sh /data/user/0/<package>/files/games/example.exe --launch
```

The app must replace the example package path with its actual `filesDir`, start the script with a process supervisor, capture stdout/stderr and exit status, and terminate the child process when the game session closes.

## Current limitations

This is a guarded launch script and an integration contract, not proof that the runtime works. The repository still needs tested Android PRoot and Bionic Box64 binaries, a compatible glibc rootfs and Wine build, and a working Android display/input/audio bridge. The current game-session UI has not yet been wired to spawn this script. The script deliberately refuses `--launch` until the graphics bridge is present and the app confirms an active display. A valid PE header or a successful APK build does not prove game compatibility.
