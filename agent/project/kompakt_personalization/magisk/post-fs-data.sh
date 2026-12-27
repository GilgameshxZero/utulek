#!/system/bin/sh
MODDIR=${0%/*}
DB=/data/adb/lspd/config/modules_config.db
APK=/data/adb/kompakt_personalization.apk
SQL="$MODDIR/sqlite3"
LOG="$MODDIR/lsposed_path_fix.log"

# LSPosed rewrites module apk_path back to /data/app at runtime, but
# system_server cannot read /data/app that early on boot. Restore the
# stable path before lspd starts so the system_server hooks load.
if [ -x "$SQL" ] && [ -f "$DB" ] && [ -f "$APK" ]; then
    "$SQL" "$DB" "update modules set apk_path='$APK' where mid=50;" >/dev/null 2>&1
    "$SQL" "$DB" "pragma wal_checkpoint(truncate);" >/dev/null 2>&1
    echo "restored module 50 apk_path" >>"$LOG"
fi
