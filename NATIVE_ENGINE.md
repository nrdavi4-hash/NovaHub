# NovaHub Native Core (experimental)

This branch establishes native Android infrastructure and improves game-library import. It is not yet a standalone Windows PC emulator.

## Implemented in this branch
- Android NDK / CMake integration for `arm64-v8a` and `x86_64`.
- JNI bridge between Kotlin and C++.
- Native PE/COFF header inspection (MZ + PE signature, machine architecture and file size).
- `PeExecutableAnalyzer` invokes the native inspector when the shared library is available and retains its Kotlin parser as fallback.
- Importing an executable attempts a best-effort public Steam Store title lookup and automatically attaches the AppID and library cover when a confident title match is found. Offline imports continue normally without artwork.
- Runtime downloads now reject release-page URLs, non-HTTPS sources, untrusted redirect hosts and unsupported archive extensions; downloads are capped at 2 GiB. The current catalog contains release landing pages, so those entries intentionally request manual asset import rather than downloading HTML and treating it as a runtime package.

## Native Android viewport (new experimental milestone)
- Added an app-owned `SurfaceView` and JNI bridge to `ANativeWindow_fromSurface()`.
- The native renderer draws a diagnostic frame into the Android surface and releases the native window reference after each frame.
- Surface callbacks redraw only while the Android Surface is valid; the view reports surface lifecycle state to the UI.
- Added a diagnostic viewport screen accessible from the game session. It proves that NovaHub can own a native Android render target without Termux:X11.
- This is a rendering-surface proof of concept, not a game renderer: it does not display a Windows desktop or execute an EXE.

## What is still required for Termux-free Windows game execution
The native PE inspector is not a Windows compatibility runtime. A working standalone launcher still needs all of the following, built and tested for Android:
1. A legally redistributable ARM64 Android-compatible Wine/Proton runtime and its dependent libraries.
2. A compatible x86/x86_64 translation layer (Box64 and/or FEX) built for Android/Bionic, not a generic Linux desktop binary.
3. A graphics path and Vulkan driver integration compatible with the device GPU and Android's graphics stack.
4. An Android-native display/window backend (for example, an app-owned Surface/ANativeWindow integration) and audio/input bridges; Termux:X11 cannot simply be removed before this exists.
5. A versioned runtime manifest with immutable asset URLs, SHA-256 checksums, ABI checks, license notices, safe extraction, rollback and disk-space checks.
6. A real process supervisor that starts the runtime from app-private storage, handles signals/logs, and verifies process exit status.

The current app still has a Termux:X11-based session flow. This PR does not claim that Windows games launch without Termux, and it does not bundle Wine, Box64/FEX, DXVK, VKD3D-Proton or GPU drivers.

## Build
Install Android SDK, Android NDK and CMake 3.22.1 in Android Studio, then build the app with Gradle. The native library is packaged for `arm64-v8a` and `x86_64`.


## Current verification status
- Source changes are committed to a feature branch and submitted for review.
- No Android/Gradle build or device test has been run in this environment.
- The repository currently has no Gradle wrapper files, so a reproducible CI build is not yet configured.
- Do not advertise the native viewport as Wine/Box64/FEX support.
