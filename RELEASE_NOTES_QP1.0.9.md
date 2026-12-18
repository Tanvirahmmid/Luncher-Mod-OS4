# Luncher-Mod-OS4 (`QP1.0.9`)

A modded **HyperOS 4 Rust/Flutter system launcher** (`com.miui.home`) paired with **Launcher Setting** — a Material You / Monet settings app for customizing your launcher live. Delivered as a Magisk / KernelSU / APatch module.

---

## Features

### Monet Launcher Setting App
- **Material You / Monet UI**: Dynamically adapts to your system wallpaper colors in Light & Dark mode, with collapsible sections and smooth Material 3 switches & sliders.
- **Organized Pages**: Cleanly grouped into **Dock**, **Home screen**, **Icons**, **Recents**, **Animations**, and **Performance**.

### Animations
- **Custom App Open & Close Physics**: Hardware-accelerated 120 Hz spring curves via `libgui.so` (`SFAnimation` + 3D perspective tilt).
- **Built-in Presets**: **iOS 26 Fast & Dynamic**, **iOS Dynamic Spring**, **iOS Soft Jelly**, **Snappy**, **Silky**, and **System default**.
- **Custom Presets & Live Preview**: Save your own named presets, view the active preset, and preview the spring curve, bounciness, speed, 3D tilt, and corner scale live.
- **Fine-Grained Controls**: Bounciness (`0%–100%`), Animation speed (`50%–200%`), damping, response time, velocity boost, max duration, 3D tilt angle & curve power, and corner radius scale.

### Dock & Soft Glass
- **Native Dock Background**: System default, Soft glass, or Advanced material with customizable corner radius, horizontal margin, height, and dock icon vertical offset.
- **Search Capsule Spacing**: Adjust space above and below the search capsule and page dots.
- **Full Soft Glass Tuning**: Independent tuning for **Home screen** and **Dock** (blur, luminance, saturation, brightness, opacity, refraction, thickness, edge, highlight, darken) with JSON preset export/import.

### Icons
- **Icon Packs**: Apply any installed ADW / Nova icon pack through the theme engine.
- **Icon Shapes**: Mask icons into **System**, **Circle**, **Squircle**, **Rounded square**, **Teardrop**, or **Hexagon**.
- **Per-App Icons**: Searchable picker to set custom icons per app from any installed icon pack or an image file.
- **Extra Size & Highlight**: Enlarge icons beyond the stock slider limit and enable HyperOS icon highlight on third-party icons.

### Home Screen, Search & Widgets
- **-1 Screen**: Choose **App Vault** (default), **Google Discover**, or **Stock (ROM)** on any ROM.
- **Custom Search & Voice App**: Redirect the search bar, mic icon, pull-down, and swipe-up gestures to your preferred search/AI app.
- **Widgets & Apps**: Free widget resizing down to 1×1, MIUI / Global App Vault widget picker selection, hide any app, APK sharing from long-press menu, and home layout backup/restore.

### Recents & Performance
- **Recents**: Background blur strength (`0%–300%`), hide clear-all button, hide status bar, and custom card corner radius.
- **Performance**: Unlock full high-end animations on every device and toggle app drawer blur.

---

## Install

1. Download `HyperOS4_RustLauncherMod_custom.zip` from the release assets.
2. Flash it in **Magisk / KernelSU / APatch** and **reboot**.
3. Open **Launcher Setting**, grant root if prompted, customize your settings, and tap **Restart launcher** at the top-right.

---

## Credits

- **ELECTRO** ([@Tanvirahmmid](https://github.com/Tanvirahmmid))
- **🅺🅰🆂🅷🅸** ([@kakashi1v1](https://t.me/kakashi1v1))
- **HyperChanger** by **ColdP** ([GitHub](https://github.com/ColdP/HyperChanger))
- **Dynamic Installer** by **@BlassGO**
