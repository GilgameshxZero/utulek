#!/system/bin/sh
# Restore the last active cardem profile after boot.
BB=/data/adb/magisk/busybox
BASE=/data/adb/nfc_cards
LOG=$BASE/boot.log

i=0
while [ "$(/system/bin/getprop sys.boot_completed)" != "1" ] && [ $i -lt 240 ]; do
  $BB sleep 5
  i=$((i+1))
done
$BB sleep 20

[ -x "$BASE/cardctl" ] || exit 0
{
  printf '%s ' "$($BB date -u '+%Y-%m-%d %H:%M:%S')"
  "$BASE/cardctl" boot
} >> "$LOG" 2>&1
