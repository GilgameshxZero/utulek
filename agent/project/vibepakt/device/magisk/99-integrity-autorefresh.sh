#!/system/bin/sh
# Kompakt on-device Play Integrity auto-refresh (keybox + PIF fingerprint)
# Installed to /data/adb/service.d/99-integrity-autorefresh.sh

BB=/data/adb/magisk/busybox
BASE=/data/adb/integrity_autorefresh
TS_KEYBOX=/data/adb/tricky_store/keybox.xml
PIF_DIR=/data/adb/modules/playintegrityfix
PIF_PROP=$PIF_DIR/custom.pif.prop
PIF_KILL=$PIF_DIR/killpi.sh
APP=gr.nikolasspyr.integritycheck
PS_PKG=com.android.vending
GMS_PKG=com.google.android.gms
APP_RECEIVER=$APP/com.gilgamesh.vibepakt.ProbeReceiver
APP_DATA=/data/data/$APP
APP_FILES=$APP_DATA/files
KEYBOX_URL=https://github.com/MeowDump/Integrity-Box/releases/download/archive/Megatron
PIXEL_URL=https://github.com/MeowDump/Integrity-Box/releases/download/archive/pixel.prop
TMP=$BASE/tmp
LOG=$BASE/autorefresh.log
STATUS=$BASE/status.txt
INTERVAL=86400
PATH=/system/bin:/system/xbin:/data/adb/magisk

log() {
  printf '%s %s\n' "$($BB date -u '+%Y-%m-%d %H:%M:%S')" "$*" >> "$LOG"
}

rotate_log() {
  if [ -f "$LOG" ]; then
    sz=$($BB stat -c %s "$LOG" 2>/dev/null)
    case "$sz" in
      ''|*[!0-9]*) ;;
      *) if [ "$sz" -gt 200000 ]; then
           $BB tail -n 500 "$LOG" > "$LOG.tmp" 2>/dev/null && $BB mv "$LOG.tmp" "$LOG"
         fi;;
    esac
  fi
}

notify_fail() {
  msg="$1"
  log "FAIL: $msg"
  /system/bin/am broadcast --include-stopped-packages --user 0 -n "$APP_RECEIVER" \
    -a com.gilgamesh.vibepakt.NOTIFY \
    --es title "Integrity auto-refresh failed" \
    --es text "$msg" >/dev/null 2>&1 || true
}

notify_clear() {
  /system/bin/am broadcast --include-stopped-packages --user 0 -n "$APP_RECEIVER" \
    -a com.gilgamesh.vibepakt.CANCEL_NOTIFY >/dev/null 2>&1 || true
}

fetch() {
  url="$1"; out="$2"
  $BB rm -f "$out"
  n=0
  while [ $n -lt 3 ]; do
    $BB wget -q -T 25 --no-check-certificate -O "$out" "$url" >/dev/null 2>&1
    if [ -s "$out" ]; then return 0; fi
    n=$((n+1))
    $BB sleep 3
  done
  return 1
}

decode_megatron() {
  in="$1"; out="$2"
  $BB cp "$in" "$TMP/decode.work" || return 1
  n=0
  while [ $n -lt 10 ]; do
    $BB base64 -d "$TMP/decode.work" > "$TMP/decode.next" 2>/dev/null || return 1
    [ -s "$TMP/decode.next" ] || return 1
    $BB mv "$TMP/decode.next" "$TMP/decode.work"
    n=$((n+1))
  done
  $BB xxd -r -p < "$TMP/decode.work" > "$TMP/decode.bin" || return 1
  $BB tr 'A-Za-z' 'N-ZA-Mn-za-m' < "$TMP/decode.bin" > "$out" || return 1
  [ -s "$out" ] || return 1
  return 0
}

# Sets VALID_JSON and returns 0 only if validator returned ok:true.
validate_keybox() { # $1=path to keybox xml
  src="$1"
  [ -f "$src" ] || { VALID_JSON='{"ok":false,"error":"missing keybox file"}'; return 1; }
  APP_UID=$($BB stat -c %u "$APP_DATA" 2>/dev/null)
  APP_GID=$($BB stat -c %g "$APP_DATA" 2>/dev/null)
  [ -n "$APP_UID" ] || { VALID_JSON='{"ok":false,"error":"probe app data dir missing"}'; return 2; }
  $BB mkdir -p "$APP_FILES"
  $BB chown "$APP_UID:$APP_GID" "$APP_FILES" 2>/dev/null
  $BB chmod 700 "$APP_FILES" 2>/dev/null
  $BB cp "$src" "$APP_FILES/keybox_candidate.xml" || { VALID_JSON='{"ok":false,"error":"copy candidate failed"}'; return 2; }
  $BB chown "$APP_UID:$APP_GID" "$APP_FILES/keybox_candidate.xml" 2>/dev/null
  $BB chmod 600 "$APP_FILES/keybox_candidate.xml" 2>/dev/null
  $BB rm -f "$APP_FILES/validate.json"
  /system/bin/am broadcast --include-stopped-packages --user 0 -n "$APP_RECEIVER" -a com.gilgamesh.vibepakt.VALIDATE_KEYBOX >/dev/null 2>&1
  i=0
  while [ $i -lt 45 ]; do
    [ -s "$APP_FILES/validate.json" ] && break
    $BB sleep 1
    i=$((i+1))
  done
  VALID_JSON=$($BB cat "$APP_FILES/validate.json" 2>/dev/null)
  case "$VALID_JSON" in
    *'"ok":true'*) return 0;;
    *) [ -n "$VALID_JSON" ] || VALID_JSON='{"ok":false,"error":"validator timed out"}'; return 1;;
  esac
}

validate_keybox_retry() { # retry transient boot-time broadcast timeouts
  src="$1"
  attempt=1
  while [ "$attempt" -le 4 ]; do
    if validate_keybox "$src"; then return 0; fi
    case "$VALID_JSON" in
      *'"error":"validator timed out"'*)
        log "keybox validator timed out (attempt $attempt); retrying"
        [ "$attempt" -lt 4 ] && $BB sleep 15
        attempt=$((attempt+1))
        ;;
      *)
        return 1
        ;;
    esac
  done
  return 1
}

json_field() { # $1=json string $2=field name (string or number)
  printf '%s' "$1" | $BB sed -n 's/.*"'"$2"'":\([^,}]*\).*/\1/p' | $BB tr -d '"'
}

json_error() {
  printf '%s' "$1" | $BB sed -n 's/.*"error":"\([^"]*\)".*/\1/p'
}

whitelist_list() {
  /system/bin/cmd netpolicy list restrict-background-whitelist 2>/dev/null
}

in_whitelist() {
  printf '%s\n' "$1" | $BB tr ' ' '\n' | $BB grep -qx "$2"
}

ADDED_UIDS=""
ADDED_TEMP_PKGS=""
whitelist_add() {
  uid="$1"
  [ -n "$uid" ] || return 0
  cur=$(whitelist_list)
  if in_whitelist "$cur" "$uid"; then return 0; fi
  /system/bin/cmd netpolicy add restrict-background-whitelist "$uid" >/dev/null 2>&1
  ADDED_UIDS="$ADDED_UIDS $uid"
}

whitelist_restore() {
  for uid in $ADDED_UIDS; do
    /system/bin/cmd netpolicy remove restrict-background-whitelist "$uid" >/dev/null 2>&1
  done
  ADDED_UIDS=""
}

tempdoze_add() {
  pkg="$1"
  [ -n "$pkg" ] || return 0
  /system/bin/cmd deviceidle tempwhitelist -d 600000 "$pkg" >/dev/null 2>&1
  ADDED_TEMP_PKGS="$ADDED_TEMP_PKGS $pkg"
}

tempdoze_restore() {
  for pkg in $ADDED_TEMP_PKGS; do
    /system/bin/cmd deviceidle tempwhitelist -r "$pkg" >/dev/null 2>&1
  done
  ADDED_TEMP_PKGS=""
}

merge_pif_prop() { # $1=pixel.prop $2=current custom $3=output
  $BB cp "$2" "$3" || return 1
  while IFS='=' read -r k v; do
    case "$k" in ''|\#*) continue;; esac
    case "$k" in
      MANUFACTURER|MODEL|FINGERPRINT|BRAND|PRODUCT|DEVICE|RELEASE|ID|INCREMENTAL|TYPE|TAGS|SECURITY_PATCH|DEVICE_INITIAL_SDK_INT) ;;
      *) continue;;
    esac
    replace_line "$3" "$k" "$v"
    case "$k" in
      FINGERPRINT)
        replace_line "$3" "ro.build.fingerprint" "$v"
        ;;
      ID) replace_line "$3" "ro.build.id" "$v";;
      DEVICE) replace_line "$3" "ro.product.device" "$v";;
      PRODUCT) replace_line "$3" "ro.product.name" "$v";;
      SECURITY_PATCH) replace_line "$3" "ro.build.version.security_patch" "$v";;
      DEVICE_INITIAL_SDK_INT)
        replace_line "$3" "ro.board.first_api_level" "$v"
        replace_line "$3" "ro.product.first_api_level" "$v"
        ;;
    esac
  done < "$1"
  fp=$(prop_get "$3" FINGERPRINT)
  rel=$(printf '%s' "$fp" | $BB sed -n 's/^[^:]*:\([^/]*\)\/.*/\1/p')
  [ -n "$rel" ] && replace_line "$3" "RELEASE" "$rel"
  return 0
}

replace_line() { # $1=file $2=key $3=value
  $BB awk -v k="$2" -v v="$3" 'BEGIN{FS=OFS="="; found=0} $1==k{$0=k"="v; found=1} {print} END{if(!found) print k"="v}' "$1" > "$1.tmp" && $BB mv "$1.tmp" "$1"
}

prop_get() { # $1=file $2=key
  $BB grep -m1 "^$2=" "$1" 2>/dev/null | $BB sed "s/^$2=//" | $BB tr -d '\r'
}

run_integrity_check_once() {
  $BB rm -f "$APP_FILES/verdict.json"
  /system/bin/am broadcast --include-stopped-packages --user 0 -n "$APP_RECEIVER" -a com.gilgamesh.vibepakt.RUN >/dev/null 2>&1
  i=0
  while [ $i -lt 70 ]; do
    [ -s "$APP_FILES/verdict.json" ] && break
    $BB sleep 1
    i=$((i+1))
  done
  VERDICT=$($BB cat "$APP_FILES/verdict.json" 2>/dev/null)
  [ -n "$VERDICT" ] || { CHECK_ERR="integrity probe timed out"; return 2; }
  case "$VERDICT" in
    *'"error":'*)
      CHECK_ERR=$(json_error "$VERDICT")
      [ -n "$CHECK_ERR" ] || CHECK_ERR="$VERDICT"
      case "$CHECK_ERR" in
        *"Binder has died"*|*"Network error"*|*"timed out"*|*"unable to obtain"*) return 2;;
        *) return 1;;
      esac
      ;;
  esac
  case "$VERDICT" in
    *'"MEETS_BASIC_INTEGRITY"'*'"MEETS_DEVICE_INTEGRITY"'*'"MEETS_STRONG_INTEGRITY"'*)
      CHECK_ERR=""
      return 0
      ;;
    *)
      CHECK_ERR="device integrity check failed: $VERDICT"
      return 1
      ;;
  esac
}

run_integrity_check() {
  attempt=1
  while [ $attempt -le 3 ]; do
    run_integrity_check_once
    rc=$?
    [ "$rc" -eq 0 ] && return 0
    if [ "$rc" -eq 2 ] && [ "$attempt" -lt 3 ]; then
      log "integrity check transient error (attempt $attempt): $CHECK_ERR; retrying"
      $BB sleep 10
      attempt=$((attempt+1))
      continue
    fi
    return 1
  done
  return 1
}

run_cycle() {
  log "--- cycle start ---"

  net_ok=0
  i=0
  while [ $i -lt 30 ]; do
    if $BB ping -c1 -W 2 1.1.1.1 >/dev/null 2>&1 || $BB ping -c1 -W 2 8.8.8.8 >/dev/null 2>&1; then
      net_ok=1; break
    fi
    $BB sleep 10
    i=$((i+1))
  done
  if [ $net_ok -ne 1 ]; then
    notify_fail "no network connection"
    printf '%s\n' "last_run=$(date -u '+%Y-%m-%d %H:%M:%S') result=FAIL reason=no network connection" > "$STATUS"
    return 1
  fi

  FAILMSG=""
  mark_fail() { [ -n "$FAILMSG" ] || FAILMSG="$1"; }

  APP_UID=$($BB stat -c %u "$APP_DATA" 2>/dev/null)
  APP_GID=$($BB stat -c %g "$APP_DATA" 2>/dev/null)
  PS_UID=$(/system/bin/dumpsys package com.android.vending 2>/dev/null | $BB grep -m1 'userId=' | $BB sed 's/.*userId=\([0-9]*\).*/\1/')
  ADDED_UIDS=""
  ADDED_TEMP_PKGS=""
  whitelist_add "$APP_UID"
  whitelist_add "$PS_UID"
  tempdoze_add "$APP"
  tempdoze_add "$PS_PKG"
  tempdoze_add "$GMS_PKG"

  # ---------- keybox ----------
  KB_PREV=$TMP/keybox.prev
  KB_CAND=$TMP/keybox.candidate.xml
  CHANGED_KEYBOX=0
  KB_XML=""

  if fetch "$KEYBOX_URL" "$TMP/megatron.orig"; then
    if decode_megatron "$TMP/megatron.orig" "$KB_CAND"; then
      if $BB cmp -s "$KB_CAND" "$TS_KEYBOX"; then
        log "keybox candidate identical to current"
      elif validate_keybox_retry "$KB_CAND"; then
        KB_XML="$KB_CAND"
        log "keybox candidate valid: $VALID_JSON"
      else
        mark_fail "new keybox invalid: $(json_error "$VALID_JSON")"
        log "keybox candidate invalid: $VALID_JSON"
      fi
    else
      mark_fail "failed to decode keybox download"
      log "megatron decode failed"
    fi
  else
    mark_fail "keybox download failed"
    log "keybox download failed"
  fi

  if [ -n "$KB_XML" ]; then
    $BB cp "$TS_KEYBOX" "$KB_PREV" || mark_fail "failed to save keybox rollback copy"
    if [ -f "$KB_PREV" ]; then
      if $BB cp "$KB_XML" "$TS_KEYBOX"; then
        $BB chmod 644 "$TS_KEYBOX" 2>/dev/null
        CHANGED_KEYBOX=1
        log "installed new keybox"
        $BB sleep 3
      else
        mark_fail "failed to install new keybox"
      fi
    fi
  else
    if validate_keybox_retry "$TS_KEYBOX"; then
      CURRENT_KB_OK=1
      CUR_DAYS=$(json_field "$VALID_JSON" min_days_left)
      log "current keybox valid: $VALID_JSON"
      case "$CUR_DAYS" in
        ''|*[!0-9-]*) ;;
        *) if [ "$CUR_DAYS" -lt 2 ] 2>/dev/null; then
             mark_fail "keybox expires in ${CUR_DAYS} day(s) and no newer keybox is available"
           fi;;
      esac
    else
      CURRENT_KB_OK=0
      log "current keybox invalid: $VALID_JSON"
      mark_fail "current keybox invalid and no newer keybox is available: $(json_error "$VALID_JSON")"
    fi
  fi

  # ---------- PIF fingerprint ----------
  PIF_PREV=$TMP/custom.pif.prop.prev
  PIF_CAND=$TMP/pixel.prop
  PIF_NEW=$TMP/custom.pif.prop.new
  CHANGED_PIF=0

  if fetch "$PIXEL_URL" "$PIF_CAND"; then
    F_MAN=$(prop_get "$PIF_CAND" MANUFACTURER)
    F_FP=$(prop_get "$PIF_CAND" FINGERPRINT)
    F_SEP=$(prop_get "$PIF_CAND" SECURITY_PATCH)
    F_MODEL=$(prop_get "$PIF_CAND" MODEL)
    F_DEV=$(prop_get "$PIF_CAND" DEVICE)
    PIF_CAND_OK=1
    case "$F_FP" in
      google/*:user/release-keys) ;;
      *) PIF_CAND_OK=0;;
    esac
    if [ "$F_MAN" != "Google" ] || [ -z "$F_MODEL" ] || [ -z "$F_DEV" ]; then PIF_CAND_OK=0; fi
    case "$F_SEP" in
      [0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]) ;;
      *) PIF_CAND_OK=0;;
    esac
    if [ "$PIF_CAND_OK" -ne 1 ]; then
      mark_fail "downloaded pixel.prop is invalid"
      log "pixel.prop invalid: MAN=$F_MAN MODEL=$F_MODEL DEV=$F_DEV FP=$F_FP SEP=$F_SEP"
    else
      CUR_FP=$(prop_get "$PIF_PROP" FINGERPRINT)
      CUR_SEP=$(prop_get "$PIF_PROP" SECURITY_PATCH)
      if [ "$F_FP" = "$CUR_FP" ]; then
        log "PIF fingerprint already up to date"
      else
        if [ -n "$CUR_SEP" ] && [ "$F_SEP" \< "$CUR_SEP" ]; then
          log "pixel.prop security patch $F_SEP is older than current $CUR_SEP; skipping"
        else
          $BB cp "$PIF_PROP" "$PIF_PREV" || mark_fail "failed to save PIF rollback copy"
          if merge_pif_prop "$PIF_CAND" "$PIF_PROP" "$PIF_NEW" && [ -s "$PIF_NEW" ]; then
            $BB cp "$PIF_PROP" "$PIF_PREV"
            if $BB cp "$PIF_NEW" "$PIF_PROP"; then
              $BB chmod 644 "$PIF_PROP" 2>/dev/null
              CHANGED_PIF=1
              log "installed new PIF fingerprint: $F_FP"
              [ -f "$PIF_KILL" ] && $BB sh "$PIF_KILL" >/dev/null 2>&1
              $BB sleep 5
            else
              mark_fail "failed to install new PIF fingerprint"
            fi
          else
            mark_fail "failed to merge pixel.prop into custom.pif.prop"
          fi
        fi
      fi
    fi
  else
    mark_fail "pixel.prop download failed"
    log "pixel.prop download failed"
  fi

  # ---------- integrity check ----------
  INTEG_OK=0
  if run_integrity_check; then
    INTEG_OK=1
    log "device integrity check PASS"
  else
    log "device integrity check FAIL: $CHECK_ERR"
    if [ "$CHANGED_KEYBOX" -eq 1 ] || [ "$CHANGED_PIF" -eq 1 ]; then
      log "rolling back new configuration"
      if [ "$CHANGED_KEYBOX" -eq 1 ] && [ -f "$KB_PREV" ]; then
        $BB cp "$KB_PREV" "$TS_KEYBOX"; $BB chmod 644 "$TS_KEYBOX" 2>/dev/null
      fi
      if [ "$CHANGED_PIF" -eq 1 ] && [ -f "$PIF_PREV" ]; then
        $BB cp "$PIF_PREV" "$PIF_PROP"; $BB chmod 644 "$PIF_PROP" 2>/dev/null
        [ -f "$PIF_KILL" ] && $BB sh "$PIF_KILL" >/dev/null 2>&1
      fi
      $BB sleep 4
      mark_fail "new configuration failed device integrity check; rolled back ($CHECK_ERR)"
    else
      mark_fail "device integrity check failed ($CHECK_ERR)"
    fi
  fi

  # Clean temporary rollback copies unless needed for rollback already done
  $BB rm -f "$KB_PREV" "$PIF_PREV" "$PIF_NEW" "$KB_CAND" "$TMP/megatron.orig" "$TMP/decode.work" "$TMP/decode.next" "$TMP/decode.bin" "$PIF_CAND" "$APP_FILES/keybox_candidate.xml"

  whitelist_restore
  tempdoze_restore

  if [ -n "$FAILMSG" ]; then
    log "cycle result: FAIL - $FAILMSG"
    printf '%s\n' "last_run=$(date -u '+%Y-%m-%d %H:%M:%S') result=FAIL reason=$FAILMSG" > "$STATUS"
    notify_fail "$FAILMSG"
    return 1
  else
    log "cycle result: OK"
    printf '%s\n' "last_run=$(date -u '+%Y-%m-%d %H:%M:%S') result=OK keybox_changed=$CHANGED_KEYBOX pif_changed=$CHANGED_PIF" > "$STATUS"
    notify_clear
    return 0
  fi
}

main_loop() {
  $BB mkdir -p "$BASE" "$TMP" "$BASE/backup"
  rotate_log
  log "autorefresh daemon starting"
  i=0
  while [ "$(/system/bin/getprop sys.boot_completed)" != "1" ] && [ $i -lt 120 ]; do
    $BB sleep 5
    i=$((i+1))
  done
  i=0
  while [ "$(/system/bin/getprop sys.user.0.ce_available)" != "true" ] && [ $i -lt 180 ]; do
    $BB sleep 5
    i=$((i+1))
  done
  $BB sleep 45
  while true; do
    rotate_log
    run_cycle
    $BB sleep "$INTERVAL"
  done
}

if [ "${1:-}" = "trigger" ]; then
  before=$($BB cat "$STATUS" 2>/dev/null)
  pid=$(/system/bin/ps -A -o PID,ARGS 2>/dev/null | $BB grep "sleep $INTERVAL" | $BB grep -v grep | $BB awk '{print $1}' | $BB head -1)
  if [ -z "$pid" ]; then
    echo "busy"
    exit 2
  fi
  kill "$pid" 2>/dev/null || { echo "kill failed"; exit 2; }
  i=0
  while [ $i -lt 90 ]; do
    $BB sleep 2
    i=$((i+1))
    now=$($BB cat "$STATUS" 2>/dev/null)
    if [ -n "$now" ] && [ "$now" != "$before" ]; then
      printf '%s\n' "$now"
      exit 0
    fi
  done
  echo "timeout"
  exit 3
fi

$BB mkdir -p "$BASE" "$TMP"
(
  $BB flock -n 9 || exit 0
  main_loop
) 9>"$BASE/daemon.lock" >> "$BASE/daemon.log" 2>&1 &
