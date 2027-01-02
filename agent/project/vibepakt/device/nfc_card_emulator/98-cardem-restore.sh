#!/system/bin/sh
# Restore the last active cardem profile after boot/unlock.
BB=/data/adb/magisk/busybox
BASE=/data/adb/nfc_cards
LOG=$BASE/boot.log

i=0
while [ "$(/system/bin/getprop sys.boot_completed)" != "1" ] && [ $i -lt 240 ]; do
  $BB sleep 2
  i=$((i+1))
done

# Wait until user storage is decrypted/unlocked so NFC and its config are live.
i=0
while [ "$(/system/bin/getprop sys.user.0.ce_available)" != "true" ] && [ $i -lt 120 ]; do
  $BB sleep 1
  i=$((i+1))
done
i=0
while [ -z "$($BB pidof com.android.nfc 2>/dev/null)" ] && [ $i -lt 30 ]; do
  $BB sleep 1
  i=$((i+1))
done
$BB sleep 2

[ -x "$BASE/cardctl" ] || exit 0
{
  printf '%s ' "$($BB date -u '+%Y-%m-%d %H:%M:%S')"
  "$BASE/cardctl" boot
} >> "$LOG" 2>&1
