# Luncher-Mod-OS4 — Release `QP1.0.9`

> **HyperOS 4 Rust/Flutter Launcher Mod & Monet `Launcher Setting` App**
>
> Maintained by **ELECTRO** ([@Tanvirahmmid](https://github.com/Tanvirahmmid)) · Base mod by **🅺🅰🆂🅷🅸** ([@kakashi1v1](https://t.me/kakashi1v1)) · Dock, Glass & `SFAnimation` hooks from **HyperChanger** ([ColdP](https://github.com/ColdP/HyperChanger))

---

## Highlights in `QP1.0.9`

### Monet UI/UX Redesign (`Launcher Setting`)
- **Renamed** `HyperLauncherExt` → **Launcher Setting** with a redesigned adaptive app icon (including monochrome themed-icon support).
- **Dynamic Monet System Colors**: Automatically adapts to your Android 12+ wallpaper palette (`system_neutral*` / `system_accent*`) in both Light and Dark mode.
- **Modern Material 3 Controls**: `22 dp` rounded cards, collapsible/expandable section headers (expanded by default), redesigned Material 3 pill switches, and pill sliders with touch-slop scroll protection.
- **Organized Navigation**: Split into clean category pages with Monet squircle badges — **Dock**, **Home screen**, **Icons**, **Recents**, **Animations**, and **Performance**.
- **Clean About & Credits**: Streamlined About section (`Luncher-Mod-OS4`, `ELECTRO`, GitHub repo link) and Credits (`🅺🅰🆂🅷🅸` & `HyperChanger`).

### Animations (`libgui.so` `SFAnimation` + 3D Tilt)
- Ported HyperChanger's native `libgui.so` `SurfaceComposerClient::Transaction::startSFAnimation` & `setSurfaceRotation` hook into `libkashidock.so` (`arm64_hook.c` + `home_launch_tilt.cpp`).
- **iOS & Custom Presets**: Includes **iOS 26 Fast & Dynamic**, **iOS Dynamic Spring**, **iOS Soft Jelly**, **Snappy**, **Silky**, and **System default**.
- **Active Preset Tracking & Save Custom Preset**: Displays the active preset name (or `Custom` when tweaked) and lets you save/reuse your own named presets.
- **Bounciness & Speed Sliders**: Direct `0%–100%` Bounciness and `50%–200%` Animation speed controls.
- **Live Curve Preview**: Always-accessible **Spring curve preview** reflecting your current spring, bounce, speed, 3D tilt, and corner scale settings.
- **Top-Edge Anti-Clipping**: Smooth `top_clear` fade prevents 3D tilt from pulling app windows below the top bezel on open.

### Icons & Home Screen
- **Icon Shape Masking**: Choose **System**, **Circle**, **Squircle**, **Rounded square**, **Teardrop**, or **Hexagon**.
- **Per-App Icons**: Searchable app & icon-pack pickers (showing effective applied icons, loaded asynchronously) plus custom image file support.
- **App Vault Default**: `-1 screen` now defaults to **App Vault** out of the box so widgets work immediately after flashing.
- **Recents Cleanup**: Removed non-working `Hide app titles` option on `8.01.02.9258`.

---

## Install

1. Download `HyperOS4_RustLauncherMod_custom.zip` from the release assets.
2. Flash it in **Magisk / KernelSU / APatch** and **reboot**.
3. Open **Launcher Setting**, grant root if prompted, customize your settings, and tap the **Restart launcher** button at the top-right.
