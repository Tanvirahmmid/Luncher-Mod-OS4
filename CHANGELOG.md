# Changelog

## v1.5

2026-12-08

- Based on Xiaomi's new HyperOS 4 Rust launcher `RELEASE-8.01.03.330-261102-11241730-R` (`801030330`); all v1.4 features carried over
- Includes HyperLauncherExt 4.4
- Full POCO Launcher (`com.mi.android.globallauncher`) -> Xiaomi System Launcher (`com.miui.home`) replacement support built-in:
  - Early-boot `post-fs-data.sh` flips `ro.miui.product.home=com.miui.home` before `zygote`/`OverlayManagerService` start and cleanly whiteouts POCO Launcher dirs (`oat`/`lib` safe) and POCO overlays
  - Detects POCO Launcher even when Play Store / GetApps `/data/app` updates exist
  - Uses native ROM `MiuiHomeLauncherResOverlay.apk` when present, with minimal fallback `KashiMiuiHomeOverlay.apk` when missing
  - Partition-matched `privapp-permissions` for `8.01.03.330` across `/product`, `/system_ext`, and `/system`
  - Post-boot `service.sh` reconciliation for `android.app.role.HOME`, default home activity, and clean rollback on uninstall

## v1.4

2026-11-15

- Based on Xiaomi's new launcher 8.01.02.9258 (was 9248); every v1.3 change is carried over
- Any widget can be placed on the App Vault -1 screen: every widget size and widget stacks (before, only MIUI widgets
  in some sizes were accepted)
- Recents: hide the status bar, hide the app titles above the cards, custom card corner radius (1-60 dp)
- App drawer blur has its own switch (on by default); "Full animations" no longer decides it
- The launcher's "swipe from a corner for the assistant" switch (fullscreen gesture settings), normally KDDI only, is
  unlocked on every phone
- HyperLauncherExt 3.9: settings for all of the above; Home screen backup (export / import the home screen setup,
  root); a warning with a download link when the Google app is not a privileged system app or not the default
  assistant
- Recents fixes: "Hide the status bar" now really hides it (the launcher's own portrait check turned it back on at
  once); "Hide app titles" hides only the app name and keeps the icon, also after the opening animation; the custom
  corner radius is used from the start of the opening animation, and values of 30 dp and below work in the stack
  layout
- HyperLauncherExt: the top bar blur fades in gradually instead of a blurred strip
- Module: HyperLauncherExt is now installed as a normal app (direct install) instead of a mounted system app. That
  fixes it not showing up, showing up as an icon-less stub, or closing right after opening on some root setups.
  It is reinstalled at boot if it goes missing, and removed together with the module. It needs root now (as a system
  app, for ROM builders, it still works without root)

## v1.3

2026-11-13

- Based on Xiaomi's new launcher 8.01.02.9248 (was 9239); every v1.2 change is carried over
- Widgets can be added to the home screen while Google Discover is the -1 screen: "Add widget" opens the launcher's
  own (Android) widget picker then, since App Vault's picker needs the App Vault connection that Google Discover
  replaces. With App Vault or the ROM default as -1 screen nothing changes

## v1.2

2026-11-13

- App drawer search no longer closes the launcher when a number is typed (seen on some CN ROMs). A stock search
  result widget raised a GetX error for number queries and the launcher's crash guard restarted it after a few errors;
  the error is now ignored and the result is shown normally
- Swipe up on the home screen opens the picked search app only when the launcher's own swipe-up setting is "Search"
  (it opened search even with "None" selected)
- HyperLauncherExt works without root when it is built into a ROM as a system app with WRITE_SECURE_SETTINGS (it
  asked for root because it only checked the "modify system settings" permission). When saving still fails, the
  welcome screen shows the exact error so ROM builders can see what is missing
- Icon packs without root: Android 16 runs privileged apps as `priv_app_36` (versioned domain); HyperLauncherExt
  now accepts it and names the exact domain the ROM's SELinux rules must allow (rules for plain `priv_app` don't
  cover `priv_app_36`, see the README)
- HyperLauncherExt 3.8.5

## v1.1

- Dock background is now off by default; turn it on in HyperLauncherExt (Dock)
- Search app list has a "Launcher default" entry that keeps the launcher's own search bar behaviour
- With Google as the search app, the search bar, pull-down and swipe-up search open Google directly from the launcher
  (no helper screen, no delay); other apps open through HyperLauncherExt without the 5-6 second delay
- No black bars at the screen edges when the search bar opens an app
- "Share" is back in the app icon long-press menu and shares the app's APK through the system share sheet
- Swipe-down and swipe-up search open the picked search app, also on CN ROMs without the Xiaomi search app (the
  swipe-up gesture settings list "Search" when a search app is picked)
- New "-1 screen" choice in HyperLauncherExt: ROM default, App Vault or Google Discover (needs the Google app), on
  every ROM including CN (Google Discover works on CN ROMs too)
- The capsule search bar is the default on first boot on every ROM
- Root detection works with more root managers (su outside PATH, KernelSU / APatch locations)
- Icon packs: when the theme folder isn't writable without root, the row now says why (SELinux domain, folder
  permissions or missing rules)
- Recents: the Stack layout can be chosen on every device (it was limited to high-end devices)
- Three-layer blur (recents, app open/close) on every device while "Full animations" is on in HyperLauncherExt
- HyperLauncherExt is signed with v1 + v2 + v3 signatures: fixes "INSTALL_PARSE_FAILED_UNEXPECTED_EXCEPTION ...
  ArrayList cannot be cast to Certificate[]" when installing it by hand on some ROMs / signature-bypass setups
- Module: removes a separately installed copy of HyperLauncherExt (installed by hand or signed with another key) that
  made the system copy fail with a signature mismatch; its data is kept
- Module: genuine HyperOS 3 no longer passes the HyperOS 4 runtime check (it now also needs libmisqlite3 and
  librust_maml_sdk, which only HyperOS 4 has)
- HyperLauncherExt: new "HyperOS hidden apps" row in Home screen: opens HyperOS's own app hiding (Security app; hidden
  apps open with a pinch-out on the home screen); hidden on ROMs without that screen
- HyperLauncherExt 3.8.3

## v1.0

First public release, for the HyperOS 4 launcher 8.01.02.9239.

- Native Dock with system / soft glass / advanced materials, radius, margin, height and icon offset
- Spacing controls for the search capsule (space below and above)
- Soft glass tuning for the home screen and the dock, with presets
- The search capsule, mic icon, pull-down search and swipe-up search open the chosen search app; Circle to Search on
  every region
- Hide any app, free widget resizing, paid widgets, App Vault choice
- Larger icons, icon highlight on all icons, themed icons on every ROM, icon packs
- Recents blur strength, hide clear-all, full animations on every device
- HyperLauncherExt settings app in 13 languages; works without root as a system app
- Icon packs without root on ROMs that allow writing the theme folder (see "For ROM builders")
- Module: HyperOS 4 check that also recognises ports, privapp allowlists, removes the old dex-launcher mod
