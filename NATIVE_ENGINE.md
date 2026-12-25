# NovaHub Runtime — Android ARM64 target

## Selected device

The first target is the **Samsung Galaxy A17 4G, 8 GB RAM**. The 4G model uses the MediaTek Helio G99 and Mali-G57 MC2; it must not be confused with the Galaxy A17 5G (Exynos/Mali-G68 family).

The device profile is stored in [runtime/device-profiles/samsung-galaxy-a17-4g.json](runtime/device-profiles/samsung-galaxy-a17-4g.json). Exact model code, Android build, Vulkan support, renderer, and available storage still need to be read from the physical phone.

## Correct runtime architecture

NovaHub's Android host is ARM64/Bionic. A desktop Linux/glibc Wine binary is not a native Android executable and must not be launched directly by Android.

The planned Termux-free architecture is a **bundled Linux userspace** managed by NovaHub itself:

1. Android ARM64 app owns the files, lifecycle, permissions, and UI.
2. An Android-compatible PRoot launcher enters an app-private x86_64 Linux/glibc root filesystem.
3. A verified Box64 integration translates x86_64 Linux processes for the ARM64 device.
4. Wine runs inside that Linux userspace and implements the Windows API.
5. A NovaHub Android bridge provides display, input, audio, and process lifecycle integration.
6. DXVK/VKD3D-Proton are optional graphics layers, enabled only after Vulkan interop is proven on this Mali GPU.

This does not require the user to install Termux. PRoot is not itself an emulator; Box64 and Wine are separate required pieces.

## Galaxy A17 4G graphics strategy

The selected 4G device uses a Mali-G57 MC2 GPU. Do not install or select Qualcomm Turnip as the default driver: Turnip is an Adreno driver. NovaHub must query the actual Android Vulkan and OpenGL ES capabilities at runtime.

The first graphics milestone is a stable Android surface with a conservative OpenGL ES/WineD3D path. DXVK should remain disabled until the Vulkan bridge, extensions, and driver behavior have been tested on this exact device. DirectX 12/VKD3D-Proton is a later milestone, not an initial promise.

## Implementation milestones

### M0 — Device capability probe
- Record Build.SUPPORTED_ABIS, model code, Android release, memory class, and free storage.
- Query Vulkan availability, physical-device name, API version, and extensions.
- Query OpenGL ES version and renderer.
- Show the results in NovaHub diagnostics.

### M1 — Runtime foundation
- Build and validate the Android ARM64 PRoot launcher.
- Produce a reproducible x86_64 glibc rootfs.
- Build/package a compatible Box64 integration and verify its loader/library paths.
- Install Wine and its dependencies into the rootfs.
- Keep component downloads disabled until immutable URLs, SHA-256 values, ABI checks, and license notices are available.

### M2 — First Windows GUI test
- Add a process supervisor that captures stdout/stderr, exit code, and termination state.
- Start a small 64-bit Windows GUI test app through PRoot + Box64 + Wine.
- Connect the process to an Android Surface and verify resize, touch/mouse input, audio, and clean exit.

### M3 — Game compatibility
- Add a tested OpenGL/Vulkan translation path for Mali-G57.
- Add DXVK only after Vulkan interop tests pass.
- Add per-game profiles, controller mapping, frame pacing, and diagnostics.
- Test each game separately; compatibility is never universal.

## Current status

This repository is still at **scaffold-only**. The source checkout artifact contains upstream source trees, not compiled Android runtime binaries. The current APK only inspects PE headers and does not execute Windows programs.

A successful APK build is not a runtime test. Do not label the emulator functional until M2 passes on a physical Galaxy A17 4G.
