#!/system/bin/sh
# Mounts the three SD-backed Syncthing directories after user storage is
# available, then watches and remounts them if Android/vold replaces the
# parent FUSE mounts. Runs as root in the mount-master namespace.

SD_ROOT=/mnt/user/0/2DCA-1E91/main.syncthing
DST_ROOT=/mnt/user/0/emulated/0/main.syncthing
FOLDERS="prototype origin snowfall"
SYNCTHING_PKG=com.github.catfriend1.syncthingfork
SYNCTHING_SVC=com.github.catfriend1.syncthingfork/com.nutomic.syncthingandroid.service.SyncthingService
MODDIR=${0%/*}
POLLER="$MODDIR/mount_poll"

log() {
    echo "$(date -u '+%Y-%m-%dT%H:%M:%SZ') mount_watchdog: $*"
}

mounted_ok() {
    d=$1
    grep -q " /main.syncthing/$d $DST_ROOT/$d " /proc/self/mountinfo
}

all_mounted() {
    for d in $FOLDERS; do
        mounted_ok "$d" || return 1
    done
    return 0
}

syncthing_running() {
    pidof "$SYNCTHING_PKG" >/dev/null 2>&1
}

stop_syncthing() {
    if syncthing_running; then
        log "stopping Syncthing"
        am force-stop "$SYNCTHING_PKG"
        sleep 1
    fi
}

start_syncthing() {
    if ! syncthing_running; then
        log "starting Syncthing"
        am start-foreground-service --user 0 -n "$SYNCTHING_SVC" >/dev/null 2>&1
    fi
}

storage_ready() {
    grep -q ' /mnt/user/0/emulated ' /proc/self/mountinfo || return 1
    grep -q ' /mnt/user/0/2DCA-1E91 ' /proc/self/mountinfo || return 1
    [ -d "$DST_ROOT" ] || return 1
    [ -d "$SD_ROOT" ] || return 1
    return 0
}

poll_mounts() {
    "$POLLER" 3600
    rc=$?
    [ "$rc" = 2 ] && sleep 5
}

wait_for_storage() {
    while ! storage_ready; do
        poll_mounts
    done
}

mount_one() {
    d=$1
    src="$SD_ROOT/$d"
    dst="$DST_ROOT/$d"
    [ -d "$src" ] || {
        log "missing SD directory: $src"
        return 1
    }
    [ -d "$dst" ] || mkdir -p "$dst" 2>/dev/null

    attempt=0
    while [ "$attempt" -lt 10 ]; do
        if mounted_ok "$d"; then
            return 0
        fi
        log "mounting $d (attempt $((attempt + 1)))"
        mount --rbind "$src" "$dst"
        if mounted_ok "$d"; then
            log "mounted $d"
            return 0
        fi
        attempt=$((attempt + 1))
        sleep 1
    done
    log "FAILED to mount $d"
    return 1
}

ensure_mounts() {
    ok=1
    for d in $FOLDERS; do
        mounted_ok "$d" || mount_one "$d" || ok=0
    done
    [ "$ok" = 1 ] && all_mounted
}

log "started"

stop_syncthing
wait_for_storage
while ! ensure_mounts; do
    sleep 2
done
log "initial mounts verified"
start_syncthing

while :; do
    poll_mounts

    if all_mounted; then
        continue
    fi

    was_running=0
    syncthing_running && was_running=1

    log "MOUNT LOSS detected"
    stop_syncthing

    if ! storage_ready; then
        log "storage unavailable; waiting"
        wait_for_storage
    fi

    until ensure_mounts; do
        sleep 2
    done
    log "mounts restored"

    if [ "$was_running" = 1 ]; then
        start_syncthing
    fi
done
