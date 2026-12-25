# NovaHub Native Engine

## Current state

NovaHub currently contains:
- Kotlin/Compose Android application and app-private game import.
- Native C++/JNI PE header inspection for MZ/PE files.
- A runtime directory inspector and modular archive-import UI.
- Android NDK build targets for `arm64-v8a` and `x86_64`.

**This is not yet a working Windows compatibility runtime.** The current APK does not bundle Wine, Box64, FEX, DXVK, VKD3D-Proton, a Windows process supervisor, or a functioning Android display backend. The PE inspector only identifies executable metadata.

## Runtime layout contract

The expected app-private paths are recorded in [runtime/manifest.json](runtime/manifest.json):
- `runtime/wine/bin/wine`
- `runtime/box64/box64` or `runtime/fex/FEXInterpreter`
- `runtime/graphics/libnovahub_wine_surface.so`
- Optional graphics translation layers such as DXVK and VKD3D-Proton.

The manifest is deliberately marked `scaffold-only`. It does not contain fake binaries, placeholder downloads, or unverified checksums. Component downloads must remain disabled until each artifact has an immutable HTTPS URL, SHA-256, ABI verification, compatible dependency set, and license notice.

## Required engineering work

1. Select and pin Android/Bionic-compatible Wine/Proton builds and all dependent libraries.
2. Select a compatible translator path (Box64 and/or FEX) and verify its ABI and execution model on Android.
3. Implement an Android-native rendering/window path backed by the app's `Surface`/ `ANativeWindow`, plus input and audio bridges.
4. Implement safe, checksum-verified component installation with staging, validation, atomic activation, rollback, and free-space checks.
5. Implement process supervision, lifecycle handling, logs, exit codes, and clean termination.
6. Add device tests for supported SoCs/GPUs and real Windows applications before advertising game execution.

## Important Android constraint

Do not assume that copying a generic Linux executable into app-private storage makes it runnable. Android uses Bionic and app sandbox/SELinux rules; Linux/glibc builds and desktop display backends are not drop-in Android components. Native runtime assets must be built and tested for the target Android ABI and platform.

## Build

The Android APK build compiles the Kotlin app and the small JNI PE-inspection library. A successful APK build does not certify Wine/Box64/FEX integration or Windows game compatibility.
