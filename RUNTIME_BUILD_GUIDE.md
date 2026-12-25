# NovaHub runtime build scripts

These scripts create build inputs and attempt component builds. They do not automatically produce a working Windows emulator.

## Linux build host

Install git, cmake, ninja, make, clang, pkg-config, debootstrap, qemu-user-static, and an Android NDK.

1. `bash scripts/clone-runtime-sources.sh`
2. `ANDROID_NDK_HOME=/path/to/ndk bash runtime/build/build-box64.sh`
3. `ANDROID_NDK_HOME=/path/to/ndk bash runtime/build/build-proot.sh`
4. `bash scripts/create-x86_64-rootfs.sh`
5. `bash scripts/install-wine-rootfs.sh`
6. `bash scripts/validate-runtime.sh`

## Important limits

- Box64 build flags and upstream Android support can change; inspect configure output and ELF dependencies.
- PRoot may compile but Android ptrace restrictions/behavior can prevent it from working. Test on the target phone.
- Debian Wine packages may not match the launcher's expected layout or WoW64 configuration; validate before packaging.
- These scripts do not build the Android display server or Wine graphics bridge. The current OpenGL ES surface is not an X11/Wayland transport.
- Never copy host Linux binaries into Android assets. Validate ABI, dependencies, licenses, display, input, audio and real-device execution before release.
- Galaxy A17 4G uses Mali graphics; do not bundle Qualcomm Turnip as its driver.
