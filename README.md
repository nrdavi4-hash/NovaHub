# NovaHub — Windows game runtime for Android (experimental)

NovaHub is an Android application built with Kotlin, Jetpack Compose, Android NDK and CMake. It currently provides a game library, Windows PE metadata inspection, app-private executable import, runtime component management scaffolding and device diagnostics.

> **Execution status:** experimental scaffold. The current APK does not yet include a complete Wine/Proton + Box64/FEX + Android graphics/audio/input runtime. Importing an `.exe` only stores and inspects the file; it does not mean the game can run.

## Current functionality

- Import Windows `.exe` files through Android's Storage Access Framework.
- Inspect PE headers and identify common executable architectures.
- Store imported games in app-private storage.
- Manage/import runtime component archives with extraction protections.
- Inspect whether expected runtime files are present.
- Build JNI native code for `arm64-v8a` and `x86_64`.
- Provide game-library, controller, performance and device UI modules.

## Runtime integration status

The expected directory contract and dependency status are in [runtime/manifest.json](runtime/manifest.json). The manifest is intentionally marked `scaffold-only`: it does not invent release assets or checksums.

Still required before direct Windows execution:
1. Wine/Proton compiled and packaged for Android/Bionic, including its complete dependency set.
2. A tested Android-compatible Box64 and/or FEX execution path.
3. Android-native graphics/window integration using the app's Surface/ANativeWindow, plus audio and input bridges.
4. Safe, checksum-verified runtime installation and update/rollback.
5. A process supervisor and device-level compatibility testing.

Generic desktop Linux binaries are not interchangeable with Android/Bionic binaries. A successful Gradle build only proves that the Android application compiles.

## Build

Requirements: JDK 17, Android SDK 35, Android NDK and CMake 3.22.1.

```bash
gradle --no-daemon :app:assembleDebug
```

The GitHub Actions workflow builds the debug APK and publishes it as an Actions artifact.

## Project structure

```text
app/src/main/java/com/novahub/emulator/
  core/       PE inspection, runtime and component managers
  data/       game library repository
  ui/         Jetpack Compose screens
app/src/main/cpp/
  JNI bridge and native PE inspector
runtime/
  runtime manifest and integration contract
```

## Third-party project references

- [Wine](https://www.winehq.org/)
- [Box64](https://github.com/ptitSeb/box64)
- [FEX-Emu](https://github.com/FEX-Emu/FEX)
- [DXVK](https://github.com/doitsujin/dxvk)
- [VKD3D-Proton](https://github.com/HansKristian-Work/vkd3d-proton)

All third-party components must retain their upstream licenses and notices. NovaHub does not redistribute these runtime binaries at this stage.
