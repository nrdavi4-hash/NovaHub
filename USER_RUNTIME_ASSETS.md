# Integrating the supplied NovaHub runtime assets

The integration script accepts the five files supplied in the conversation. Put them in `runtime/input-assets/` using these exact names:

- `box64-bundle-x86-libs-v0.4.4.tar.gz`
- `FEX-FEX-2612.1.zip`
- `dxvk-3.2.1.tar.gz`
- `vkd3d-proton-3.2.tar.zst`
- `proot`

Run:

```bash
bash scripts/integrate-user-runtime-assets.sh
```

Or pass another input directory and output directory:

```bash
bash scripts/integrate-user-runtime-assets.sh /path/to/input-assets /path/to/output
```

## What it stages

- The supplied Android ARM64 PRoot executable at `runtime/proot/proot`.
- Box64 guest libraries into the staged rootfs under `usr/lib/box64-x86_64-linux-gnu` and `usr/lib/box64-i386-linux-gnu`.
- DXVK 32/64-bit DLLs under `opt/dxvk`.
- VKD3D-Proton 32/64-bit DLLs under `opt/vkd3d-proton`.
- FEX source under `third_party/fex-source`, kept separate from the active Box64 path.
- An asset inventory with SHA-256 checksums.

## What it does not do

- The Box64 library bundle does **not** include the Box64 executable.
- FEX is source code and is not compiled by this script.
- It does not install Wine, create a complete Debian/glibc rootfs, or integrate DLL overrides into a Wine prefix.
- It does not implement the Android display, touch/input, audio, Vulkan, or lifecycle bridge.
- It does not prove that PRoot, Box64, Wine, DXVK, or VKD3D-Proton work together on a physical phone.

The supplied PRoot binary is identified as Android ARM64, statically linked, and built for Android API 24. That is a useful compatibility signal, not a guarantee that its ptrace, process, and filesystem behavior works on every Android 16 device.

For the Galaxy A17 4G (Mali-G57), keep DXVK and VKD3D-Proton disabled until NovaHub validates Vulkan interop and the device driver. Do not select Qualcomm Turnip for this Mali GPU.

The script stages files in a separate output tree and does not overwrite the existing runtime or APK assets. Review the inventory and licensing notices before redistributing any supplied binaries.
