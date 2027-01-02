#!/bin/sh
set -eu

CDIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
TP="$CDIR/../.obj/third_party"
ARCH="$TP/archives"
CACHE="$CDIR/../../../.obj/kbuild"

SQLITE_DIR="$TP/sqlite-amalgamation-3450100"
ZLIB_DIR="$TP/zlib-1.3.1"

fetch() {
    url="$1"
    archive="$2"
    sha="$3"
    cached="$4"
    mkdir -p "$ARCH"
    if [ -f "$cached" ] && printf '%s  %s\n' "$sha" "$cached" | sha256sum -c - >/dev/null 2>&1; then
        cp "$cached" "$archive"
    elif [ ! -f "$archive" ] || ! printf '%s  %s\n' "$sha" "$archive" | sha256sum -c - >/dev/null 2>&1; then
        curl -fL --retry 3 -o "$archive" "$url"
        printf '%s  %s\n' "$sha" "$archive" | sha256sum -c -
    fi
}

if [ ! -f "$SQLITE_DIR/sqlite3.c" ] || [ ! -f "$SQLITE_DIR/sqlite3.h" ]; then
    fetch "https://www.sqlite.org/2024/sqlite-amalgamation-3450100.zip" \
        "$ARCH/sqlite-amalgamation-3450100.zip" \
        "5592243caf28b2cdef41e6ab58d25d653dfc53deded8450eb66072c929f030c4" \
        "$CACHE/sqlite/sqlite.zip"
    unzip -q -o "$ARCH/sqlite-amalgamation-3450100.zip" -d "$TP"
fi

if [ ! -f "$ZLIB_DIR/inflate.c" ] || [ ! -f "$ZLIB_DIR/zlib.h" ]; then
    fetch "https://zlib.net/fossils/zlib-1.3.1.tar.gz" \
        "$ARCH/zlib-1.3.1.tar.gz" \
        "9a93b2b7dfdac77ceba5a558a580e74667dd6fede4585b91eefb60f03b72df23" \
        "$CACHE/src/zlib-1.3.1.tar.gz"
    tar xzf "$ARCH/zlib-1.3.1.tar.gz" -C "$TP"
fi

echo "third-party sources ready in $TP"
