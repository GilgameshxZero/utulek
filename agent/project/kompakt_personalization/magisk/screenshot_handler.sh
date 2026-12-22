#!/system/bin/sh
EVENT="$1"
DIR="$2"
NAME="$3"
DST="/storage/emulated/0/main.syncthing/cosine"

[ -n "$NAME" ] || exit 0
case "$EVENT" in
    w|m) ;;
    *) exit 0 ;;
esac
case "$NAME" in
    Screenshot_*) ;;
    *) exit 0 ;;
esac
[ -f "$DIR/$NAME" ] || exit 0
[ -d "$DST" ] || mkdir -p "$DST" || exit 0
TARGET="$DST/$NAME"
if [ -e "$TARGET" ]; then
    BASE="${NAME%.*}"
    EXT="${NAME##*.}"
    N=1
    while [ -e "$DST/${BASE}_$N.$EXT" ]; do N=$((N + 1)); done
    TARGET="$DST/${BASE}_$N.$EXT"
fi
mv "$DIR/$NAME" "$TARGET" 2>/dev/null || exit 0
