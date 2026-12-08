ui_print "
             __  ___        __
            /  |/  /__  ___/ /__
           / /|_/ / _ \/ _  (_-<
          /_/  /_/\___/\_,_/___/
            _____         __
           / ___/__ ___  / /____ ____
          / /__/ -_) _ \/ __/ -_) __/
          \___/\__/_//_/\__/\__/_/
"
ui_print "        HyperOS 4 Rust Launcher Mod by 🅺🅰🆂🅷🅸"
ui_print " "

LAUNCHER_PKG="com.miui.home"
POCO_PKG="com.mi.android.globallauncher"
OLD_MODULE_ID="miui_launcher_mod"          # dex-launcher mod; it replaces the same APK

# ------------------------------------------------------------------ HyperOS 4 detection
props_say_os4() {
    for p in ro.mi.os.version.name ro.mi.os.version.incremental ro.build.version.incremental ro.system.build.version.incremental; do
        case "$(getprop $p)" in OS4*|OS\ 4*|V4.*) return 0 ;; esac
    done
    code=$(getprop ro.mi.os.version.code)
    case "$code" in ''|*[!0-9]*) ;; *) [ "$code" -ge 4 ] && return 0 ;; esac
    return 1
}

rust_runtime_present() {
    spawner=""
    for d in /system_ext/bin /system/bin /system/system_ext/bin; do
        [ -e "$d/hyos_spawner" ] && spawner="$d/hyos_spawner"
    done
    [ -n "$spawner" ] || return 1
    for lib in libhyper_os_flutter.so libmisqlite3.so librust_maml_sdk.so libhyper_os_app_public.so \
               libhyper_os_ui_public.so libhyper_os_system_public.so; do
        found=0
        for d in /system_ext/lib64 /system/lib64 /system/system_ext/lib64; do
            [ -e "$d/$lib" ] && found=1
        done
        [ $found = 1 ] || return 1
    done
    return 0
}

volume_key() {
    timeout_s=${1:-15}
    start=$(date +%s)
    while :; do
        ev=$(timeout 1 getevent -lqc 1 2>/dev/null)
        case "$ev" in
            *KEY_VOLUMEUP*DOWN*) return 0 ;;
            *KEY_VOLUMEDOWN*DOWN*) return 1 ;;
        esac
        [ $(( $(date +%s) - start )) -ge "$timeout_s" ] && return 2
    done
}

check_hyperos4() {
    sdk=$(getprop ro.build.version.sdk)
    case "$sdk" in ''|*[!0-9]*) sdk=0 ;; esac
    if [ "$sdk" -lt 35 ]; then
        abort "! Android $(getprop ro.build.version.release) (SDK $sdk) is too old: HyperOS 4 is Android 15 or newer."
    fi
    if props_say_os4; then
        ui_print "- HyperOS 4 detected ($(getprop ro.mi.os.version.name))"
        return
    fi
    if rust_runtime_present; then
        ui_print "- HyperOS 4 launcher runtime found (props say: $(getprop ro.mi.os.version.name), common on ports)"
        return
    fi
    ui_print " "
    ui_print "! Could not confirm HyperOS 4:"
    ui_print "  version props: $(getprop ro.mi.os.version.name) / $(getprop ro.build.version.incremental)"
    ui_print "  HyperOS 4 launcher runtime (hyos_spawner, libhyper_os_*, libmisqlite3, librust_maml_sdk): not found"
    ui_print "  This launcher only runs on HyperOS 4. On other systems it will not start."
    ui_print " "
    ui_print "  Vol+ = install anyway      Vol- = cancel      (cancels in 20 s)"
    volume_key 20
    case $? in
        0) ui_print "- Installing anyway (your choice)" ;;
        *) abort "! Cancelled: HyperOS 4 not confirmed" ;;
    esac
}

# ------------------------------------------------------------------ helpers
remove_old_module() {
    if [ -d "/data/adb/modules/$OLD_MODULE_ID" ] || [ -d "/data/adb/modules_update/$OLD_MODULE_ID" ]; then
        ui_print "- Old launcher mod ($OLD_MODULE_ID) found: it is removed on reboot (both replace the same launcher)"
        touch "/data/adb/modules/$OLD_MODULE_ID/remove" 2>/dev/null
    fi
}

norm_path() {
    case "$1" in
        /mnt/vendor/mi_ext/product/*) echo "/product/${1#/mnt/vendor/mi_ext/product/}" ;;
        /mi_ext/product/*)            echo "/product/${1#/mi_ext/product/}" ;;
        /mi_ext/system_ext/*)         echo "/system_ext/${1#/mi_ext/system_ext/}" ;;
        /mi_ext/system/*)             echo "/system/${1#/mi_ext/system/}" ;;
        /system/product/*)            echo "/product/${1#/system/product/}" ;;
        /system/system_ext/*)         echo "/system_ext/${1#/system/system_ext/}" ;;
        *)                            echo "$1" ;;
    esac
}

module_path() {
    case "$1" in
        /system/*) echo "$MODPATH$1" ;;
        *)         echo "$MODPATH/system$1" ;;
    esac
}

kashi_pm_install() {
    _sz=$(stat -c %s "$1" 2>/dev/null)
    [ -n "$_sz" ] || return 1
    _o=$(cat "$1" | pm install -r -S "$_sz" 2>&1)
    echo "$_o"
    echo "$_o" | grep -q '^Success'
}

# ------------------------------------------------------------------ POCO detection & replacement
setup_poco_replacement() {
    TARGETS_FILE="$MODPATH/poco_targets.conf"
    : > "$TARGETS_FILE"

    add_target() {
        grep -qxF "$1" "$TARGETS_FILE" 2>/dev/null || echo "$1" >> "$TARGETS_FILE"
    }

    ui_print "- POCO Launcher detected — setting up clean POCO -> Xiaomi replacement..."

    # 1. Remove any Play Store / GetApps update in /data/app
    pm uninstall-system-updates "$POCO_PKG" >/dev/null 2>&1

    # 2. Check pm path (ignore /data/*)
    pm_poco=$(pm path "$POCO_PKG" 2>/dev/null | head -n1 | sed 's/^package://')
    case "$pm_poco" in
        /product/*|/system_ext/*|/system/*|/mi_ext/*)
            p_norm=$(norm_path "$pm_poco")
            p_dir=$(dirname "$p_norm")
            p_apk=$(basename "$p_norm")
            if [ "$(basename "$p_dir")" = "MiuiHome" ]; then
                add_target "MIUIHOME_DIR:$p_dir:$p_apk"
            else
                add_target "DIR:$p_dir"
            fi
            ;;
    esac

    # 3. Check dumpsys package (catches Hidden system packages when /data/app update lingered)
    for cp_line in $(dumpsys package "$POCO_PKG" 2>/dev/null | grep -E 'codePath=' | sed 's/.*codePath=//' | tr -d '\r'); do
        case "$cp_line" in
            /product/*|/system_ext/*|/system/*|/mi_ext/*)
                p_norm=$(norm_path "$cp_line")
                if [ -f "$cp_line" ]; then
                    p_dir=$(dirname "$p_norm")
                    p_apk=$(basename "$p_norm")
                else
                    p_dir="$p_norm"
                    p_apk=$(ls "$cp_line"/*.apk 2>/dev/null | head -n1)
                    [ -n "$p_apk" ] && p_apk=$(basename "$p_apk")
                fi
                if [ "$(basename "$p_dir")" = "MiuiHome" ]; then
                    add_target "MIUIHOME_DIR:$p_dir:${p_apk:-MiuiHome.apk}"
                else
                    add_target "DIR:$p_dir"
                fi
                ;;
        esac
    done

    # 4. Scan known POCO launcher directories across partitions
    for base in /product/priv-app /system_ext/priv-app /system/priv-app /product/app /system_ext/app /mi_ext/product/priv-app; do
        for name in PocoLauncher MIUIPocoLauncher MiuiGlobalHome PocoHome GlobalLauncher MIUIGlobalLauncher MiuiPocoHome; do
            if [ -d "$base/$name" ]; then
                add_target "DIR:$(norm_path "$base/$name")"
            fi
        done
    done

    # 5. Scan for POCO static launcher overlays
    for odir in /product/overlay /system_ext/overlay /system/overlay /mi_ext/product/overlay; do
        [ -d "$odir" ] || continue
        for oapk in "$odir"/*; do
            [ -f "$oapk" ] || continue
            case "$(basename "$oapk")" in
                *[Pp]oco*[Ll]auncher*|[Mm]iui[Pp]oco[Ll]auncher*|*[Gg]lobal[Ll]auncher*[Oo]verlay*)
                    add_target "OVERLAY:$(norm_path "$oapk")"
                    ;;
            esac
        done
    done

    if [ -s "$TARGETS_FILE" ]; then
        ui_print "- POCO targets to replace on boot:"
        while IFS= read -r line; do
            ui_print "  * $line"
        done < "$TARGETS_FILE"
    fi

    # 6. Keep native ROM MiuiHomeLauncherResOverlay.apk if present; else install minimal fallback
    stock_home_overlay=""
    for cand in \
        /product/overlay/MiuiHomeLauncherResOverlay.apk \
        /system_ext/overlay/MiuiHomeLauncherResOverlay.apk \
        /mi_ext/product/overlay/MiuiHomeLauncherResOverlay.apk; do
        if [ -f "$cand" ]; then
            stock_home_overlay="$cand"
            break
        fi
    done

    if [ -n "$stock_home_overlay" ]; then
        ui_print "- Native Xiaomi overlay found ($stock_home_overlay) — activating via ro.miui.product.home"
    elif [ -f "$MODPATH/files/KashiMiuiHomeOverlay.apk" ]; then
        ui_print "- Installing fallback KashiMiuiHomeOverlay.apk"
        mkdir -p "$MODPATH/system/product/overlay"
        cp -f "$MODPATH/files/KashiMiuiHomeOverlay.apk" "$MODPATH/system/product/overlay/KashiMiuiHomeOverlay.apk"
    fi

    echo "1" > "$MODPATH/.poco_mode"
}

install_launcher() {
    is_poco=0
    if pm path "$POCO_PKG" >/dev/null 2>&1; then
        is_poco=1
    elif [ "$(getprop ro.miui.product.home)" = "$POCO_PKG" ]; then
        is_poco=1
    elif [ "$(getprop ro.product.brand)" = "POCO" ] && ! pm path "$LAUNCHER_PKG" >/dev/null 2>&1; then
        is_poco=1
    fi

    if [ "$is_poco" = "1" ]; then
        setup_poco_replacement
        app_path="/product/priv-app/MiuiHome/MiuiHome.apk"
    else
        ui_print "- Locating the system launcher..."
        pm uninstall-system-updates "$LAUNCHER_PKG" >/dev/null 2>&1
        app_path=$(pm path "$LAUNCHER_PKG" 2>/dev/null | head -n1 | sed 's/^package://')
        case "$app_path" in
            /data/*|"")
                ui_print "- System copy not reported, using the HyperOS 4 location"
                app_path="/product/priv-app/MiuiHome/MiuiHome.apk" ;;
            *)
                app_path=$(norm_path "$app_path") ;;
        esac
    fi

    ui_print "  $app_path"
    target=$(module_path "$app_path")
    rm -rf "$MODPATH/system/product/priv-app/MiuiHome"
    mkdir -p "$(dirname "$target")"
    ui_print "- Copying the patched launcher (8.01.03.330)..."
    cp -f "$MODPATH/files/MiuiHome.apk" "$target"
    is_valid "$target" || abort "! Copying the launcher failed"

    # Direct update only on non-POCO devices where com.miui.home is already a system app
    # (on POCO, pm install would install com.miui.home into /data/app as a non-privileged user app)
    if [ "$is_poco" = "0" ]; then
        if kashi_pm_install "$MODPATH/files/MiuiHome.apk" >/dev/null 2>&1; then
            ui_print "- Launcher also updated directly"
        fi
    fi
}

install_ext() {
    ext_pkg="com.miui.home.kashi.ext"
    apk="$MODPATH/files/HyperLauncherExt.apk"
    is_valid "$apk" || abort "! HyperLauncherExt.apk missing in the zip"
    ui_print "- Installing HyperLauncherExt (settings app)..."
    out=$(kashi_pm_install "$apk")
    if ! echo "$out" | grep -q '^Success'; then
        case "$out" in
            *UPDATE_INCOMPATIBLE*|*SIGNATURE*|*VERSION_DOWNGRADE*|*DUPLICATE*|*INCONSISTENT*)
                ui_print "  replacing the installed copy (other signature or newer version)"
                pm uninstall-system-updates "$ext_pkg" >/dev/null 2>&1
                pm uninstall "$ext_pkg" >/dev/null 2>&1
                out=$(kashi_pm_install "$apk") ;;
        esac
    fi
    if echo "$out" | grep -q '^Success'; then
        ui_print "  installed"
    else
        ui_print "  ! direct install failed: $(echo "$out" | tail -n1)"
        ui_print "  ! it is retried after the reboot, or install files/HyperLauncherExt.apk from the zip by hand"
    fi
    cp -f "$apk" "$MODPATH/kashi_ext.apk"
    for f in post-fs-data.sh service.sh uninstall.sh kashi_mount_check.sh; do
        unzip -qjo "$ZIPFILE" "META-INF/com/google/android/magisk/$f" -d "$MODPATH" >/dev/null 2>&1
    done
    ver=$(dumpsys package "$ext_pkg" 2>/dev/null | grep -m1 'versionCode=' | sed 's/.*versionCode=\([0-9]*\).*/\1/')
    [ -n "$ver" ] && echo "$ver" > "$MODPATH/kashi_ext.ver"
    chmod 0755 "$MODPATH/post-fs-data.sh" "$MODPATH/service.sh" "$MODPATH/uninstall.sh" 2>/dev/null
}

clean_environment() {
    ui_print "- Cleaning launcher & POCO package cache..."
    for f in /data/system/package_cache/*/*; do
        [ -e "$f" ] || continue
        case "$(basename "$f")" in
            *[Hh]ome*|*[Pp]oco*|*[Ll]auncher*|*globallauncher*|*kashi*)
                rm -rf "$f" 2>/dev/null
                ;;
        esac
    done
    ui_print "- Fixing contexts..."
    set_context /system "$MODPATH/system"
    rm -rf "$MODPATH/files"
    rm -f "$MODPATH/customize.sh"
}

package_extract_dir files "$MODPATH/files"
package_extract_dir system "$MODPATH/system"

check_hyperos4
ui_print "
    ------------------------------------------
                       READ!
      Signature verification must be disabled
      on stock ROMs (including POCO), otherwise
      the launcher will not load.
    ------------------------------------------
"
remove_old_module
install_launcher
install_ext
clean_environment
ui_print " "
ui_print "- Done. Reboot, then open the HyperLauncherExt app to configure the launcher (grant root when asked)."

# --- Mods Center: KernelSU/APatch mount metamodule check ---
[ -f "$MODPATH/kashi_mount_check.sh" ] || unzip -qjo "$ZIPFILE" "META-INF/com/google/android/magisk/kashi_mount_check.sh" -d "$MODPATH" >/dev/null 2>&1
[ -f "$MODPATH/service.sh" ] || unzip -qjo "$ZIPFILE" "META-INF/com/google/android/magisk/service.sh" -d "$MODPATH" >/dev/null 2>&1
chmod 0755 "$MODPATH/service.sh" 2>/dev/null
[ -f "$MODPATH/kashi_mount_check.sh" ] && . "$MODPATH/kashi_mount_check.sh" && kashi_install_check
