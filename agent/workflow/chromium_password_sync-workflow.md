# Chromium password export → encrypted archive → Android Fennec

End-to-end procedure for taking passwords out of the local Chromium profile, encrypting them into `monochrome/module/browser/browser.password.csv.tar.gpg`, and loading them into Fennec on the Android device.

Related: `workflow/fennec_password_import-workflow.md` (store internals, injection tool, sync caveats), `workflow/secret_input-workflow.md` (dialog-based secrets).

## 1. Export from Chromium

Source (Arch Linux, KDE, Chromium 156):

* Profile: `~/.config/chromium/Default/Login Data` (SQLite, table `logins`).
* Copying the file while Chromium is running is fine; do not modify it.
* Every password is a `v11` blob = AES-128-CBC, IV = 16 spaces, key = `PBKDF2-SHA1(password, "saltysalt", 1 iteration, 16 bytes)`.

The key comes from the password store backend. In order of likelihood here:

| Backend | Where the password lives |
|---|---|
| KWallet (this machine) | `kwallet-query -r "Chromium Safe Storage" kdewallet -f "Chromium Keys"` (wallet `kdewallet`, folder `Chromium Keys`) |
| libsecret | `secret-tool lookup xdg:schema chrome_libsecret_os_crypt_password_v2 application chromium` |
| basic | literal `peanuts` (only for `v10` blobs) |

**Trap:** a libsecret item labelled `Chromium Safe Storage` with `application=chromium` exists on this machine but is stale — it decrypts nothing. Never assume the first keyring hit is the right one; validate a key against a real row before using it. `project/chromium_password_export/export_chromium_csv.py` does this by trying each candidate on an actual blob.

Export:

```
cd .obj/chrome_pw_export_$(date +%F) && mkdir -p tmp && chmod 700 tmp
cp "$HOME/.config/chromium/Default/Login Data" logins.db
python3 project/chromium_password_export/export_chromium_csv.py logins.db browser.password.csv
```

Output is Chrome's own CSV layout, `name,url,username,password,note`, sorted by origin URL, `name` = host without a leading `www.`, one row per stored login (379 on 2026-11-16). Record the CSV's sha256 — it is the reference hash for every later verification step.

## 2. Encrypt into the archive

Ask for the passphrase with a dialog (never in chat) and keep it in the 0700 temp dir:

```
zenity --password --title="Passphrase for browser.password.csv.tar.gpg" > tmp/pass
```

Build the tar exactly as before (single 600 member, owned by the user) and encrypt symmetrically:

```
chmod 600 browser.password.csv
tar --owner=gilgamesh --group=gilgamesh -cf browser.password.csv.tar browser.password.csv
gpg --batch --yes --pinentry-mode loopback --passphrase-file tmp/pass \
  --symmetric --cipher-algo AES256 --s2k-digest-algo SHA512 \
  --s2k-mode 3 --s2k-count 65011712 --compress-algo none \
  -o browser.password.csv.tar.gpg browser.password.csv.tar
cp browser.password.csv.tar.gpg /home/gilgamesh/main.syncthing/monochrome/module/browser/
```

Parameters match the pre-existing archives, so `gpg --list-packets` shows `cipher 9`, `s2k 3`, `hash 10`, `count 65011712 (255)`. Check the round trip before deleting anything:

```
gpg ... -o /tmp/r.tar -d <archive> && tar -xf /tmp/r.tar -C verify && sha256sum browser.password.csv verify/browser.password.csv
```

Then remove the plaintext CSV, the tar, the passphrase file and the copied `Login Data`.

## 3. Push to Android Fennec

Follow `workflow/fennec_password_import-workflow.md`. Summary for device `10.8.58.57:5555` (Kompakt, Magisk root, `u0_a226`):

```
export PATH=/home/gilgamesh/main.syncthing/monochrome/bin:$PATH
A="adb -s 10.8.58.57:5555"
$A shell am force-stop org.mozilla.fennec_fdroid
# back up logins2.sqlite + core_prefs_kp_pre_m.xml + loginsCrypto.xml via /data/local/tmp, adb pull
cp logins2.sqlite work.sqlite
python3 project/fennec_password_import/inject_appservices.py \
  --csv browser.password.csv --prefs core_prefs_kp_pre_m.xml \
  --canary loginsCrypto.xml --db work.sqlite --overwrite
$A push work.sqlite /data/local/tmp/l2.db
$A shell "su -c '<push into databases/, chown u0_a226, chmod 600, rm -f -wal -shm /data/local/tmp/l2.db>'"
```

Use `--overwrite` for a full export refresh: the store then matches the CSV exactly and stale credentials disappear. Run `--dry-run` first when wondering what changed. Merge mode is only for adding a subset.

Verify by pulling the pushed DB back and checking:

* sha256 of pushed file vs pulled copy,
* `loginsL` count equals CSV rows, `loginsM` 0 after overwrite, `is_deleted` 0,
* every `secFields` decrypts with `loginsKey` + canary check,
* decrypted `(origin, username, password)` triples equal the CSV set.

Do not launch the app afterwards if Sync is configured — starting it can trigger a sync. The Passwords screen also needs the device unlocked, so UI checks are usually skipped.

## 4. Clean up

Delete from `.obj/`: the copied `Login Data`, generated CSV/tar, work and verify DBs, prefs/canary copies, the passphrase file. Keep only what the user asked to retain (e.g. a pre-push DB as a rollback until they confirm).
