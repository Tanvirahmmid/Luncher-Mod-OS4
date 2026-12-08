#!/system/bin/sh
MODDIR=${0%/*}
# --- Mods Center: warn in the root manager if module files are not mounted ---
[ -f "$MODDIR/kashi_mount_check.sh" ] && { . "$MODDIR/kashi_mount_check.sh"; kashi_boot_check; } &

until [ "$(getprop sys.boot_completed)" = 1 ]; do sleep 4; done
sleep 8

# POCO post-boot reconciliation (one-time migration cleanup)
if [ -f "$MODDIR/.poco_mode" ]; then
    HOME_PKG="com.miui.home"
    POCO_PKG="com.mi.android.globallauncher"
    if ! pm path "$HOME_PKG" >/dev/null 2>&1; then
        pm install-existing --user 0 "$HOME_PKG" >/dev/null 2>&1
        pm enable "$HOME_PKG" >/dev/null 2>&1
    fi
    if pm path "$HOME_PKG" >/dev/null 2>&1; then
        pm enable "$HOME_PKG" >/dev/null 2>&1
        if [ ! -f "$MODDIR/.poco_migrated" ]; then
            cur_home=$(pm path "$HOME_PKG" 2>/dev/null | head -n1 | sed 's/^package://')
            case "$cur_home" in
                /data/*)
                    if [ -f /product/priv-app/MiuiHome/MiuiHome.apk ]; then
                        pm uninstall-system-updates "$HOME_PKG" >/dev/null 2>&1
                    fi
                    ;;
            esac
            if pm path "$POCO_PKG" >/dev/null 2>&1; then
                pm uninstall-system-updates "$POCO_PKG" >/dev/null 2>&1
                pm disable-user --user 0 "$POCO_PKG" >/dev/null 2>&1
            fi
            cmd overlay disable android.miui.poco.launcher.res >/dev/null 2>&1
            cmd overlay enable android.miui.home.launcher.res >/dev/null 2>&1
            cmd overlay enable com.kashi.miuihome.overlay >/dev/null 2>&1
            cmd role add-role-holder --user 0 android.app.role.HOME "$HOME_PKG" >/dev/null 2>&1
            cmd package set-home-activity "$HOME_PKG/com.miui.home.launcher.Launcher" >/dev/null 2>&1
            touch "$MODDIR/.poco_migrated"
        fi
    fi
fi

# HyperLauncherExt: reinstall when missing or older than the module's copy
P=com.miui.home.kashi.ext
[ -f "$MODDIR/kashi_ext.apk" ] || exit 0
want=$(cat "$MODDIR/kashi_ext.ver" 2>/dev/null)
have=$(dumpsys package "$P" 2>/dev/null | grep -m1 'versionCode=' | sed 's/.*versionCode=\([0-9]*\).*/\1/')
if [ -z "$have" ] || { [ -n "$want" ] && [ "$have" -lt "$want" ]; }; then
    sz=$(stat -c %s "$MODDIR/kashi_ext.apk")
    cat "$MODDIR/kashi_ext.apk" | pm install -r -S "$sz" >/dev/null 2>&1
fi
