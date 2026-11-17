#!/usr/bin/env python3
"""Decrypt a Chromium profile's Login Data into a Chrome-style CSV.

Linux only. Chromium stores passwords as `v10`/`v11` blobs:
AES-128-CBC with a 16-space IV and a 16-byte key derived by
PBKDF2-SHA1(password, "saltysalt", 1 iteration). Which password is used
depends on the password store backend:

* KWallet (`--password-store=kwallet`, KDE): entry "Chromium Safe Storage"
  in wallet "kdewallet", folder "Chromium Keys".
* libsecret (GNOME): item with xdg:schema
  chrome_libsecret_os_crypt_password_v2 and attribute application=chromium.
* basic: the literal string "peanuts" (v10 blobs only).

All candidates are tried against a real row, so a stale keyring item is
skipped instead of producing garbage.

Usage:
    export_chromium_csv.py <Login Data> <out.csv>
"""
import csv
import hashlib
import sqlite3
import subprocess
import sys
from urllib.parse import urlsplit

from cryptography.hazmat.primitives.ciphers import Cipher, algorithms, modes

IV = b" " * 16


def candidates():
    out = []
    try:
        password = subprocess.run(
            ["kwallet-query", "-r", "Chromium Safe Storage", "kdewallet",
             "-f", "Chromium Keys"],
            capture_output=True, check=True).stdout.strip()
        if password:
            out.append(("kwallet", password))
    except (OSError, subprocess.CalledProcessError):
        pass
    try:
        password = subprocess.run(
            ["secret-tool", "lookup", "xdg:schema",
             "chrome_libsecret_os_crypt_password_v2",
             "application", "chromium"],
            capture_output=True, check=True).stdout.strip()
        if password:
            out.append(("libsecret", password))
    except (OSError, subprocess.CalledProcessError):
        pass
    out.append(("basic", b"peanuts"))
    return out


def derive(password):
    return hashlib.pbkdf2_hmac("sha1", password, b"saltysalt", 1, 16)


def decrypt(blob, key):
    d = Cipher(algorithms.AES(key), modes.CBC(IV)).decryptor()
    raw = d.update(blob[3:]) + d.finalize()
    return raw[:-raw[-1]].decode("utf-8")


def find_key(blobs):
    for name, password in candidates():
        key = derive(password)
        for blob in blobs:
            try:
                decrypt(blob, key)
            except (UnicodeDecodeError, ValueError, IndexError):
                continue
            print(f"key from {name}", file=sys.stderr)
            return key
    raise SystemExit("no candidate password decrypts the store")


def main(db_path, out_path):
    conn = sqlite3.connect(f"file:{db_path}?mode=ro", uri=True)
    raw = list(conn.execute(
        "SELECT origin_url, username_value, password_value FROM logins "
        "WHERE blacklisted_by_user = 0 ORDER BY origin_url"))
    blobs = [b for _, _, b in raw if b and b[:3] in (b"v10", b"v11")]
    key = find_key(blobs)
    rows = []
    for url, username, blob in raw:
        password = decrypt(blob, key) if blob else ""
        if not password:
            continue
        host = urlsplit(url).hostname or url
        name = host[4:] if host.startswith("www.") else host
        rows.append((name, url, username, password, ""))
    with open(out_path, "w", newline="", encoding="utf-8") as fh:
        writer = csv.writer(fh)
        writer.writerow(["name", "url", "username", "password", "note"])
        writer.writerows(rows)
    print(f"wrote {len(rows)} rows to {out_path}", file=sys.stderr)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
