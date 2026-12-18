# CTH KernelSU Manager

Companion/guide Android app for the sunstone KernelSU kernel build
(Redmi Note 12 5G, HyperOS OS2.0.6.0.UMQTWXM, Android 14, kernel 5.4.289-qgki, KernelSU v0.9.5 non-GKI).

**Developer:** MEHEBUB HASAN SHIMUL · **CYBER TEAM HELP** · v1.0.0
Package: `com.cyberteamhelp.kernelsumanager` (Kotlin WebView, BN UI)

## Features
- Root / KernelSU status check (fixed read-only `su -c id`, only on tap)
- Device / kernel info (model, codename, Android, kernel, verified boot, bootloader lock state)
- Kernel artifact download guide (GitHub Actions) + official KernelSU Manager link
- Stock boot.img backup checklist (saved)
- Repack guide + copyable commands
- Fastboot boot-test steps, flash + rollback commands (copy only)
- Module list if rooted (read-only)
- Settings: theme accent, native GitHub-release update check, developer section

## Safety
This app **never flashes anything** and never writes any partition.
Flashing is done manually via fastboot, after a `fastboot boot` test,
with stock boot.img kept for rollback. Do not flash dtbo/vendor_boot/vbmeta.
The built kernel is NOT boot-tested; HyperOS WiFi/camera/fingerprint may break.

## Build
GitHub Actions: paste `docs/github-actions-build.yml` into
`.github/workflows/build.yml` (auto-tag from versionName), then push.
APK: https://github.com/mehebubhasanshimul/cth-sunstone-kernelsu/releases/latest/download/app-debug.apk
