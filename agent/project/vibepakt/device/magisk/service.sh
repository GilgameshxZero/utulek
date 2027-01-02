#!/system/bin/sh
MODDIR=${0%/*}
KLOG="$MODDIR/kclock.log"
SLOG="$MODDIR/screenshot_move.log"

wait_boot_completed() {
    while [ "$(getprop sys.boot_completed)" != "1" ]; do
        sleep 2
    done
}

# Mount the SD-backed Syncthing directories after user storage is unlocked,
# and keep them mounted if Android/vold remounts parent storage.
(
    setsid su --mount-master -c "exec $MODDIR/mount_watchdog.sh" \
        >>"$MODDIR/mount_watchdog.log" 2>&1 </dev/null &
) &

# Keep adbd over tcpip enabled after boot.
(
    wait_boot_completed
    setprop service.adb.tcp.port 5555
    setprop persist.adb.tcp.port 5555
    stop adbd
    start adbd
) &

# Marker touched by the notification hook to tell kclockd to refresh notifications.
touch /data/misc/kclock_notif_dirty 2>/dev/null
chmod 0666 /data/misc/kclock_notif_dirty 2>/dev/null

# Screen-off clock bridge and daemon.
(
    i=0
    while [ ! -d /sys/module/meink ] && [ "$i" -lt 60 ]; do
        sleep 1
        i=$((i + 1))
    done

    if ! grep -q ' kclock ' /proc/modules 2>/dev/null; then
        insmod "$MODDIR/kclock.ko" >>"$KLOG" 2>&1
    fi

    i=0
    while [ ! -e /dev/kclock ] && [ "$i" -lt 30 ]; do
        sleep 1
        i=$((i + 1))
    done
    chmod 0666 /dev/kclock 2>/dev/null

    p=$(pidof kclockd)
    [ -n "$p" ] && kill "$p" 2>/dev/null
    "$MODDIR/kclockd" >>"$KLOG" 2>&1 &
) &

# Side switch silent/DND override: keep camera hardware enabled and track
# the physical switch position for the system_server hook.
(
    [ -f /data/misc/sidesw_mode ] || echo 0 > /data/misc/sidesw_mode
    chmod 0666 /data/misc/sidesw_mode 2>/dev/null
    if ! grep -q ' sidesw ' /proc/modules 2>/dev/null; then
        insmod "$MODDIR/sidesw.ko" >>"$KLOG" 2>&1
    fi
    "$MODDIR/sidesw_handler.sh"
    pkill -f 'sidesw_handler[.]sh' 2>/dev/null
    exec /system/bin/inotifyd "$MODDIR/sidesw_handler.sh" \
        "/data/misc/sidesw_mode:wc" >>"$MODDIR/sidesw_helper.log" 2>&1
) &

# Clear stale camera sensor privacy when the side switch is in DND mode.
(
    wait_boot_completed
    m=$(cat /data/misc/sidesw_mode 2>/dev/null)
    if [ -n "$m" ] && [ "$m" != "0" ]; then
        cmd sensor_privacy reset 0 camera >/dev/null 2>&1
        cmd media.camera set-camera-mute 0 >/dev/null 2>&1
    fi
) &

# Re-enable Android light/deep idle after boot.
(
    wait_boot_completed

    i=0
    while [ "$i" -lt 30 ]; do
        cmd deviceidle enable all
        [ "$(cmd deviceidle enabled)" = "1" ] && exit 0
        sleep 2
        i=$((i + 1))
    done
) &

# Move new screenshots into main.syncthing/cosine.
(
    SRC="/storage/emulated/0/Pictures/Screenshots"

    while [ ! -d "$SRC" ]; do
        "$MODDIR/mount_poll" 3600
        rc=$?
        [ "$rc" = 2 ] && sleep 5
    done
    for f in "$SRC"/Screenshot_*; do
        [ -f "$f" ] || continue
        "$MODDIR/screenshot_handler.sh" w "$SRC" "${f##*/}"
    done

    pkill -f "$MODDIR/screenshot_handler.sh" 2>/dev/null
    exec /system/bin/inotifyd "$MODDIR/screenshot_handler.sh" "$SRC:nwm" >>"$SLOG" 2>&1
) &

# Keep Play Store from running in the background; allow use only while active.
# Wait for binder services to be responsive before changing policy.
(
    wait_boot_completed
    i=0
    while [ "$i" -lt 30 ]; do
        if /system/bin/cmd appops get --user 0 com.android.vending RUN_ANY_IN_BACKGROUND >/dev/null 2>&1 &&
           /system/bin/cmd netpolicy get restrict-background >/dev/null 2>&1; then
            break
        fi
        sleep 2
        i=$((i + 1))
    done
    {
        /system/bin/cmd netpolicy remove restrict-background-whitelist 10283
        /system/bin/cmd netpolicy add restrict-background-blacklist 10283
        /system/bin/cmd appops set --user 0 com.android.vending RUN_ANY_IN_BACKGROUND ignore
        /system/bin/cmd appops set --user 0 com.android.vending RUN_IN_BACKGROUND ignore
        /system/bin/cmd appops write-settings
    } >>"$MODDIR/playstore_tune.log" 2>&1
) &
