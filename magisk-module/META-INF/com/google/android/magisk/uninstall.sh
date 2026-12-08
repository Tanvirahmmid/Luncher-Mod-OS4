#!/system/bin/sh
MODDIR=${0%/*}

# Clear cached package scans so the stock launcher is picked up again on the next boot.
for f in /data/system/package_cache/*/*; do
    [ -e "$f" ] || continue
    case "$(basename "$f")" in
        *[Hh]ome*|*[Pp]oco*|*[Ll]auncher*|*globallauncher*|*kashi*)
            rm -rf "$f" 2>/dev/null
            ;;
    esac
done

# HyperLauncherExt is a normal app installed by the module: remove it with the module
pm uninstall com.miui.home.kashi.ext >/dev/null 2>&1

# Restore POCO Launcher cleanly if installed in POCO mode
if [ -f "$MODDIR/.poco_mode" ]; then
    mkdir -p /data/adb/service.d
    cat << 'EOF' > /data/adb/service.d/kashi_poco_restore.sh
#!/system/bin/sh
until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 3; done
sleep 6
POCO_PKG="com.mi.android.globallauncher"
pm install-existing --user 0 "$POCO_PKG" >/dev/null 2>&1
pm enable "$POCO_PKG" >/dev/null 2>&1
cmd overlay enable android.miui.poco.launcher.res >/dev/null 2>&1
if pm path "$POCO_PKG" >/dev/null 2>&1; then
    cmd role add-role-holder --user 0 android.app.role.HOME "$POCO_PKG" >/dev/null 2>&1
fi
rm -f /data/adb/service.d/kashi_poco_restore.sh
EOF
    chmod 0755 /data/adb/service.d/kashi_poco_restore.sh
fi
