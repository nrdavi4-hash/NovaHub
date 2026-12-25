# NovaHub Native Core (experimental)

This module is the first step toward a self-contained Android launcher.

## Included
- Android NDK / CMake build integration.
- JNI bridge between Kotlin and C++.
- Native PE/COFF header inspection (MZ + PE signature, machine architecture and file size).
- A Kotlin facade that safely reports whether the native library loaded and allows the existing Kotlin analyzer to remain a fallback.

## Important runtime status
This commit does **not** bundle or install Wine, Box64, FEX, DXVK, VKD3D-Proton or a graphics driver. The native status deliberately reports
`windowsRuntimeInstalled=false`. A Windows game cannot be launched just because its PE header was recognized.

The next stage must add a verified runtime distribution/bootstrapper, checksum and ABI validation, license notices, extraction into app-private storage, and a real process/graphics launch backend. Runtime packages must come from trusted upstream release sources and must not be downloaded from arbitrary URLs.

## Build
Android Studio / Gradle must have Android NDK and CMake 3.22.1 installed. The APK currently targets `arm64-v8a` and `x86_64`.
