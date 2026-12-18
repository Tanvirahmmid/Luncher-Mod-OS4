<div align="center">

# Luncher-Mod-OS4

**Modernized HyperOS 4 Rust/Flutter Launcher Mod & Monet Settings App (`Launcher Setting`)**

[![Platform](https://img.shields.io/badge/HyperOS-4%20(Android%2015%2F16)-3B82F6?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Tanvirahmmid/Luncher-Mod-OS4)
[![Root](https://img.shields.io/badge/Magisk%20%7C%20KernelSU%20%7C%20APatch-Module-10B981?style=for-the-badge)](https://github.com/Tanvirahmmid/Luncher-Mod-OS4)
[![License](https://img.shields.io/badge/License-AGPL--3.0-F59E0B?style=for-the-badge)](LICENSE)

Modified & maintained by **ELECTRO** ([@Tanvirahmmid](https://github.com/Tanvirahmmid)) · Based on **HyperOS 4 Rust Launcher Mod** by **🅺🅰🆂🅷🅸** & **HyperChanger** by **ColdP**

</div>

---

## Overview

**Luncher-Mod-OS4** is an enhanced Magisk / KernelSU / APatch module for the HyperOS 4 Rust/Flutter system launcher (`com.miui.home`, base `8.01.02.9258`), paired with **Launcher Setting** — a redesigned Material You / Monet settings app with live launcher configuration, native `libgui.so` spring animations, per-app icon overrides, and icon shape masking.

> **How it works:** HyperOS 4's launcher renders its UI with compiled Dart AOT (`libapp.so`) and native Rust (`libapp_launcher.so`). Binary patches in `libapp.so` read live values from a shared data page maintained by `libkashidock.so`, while `home_launch_tilt.cpp` hooks `libgui.so` (`SurfaceComposerClient::Transaction::startSFAnimation` & `setSurfaceRotation`) for 120 Hz hardware-accelerated spring curves and 3D tilt.

---

## What's New in This Fork

| Area | Improvements |
|---|---|
| **Monet UI/UX (`Launcher Setting`)** | Dynamic Android 12+ Monet wallpaper colors (`system_neutral*` / `system_accent*`), 22 dp rounded cards, Material 3 switches & pill sliders with touch-slop scroll protection, and Monet category badges |
| **Organized Navigation** | Clean main hub split into dedicated pages: **Dock**, **Home screen**, **Icons**, **Recents**, **Animations**, and **Performance** |
| **Animations (`libgui.so` Hook)** | Ported HyperChanger's `SFAnimation` + 3D perspective tilt hook into `libkashidock.so`, with **iOS 26 Fast & Dynamic**, **iOS Dynamic Spring**, **iOS Soft Jelly**, **Snappy**, and **Silky** presets, live spring curve preview, **Bounciness**, **Animation speed**, and top-edge anti-clipping fade |
| **Icons & Shapes** | Added **Icon shape** masking (**System**, **Circle**, **Squircle**, **Rounded square**, **Teardrop**, **Hexagon**) and **Per-app icons** (searchable app & pack icon pickers, custom image files, effective-icon preview) |
| **Windows Build & Magisk Fixes** | NDK + `build-tools` Windows build compatibility, Unix LF installer scripts, `pm uninstall-system-updates` handling, and post-`zipalign` `KASHICFG` offset sync |

---

## Core Features

<details>
<summary><b>Dock, Soft Glass, Home Screen, Widgets, Recents & Performance</b></summary>

- **Dock**: Native dock background (System default / Soft glass / Advanced material), corner radius, horizontal margin, height, dock icon vertical offset, and search-capsule spacing.
- **Soft glass**: Independent home-screen and dock tuning (blur, luminance, saturation, brightness, opacity, refraction, thickness, edge, highlight/darken) with JSON preset export/import.
- **Home screen & Search**: Hide any app, Share APK from long-press menu, custom search app & voice search, free widget resizing (down to 1×1), MIUI/Global App Vault picker, `-1` screen selector (Stock / App Vault / Google Discover), and home layout backup/restore.
- **Recents & Performance**: Recents background blur strength, hide clear-all / status bar / app titles, custom card corner radius, full animations on every device, and app drawer blur.

</details>

---

## Repository Layout

| Path | Description |
|---|---|
| `HyperLauncherExt/` | Source code of **Launcher Setting** (`com.miui.home.kashi.ext`), plain Android Views + Monet UI (`./build.sh`) |
| `launcher-patches/` | Native helper (`kashidock.c`, `arm64_hook.c`, `home_launch_tilt.cpp`) compiled into `libkashidock.so` |
| `magisk-module/` | Magisk / KernelSU / APatch installer scripts, overlay, and priv-app permission allowlists |

---

## Building from Source

### 1. Build `Launcher Setting` (`HyperLauncherExt.apk`)
```bash
ANDROID_JAR=/path/to/android-35/android.jar ./HyperLauncherExt/build.sh
```

### 2. Build `libkashidock.so` (`arm64-v8a`, 16 KB page aligned)
```bash
CC=$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android35-clang ./launcher-patches/helper/build.sh
```

### 3. Package the Module
Place the patched `MiuiHome.apk` (with `libkashidock.so` and synced `KASHICFG` `libapp_off`) and `HyperLauncherExt.apk` inside `magisk-module/files/`, then zip the **contents** of `magisk-module/`.

---

## Credits & Attribution

- **ELECTRO** ([@Tanvirahmmid](https://github.com/Tanvirahmmid)) — Fork maintainer, Monet UI/UX redesign, **Launcher Setting** rebrand, organized pages, icon shape & per-app icons, and native `libgui.so` animation integration
- **🅺🅰🆂🅷🅸** ([@kakashi1v1](https://t.me/kakashi1v1)) — Original [HyperOS-Rust-Launcher-Mod](https://gitlab.com/mods-center/HyperOS-Rust-Launcher-Mod) author & binary patches
- **ColdP (btm_m)** — [HyperChanger](https://github.com/ColdP/HyperChanger) (AGPL-3.0): reference and native implementation for Dock, Soft Glass, and `SFAnimation` / 3D tilt hooks
- **@BlassGO** — Dynamic Installer framework

See [NOTICE.md](NOTICE.md) and [LICENSE](LICENSE) for full licensing details.
