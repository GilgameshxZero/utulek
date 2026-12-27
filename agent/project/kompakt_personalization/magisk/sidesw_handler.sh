#!/system/bin/sh
PARAM=/sys/module/sidesw/parameters/mode
GPIO=/sys/devices/platform/irqkey_drv/irq_key
CFG=/data/misc/sidesw_mode

[ -e "$PARAM" ] || exit 0

m=$(cat "$CFG" 2>/dev/null)
case "$m" in
    1|2) target=1 ;;
    *) target=0 ;;
esac

g=$(cat "$GPIO" 2>/dev/null)

if [ "$target" = "1" ]; then
    [ "$(cat "$PARAM" 2>/dev/null)" = "1" ] || echo 1 > "$PARAM"
else
    case "$g" in
        0) [ "$(cat "$PARAM" 2>/dev/null)" = "2" ] || echo 2 > "$PARAM" ;;
        *) [ "$(cat "$PARAM" 2>/dev/null)" = "0" ] || echo 0 > "$PARAM" ;;
    esac
fi
