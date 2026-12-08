#!/system/bin/sh
# HyperOS 4 Rust Launcher Mod - post-fs-data.sh
# Runs BEFORE module mounting and BEFORE zygote/system_server start.
MODDIR=${0%/*}

[ -f "$MODDIR/.poco_mode" ] || exit 0
[ -f "$MODDIR/system/product/priv-app/MiuiHome/MiuiHome.apk" ] || exit 0

TARGETS_FILE="$MODDIR/poco_targets.conf"

mod_sys_path() {
    case "$1" in
        /system/*) echo "$MODDIR$1" ;;
        *)         echo "$MODDIR/system$1" ;;
    esac
}

is_ksu_or_apatch() {
    [ "$KSU" = "true" ] || [ "$APATCH" = "true" ] && return 0
    [ -d /data/adb/magisk ] && return 1
    [ -f /data/adb/ksud ] || [ -f /data/adb/apd ]
}

run_resetprop() {
    if command -v resetprop >/dev/null 2>&1; then
        resetprop "$@"
    elif [ -x /data/adb/ksu/bin/resetprop ]; then
        /data/adb/ksu/bin/resetprop "$@"
    elif [ -x /data/adb/ap/bin/resetprop ]; then
        /data/adb/ap/bin/resetprop "$@"
    elif [ -x /data/adb/magisk/magisk ]; then
        /data/adb/magisk/magisk resetprop "$@"
    elif [ -x /sbin/resetprop ]; then
        /sbin/resetprop "$@"
    fi
}

whiteout_dir() {
    tgt=$(mod_sys_path "$1")
    parent=$(dirname "$tgt")
    mkdir -p "$parent"
    rm -rf "$tgt"
    if is_ksu_or_apatch; then
        mknod "$tgt" c 0 0 2>/dev/null || { mkdir -p "$tgt" && touch "$tgt/.replace"; }
    else
        mkdir -p "$tgt" && touch "$tgt/.replace"
    fi
}

whiteout_file() {
    tgt=$(mod_sys_path "$1")
    parent=$(dirname "$tgt")
    mkdir -p "$parent"
    rm -rf "$tgt"
    mknod "$tgt" c 0 0 2>/dev/null || { : > "$tgt" && chmod 000 "$tgt"; }
}

# 1. Flip ro.miui.product.home BEFORE zygote / system_server / OverlayManagerService start
run_resetprop -n ro.miui.product.home com.miui.home

# 2. Apply clean whiteouts for POCO Launcher & POCO overlay
if [ -f "$TARGETS_FILE" ]; then
    while IFS= read -r line; do
        [ -n "$line" ] || continue
        case "$line" in
            DIR:*)
                p="${line#DIR:}"
                whiteout_dir "$p"
                ;;
            MIUIHOME_DIR:*)
                rest="${line#MIUIHOME_DIR:}"
                p_dir="${rest%:*}"
                p_apk="${rest##*:}"
                [ -d "$p_dir/oat" ] && whiteout_dir "$p_dir/oat"
                [ -d "$p_dir/lib" ] && whiteout_dir "$p_dir/lib"
                if [ -n "$p_apk" ] && [ "$p_apk" != "MiuiHome.apk" ] && [ -f "$p_dir/$p_apk" ]; then
                    whiteout_file "$p_dir/$p_apk"
                fi
                ;;
            OVERLAY:*)
                p="${line#OVERLAY:}"
                whiteout_file "$p"
                ;;
        esac
    done < "$TARGETS_FILE"
fi
