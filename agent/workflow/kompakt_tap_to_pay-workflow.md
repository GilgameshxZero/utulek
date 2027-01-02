# Mudita Kompakt: Google Wallet tap-to-pay from clean rooted MuditaOS

Standalone procedure for making Google Wallet tap-to-pay work on a rooted
Mudita Kompakt, assuming a **clean rooted MuditaOS start** (Magisk root, no
microG, no GApps, no Google accounts). No prebuilt custom tooling is assumed:
where custom code is needed, this document describes what to build and how it
must behave. Only the tap-to-pay path and the directly supporting pieces are
covered.

## Target state

- Device: Mudita Kompakt, MuditaOS K 1.4.0 (build 20251125), Android 12 / API
  31, 480x800 e-ink, NXP SN220U NFC controller + secure element.
- Root: Magisk with Zygisk, LSPosed (Zygisk variant) installed.
- Official Google Play services / Play Store / GSF are mounted systemlessly and
  updated as data apps; microG and FakeGapps are absent.
- Google Wallet (`com.google.android.apps.walletnfcrel`) is installed and signed
  in, with at least one card added.
- Play Integrity reports `MEETS_BASIC_INTEGRITY`, `MEETS_DEVICE_INTEGRITY`, and
  `MEETS_STRONG_INTEGRITY`.
- NFC is on and the default payment service is
  `com.google.android.gms/.tapandpay.hce.service.TpHceService`.
- Optional convenience pieces you build: Play Store visible in the Mudita
  launcher, Wallet payment chime muted/configurable, and automated keybox/PIF
  refresh with Play Integrity verification.

Known-good baseline versions from the working device: system GMS 26.48.32
(auto-updated by Play Store to 26.49.34 / 190400 in `/data/app`), GSF 12, Play
Store 25.9.50 (auto-updated to 55.1.15), PlayIntegrityFork v19, and TrickyStore
with a Megatron keybox. Newer versions should work with the same layout.

## Why official GMS is required

microG cannot do tap-to-pay. Its `PayService` stubs `getPaymentMethods` and
`ADD_PAYMENT_METHOD` with "Not yet implemented"/"Not yet supported", so Wallet
cannot list or add cards. Tap-to-pay also requires Play Integrity attestation.
The working setup therefore uses official Google-signed GMS/GSF/Play Store,
hides the modified device state with PIFork + TrickyStore, and avoids all
microG-era signature/package-visibility spoofing.

## Inputs needed

- Rooted Mudita Kompakt with Magisk + Zygisk and LSPosed.
- Extracted NikGapps Core arm64 Android 12 archive
  (`NikGapps-core-arm64-12-20241231-signed.zip`), providing base GSF/Play Store
  APKs, `AndroidPlatformServices.apk`, permission files, and
  `sysconfig/google.xml`.
- A split GMS APK set matching the known-good baseline (GMS 26.48.32 base +
  NoteMax splits, or a newer complete split set).
- PlayIntegrityFork v19 and TrickyStore Magisk modules, plus a valid
  attestation keybox (the baseline used the MeowDump Integrity-Box `Megatron`
  keybox).
- Android build tooling for a small RRO APK and a small LSPosed module APK.
- Optional: Android build tooling for a small probe app/receiver and shell
  scripting knowledge for the auto-refresh daemon.
- The device's adb endpoint on port 5555 and Magisk root.

Do not store account credentials, card numbers, PINs, or issuer verification
data in this document or scripts. Prompt/use private storage when adding a
card.

---

## Custom components you must build

### A. Official Google packages Magisk module

Create a new Magisk module (examples below use the id `kompakt_gapps`) that
mounts official Google packages into `/product`. Build its tree as:

```text
/data/adb/modules/kompakt_gapps/
  module.prop
  system/product/priv-app/PrebuiltGmsCore/
    base.apk
    <>                    # all NoteMax split APKs from the same GMS version
  system/product/priv-app/GoogleServicesFramework/
    GoogleServicesFramework.apk
  system/product/priv-app/Phonesky/
    Phonesky.apk
  system/product/priv-app/m_independent/
    AndroidPlatformServices.apk
  system/product/etc/permissions/
    privapp-permissions-kompakt-gms.xml
    privapp-permissions-kompakt-gsf.xml
    privapp-permissions-kompakt-vending.xml
    ...                    # any other copied NikGapps permission XMLs needed
  system/product/etc/sysconfig/
    google.xml
  system/product/overlay/
    DeviceConfiguratorOverlay.apk
```

Required contents:

- `PrebuiltGmsCore/`: GMS 26.48.32 (or newer) as `base.apk` plus its NoteMax
  split APKs in the same directory. The older monolithic
  `PrebuiltGmsCoreSc.apk` from NikGapps is a different layout; use the split
  APK set.
- `GoogleServicesFramework/`: GSF 12 (`com.google.android.gsf`).
- `Phonesky/`: Play Store 25.9.50 base (`com.android.vending`).
- `m_independent/`: `AndroidPlatformServices.apk` from the NikGapps GmsCore
  `___priv-app___m_independent` directory.
- `etc/permissions/`: copy the NikGapps permission XMLs for GMS/GSF/Play Store,
  and generate privapp allowlists containing **every permission requested by
  the installed GMS, GSF, and Play Store APKs**. Missing allowlist entries
  cause privileged-permission failures and can break package startup. Extract
  requested permissions with `aapt dump permissions`/`apkanalyzer`, or inspect
  logcat for `Privileged permission ... not in allowlist` after boot and add
  missing entries. Format:

  ```xml
  <permissions>
    <privapp-permissions package="com.google.android.gms">
      <permission name="android.permission...."/>
    </privapp-permissions>
  </permissions>
  ```

- `etc/sysconfig/google.xml`: the NikGapps `___etc___sysconfig/google.xml`
  copy. Remove the line
  `allow-in-power-save-except-idle package="com.android.vending"` so Play Store
  is not permanently power-whitelisted. Keep the rest of the file.
- A **static RRO APK** at `system/product/overlay/DeviceConfiguratorOverlay.apk`.
  This is critical: without it, GoogleApiAvailability returns status 19 and
  Wallet fails because GMS is not the device configurator package. Build a
  minimal signed Android APK (Android Studio app/library project or `aapt2`)
  targeting the framework resource package and overriding the framework string:

  ```xml
  <!-- res/values/config.xml -->
  <resources>
    <string name="config_deviceConfiguratorPackageName">com.google.android.gms</string>
  </resources>
  ```

  Manifest shape:

  ```xml
  <manifest xmlns:android="http://schemas.android.com/apk/res/android"
      package="com.example.deviceconfigoverlay">
      <overlay android:targetPackage="android"
               android:priority="1"
               android:isStatic="true" />
      <application android:hasCode="false" />
  </manifest>
  ```

  It must be static so product overlay is enabled at boot.

Example `module.prop`:

```ini
id=kompakt_gapps
name=Kompakt GApps
version=1.0
versionCode=1
description=Systemless official GMS, GSF, Play Store, permissions, configurator overlay.
```

Optionally put the same trimmed `google.xml` in your own second Magisk module's
`system/product/etc/sysconfig/google.xml` if you want a separate module to own
the Play Store power-save override.

### B. LSPosed module for tap-to-pay UX

Build one small LSPosed module APK (standard Xposed API 82 style, with the
`xposedmodule`/`xposeddescription`/`xposedminversion` manifest metadata and an
`assets/xposed_init` file naming your hook entry class). It needs two hooks:

1. **Wallet chime control** — scope `com.google.android.apps.walletnfcrel`.

   Hook all `android.media.SoundPool.play` overloads in that process with a
   before-hook. Read `Settings.Global` key `wallet_chime_muted` (default `1` =
   muted) using the current application context. If non-zero, call
   `param.setResult(0)` to suppress playback; if the read fails, default to
   muted. Shape:

   ```java
   Class<?> soundPool = XposedHelpers.findClass(
       "android.media.SoundPool", lpparam.classLoader);
   XposedBridge.hookAllMethods(soundPool, "play", new XC_MethodHook() {
       @Override
       protected void beforeHookedMethod(MethodHookParam param) {
           boolean mute = true;
           try {
               Context ctx = AndroidAppHelper.currentApplication();
               if (ctx != null)
                   mute = Settings.Global.getInt(ctx.getContentResolver(),
                       "wallet_chime_muted", 1) != 0;
           } catch (Throwable ignored) {}
           if (mute) param.setResult(0);
       }
   });
   ```

   The setting is read per payment, so changing it takes effect without
   restarting Wallet. Provide a way to write the global setting (a small app
   with `WRITE_SECURE_SETTINGS`, or root shell commands below).

2. **Play Store visibility in the Mudita launcher** — scope
   `com.mudita.launcher`.

   Hook `android.app.ApplicationPackageManager.queryIntentActivities` in the
   launcher process and modify the returned `List<ResolveInfo>` after the
   original method runs. For each entry whose
   `activityInfo.packageName` is `com.android.vending`, clear
   `ApplicationInfo.FLAG_SYSTEM` on `activityInfo.applicationInfo`
   (`flags &= ~ApplicationInfo.FLAG_SYSTEM`). Mudita's launcher otherwise
   filters Play Store out as a system app. Shape:

   ```java
   XposedHelpers.findAndHookMethod(
       "android.app.ApplicationPackageManager",
       lpparam.classLoader,
       "queryIntentActivities", Intent.class, int.class,
       new XC_MethodHook() {
           @Override
           protected void afterHookedMethod(MethodHookParam param) {
               Object r = param.getResult();
               if (!(r instanceof List)) return;
               for (Object item : (List<?>) r) {
                   if (!(item instanceof ResolveInfo)) continue;
                   ResolveInfo info = (ResolveInfo) item;
                   if (info.activityInfo != null
                           && "com.android.vending".equals(
                               info.activityInfo.packageName)
                           && info.activityInfo.applicationInfo != null) {
                       info.activityInfo.applicationInfo.flags &=
                           ~ApplicationInfo.FLAG_SYSTEM;
                   }
               }
           }
       });
   ```

Do **not** add a fake Play Store `PackageInfo` visibility hook to Wallet. That
was a microG-era workaround; exposing synthetic `com.android.vending` info
without valid signing info causes `GoogleSignatureVerifier` failures in Wallet.
Also disable LSPosed FakeGapps and clear its scope rows; official Google-signed
packages make signature spoofing unnecessary.

Normal LSPosed installation works for the Wallet and launcher scopes. If your
module also hooks `system_server`/SystemUI, note that on this ROM LSPosed
rewrites module `apk_path` to `/data/app/...`, which `system_server` cannot
read early in boot. In that case keep the APK at a root-readable path (for
example `/data/adb/<module>.apk`), update `modules.apk_path` in
`/data/adb/lspd/config/modules_config.db`, and add a Magisk `post-fs-data.sh`
script using a static `sqlite3` binary to restore that path before `lspd`
starts. Back up the DB first. For a Wallet+launcher-only module this workaround
is usually unnecessary.

Never kill or restart `lspd` manually after changing scope: it caches scope in
memory, and restarting it by hand can break system_server hooks and mount tmpfs
over `/data/resource-cache`, crashing `idmap2d`. Reboot cleanly after scope
changes.

### C. Play Store background-tuning boot script

If you want Play Store restricted after boot, create a Magisk module
`service.sh` that waits for `sys.boot_completed=1` and applies:

```sh
#!/system/bin/sh
while [ "$(getprop sys.boot_completed)" != "1" ]; do sleep 2; done
cmd appops set --user 0 com.android.vending RUN_ANY_IN_BACKGROUND ignore
cmd appops set --user 0 com.android.vending RUN_IN_BACKGROUND ignore
PS_UID=$(dumpsys package com.android.vending | grep -m1 'userId=' \
  | sed 's/.*userId=\([0-9]*\).*/\1/')
cmd netpolicy remove restrict-background-whitelist "$PS_UID"
cmd netpolicy add restrict-background-blacklist "$PS_UID"
```

App Standby bucket commands are no-ops on this ROM (`mAppIdleEnabled=false`);
AppOps and network policy are the effective controls. You can also apply these
commands manually once.

### D. Integrity verification and optional auto-refresh

You need some way to verify Play Integrity while setting up. The simplest
manual option is to install the third-party Play Integrity API Checker app
(package `gr.nikolasspyr.integritycheck`) and check that BASIC, DEVICE, and
STRONG all pass. Note that Play Store may try to update it; for a manual check
that is harmless.

For unattended renewal of the keybox and PIF fingerprint, build two pieces:

1. **Probe app with an exported BroadcastReceiver.** It needs actions to:
   - Run a Play Integrity check and write a JSON verdict file in app files dir
     (readable by root), containing `deviceIntegrity` verdicts or an error.
     Create a Play Integrity token with `IntegrityManagerFactory.create(ctx)`
     and a nonce, then verify it. Either register your own Google Cloud project
     with Play Integrity API enabled and call Google's `decodeIntegrityToken`
     from your own backend, or reuse the default project trick by installing
     your app under package name `gr.nikolasspyr.integritycheck` and posting the
     token to a verification endpoint such as
     `https://integrity.1nikolas.dev/api/check?token=<token>` (third-party
     service; availability/privacy not guaranteed).
   - Validate a candidate `keybox.xml`: parse its certificate chain, verify it
     chains to the Google hardware attestation root, check leaf/chain validity
     dates, optionally check Google attestation revocation status, and write a
     JSON result with `ok` and `min_days_left`.
   - Post/clear a notification for refresh failures or near-expiry keyboxes
     (or simply log to a status file).

   Test the receiver with `am broadcast` while the app is installed. Note that
   Data Saver blocks background network for this app; temporarily add its UID
   to `cmd netpolicy add restrict-background-whitelist <probe-uid>` while
   testing.

2. **Auto-refresh daemon script** in `/data/adb/service.d/` (runs as root at
   boot). Implement:

   - Wait for `sys.boot_completed=1`, then
     `sys.user.0.ce_available=true`, then sleep ~45s.
   - Run a singleton loop (for example with `flock` on a lock file) every
     86400s. Support a manual trigger (for example a `trigger` argument that
     wakes the daemon or runs one cycle immediately).
   - At the start of each cycle:
     - Resolve probe UID from `stat -c %u /data/data/<probe-pkg>` and Play Store
       UID from `dumpsys package com.android.vending`.
     - Add those UIDs to `restrict-background-whitelist` only if absent, and
       remember which UIDs you added.
     - Add probe, Play Store, and GMS to
       `cmd deviceidle tempwhitelist -d 600000 <pkg>`.
     - Restore/remove only what you added at cycle end.
   - Download the keybox archive from
     `https://github.com/MeowDump/Integrity-Box/releases/download/archive/Megatron`
     and decode: base64-decode 10 times, `xxd -r -p`, then ROT13.
     Validate the candidate with your probe; if valid and different, back up
     the current `/data/adb/tricky_store/keybox.xml`, install the candidate,
     and sleep a few seconds. If no new candidate is installed, validate the
     current keybox and flag failure if it is invalid or has fewer than 2 days
     left.
   - Download `https://github.com/MeowDump/Integrity-Box/releases/download/archive/pixel.prop`.
     Validate it has `MANUFACTURER=Google`, a `FINGERPRINT` matching
     `google/...:user/release-keys`, a model/device, and
     `YYYY-MM-DD` `SECURITY_PATCH`. If its fingerprint differs and its security
     patch is not older than current, merge its build fields into
     `/data/adb/modules/playintegrityfix/custom.pif.prop` while preserving
     `spoofBuild`/`spoofProps`/`spoofProvider`/`spoofVendingFinger`, back up
     the old file, and run `/data/adb/modules/playintegrityfix/killpi.sh`.
   - Trigger a Play Integrity check via your probe, wait up to ~70s for its
     verdict, and require BASIC + DEVICE + STRONG. On failure, restore the
     previous keybox/PIF files and rerun `killpi.sh`. Write status/log files in
     a state directory such as `/data/adb/integrity_refresh/`.
   - Retry transient probe/validator timeouts: allow up to 4 attempts with a
     15s pause between attempts and ~45s wait per attempt. This handles the
     ~3-minute broadcast backlog after slow boot on the Kompakt, which
     otherwise causes false keybox validation failures.
   - Notify the user on failure or keybox expiry under 2 days with no newer
     keybox; clear the notification on success.

The auto-refresh and notification app is optional for initial setup. At minimum
know the keybox and Canary fingerprint expiry dates and refresh them manually
when Play Integrity starts failing.

---

## Step 0 — Verify the clean rooted baseline

Use `KOMPAKT` as the adb target (for example the device's USB/TCP endpoint on
port 5555). Every privileged command below runs through Magisk `su`.

```sh
KOMPAKT=<kompakt-ip>:5555
adb -s "$KOMPAKT" shell getprop ro.build.version.release   # 12
adb -s "$KOMPAKT" shell getprop ro.build.version.sdk       # 31
adb -s "$KOMPAKT" shell su -c 'id'
adb -s "$KOMPAKT" shell su -c 'magisk -v'
adb -s "$KOMPAKT" shell su -c 'ls /data/adb/modules'
```

Confirm microG/FakeGapps/FakeStore are not present:

```sh
adb -s "$KOMPAKT" shell su -c 'pm list packages | grep -E "google.android.gms|android.vending|google.android.gsf|fakegapps|aurora"'
adb -s "$KOMPAKT" shell su -c 'dumpsys package com.google.android.gms | grep -E "versionName|codePath"'
```

Enable Zygisk in Magisk and install/enable LSPosed. A reboot is normally needed
after changing Magisk Zygisk settings.

---

## Step 1 — Build and install the Google packages module

Prepare the module tree from component A above, then install and reboot:

```sh
adb -s "$KOMPAKT" shell su -c 'mkdir -p /data/adb/modules/kompakt_gapps'
adb -s "$KOMPAKT" push <local>/kompakt_gapps/. /data/adb/modules/kompakt_gapps/
adb -s "$KOMPAKT" shell su -c 'chmod -R 755 /data/adb/modules/kompakt_gapps; chmod 644 /data/adb/modules/kompakt_gapps/module.prop; find /data/adb/modules/kompakt_gapps/system -type f -exec chmod 644 {} +'
adb -s "$KOMPAKT" reboot
```

Unlock the device after reboot and verify the packages are mounted:

```sh
adb -s "$KOMPAKT" shell su -c 'pm path com.google.android.gms'
adb -s "$KOMPAKT" shell su -c 'pm path com.google.android.gsf'
adb -s "$KOMPAKT" shell su -c 'pm path com.android.vending'
adb -s "$KOMPAKT" shell su -c 'dumpsys package com.google.android.gms | grep -m2 versionName'
adb -s "$KOMPAKT" shell su -c 'dumpsys package com.android.vending | grep -m2 versionName'
```

Confirm the configurator overlay is active and GMS has
`WRITE_DEVICE_CONFIG`:

```sh
adb -s "$KOMPAKT" shell su -c 'cmd overlay list | grep -i DeviceConfigurator'
adb -s "$KOMPAKT" shell su -c 'dumpsys package com.google.android.gms | grep -i WRITE_DEVICE_CONFIG'
```

### 1.1 Apply runtime permissions

Grant GMS/GSF/Play Store runtime permissions from the NikGapps
default-permissions list. GMS needs the phone permission group for Wallet; the
categories needed are contacts, phone, SMS, location, camera, microphone, and
storage. Example shape:

```sh
adb -s "$KOMPAKT" shell su -c 'pm grant com.google.android.gms android.permission.READ_PHONE_STATE'
adb -s "$KOMPAKT" shell su -c 'pm grant com.google.android.gms android.permission.READ_CONTACTS'
# ... apply the needed permissions for com.google.android.gms,
#     com.google.android.gsf, and com.android.vending from the extracted
#     NikGapps default-permissions XML
```

If a permission cannot be granted with `pm grant`, put it in the privapp
allowlist / default-permissions XML. Re-check grants after any module or system
update that resets them.

### 1.2 Let Play Store update the apps into `/data/app`

PIFork unmounts Magisk mounts from GMS/Play Store processes, so official-signed
copies of GMS/GSF/Play Store must also live as data-app updates in `/data/app`;
the system bases in `product` alone are not enough once PIFork's process-level
unmount is active.

Let Play Store auto-update (working baseline produced GMS 26.49.34 / 190400 and
Play Store 55.1.15 in `/data/app`, and updated GSF as a data app). Verify:

```sh
adb -s "$KOMPAKT" shell su -c 'pm path com.google.android.gms'
adb -s "$KOMPAKT" shell su -c 'pm path com.google.android.gsf'
adb -s "$KOMPAKT" shell su -c 'pm path com.android.vending'
```

You want the active code path to resolve to `/data/app/...` for these packages
(or at least confirm the updated data-app install exists alongside the system
base). Do not `pm clear` GMS/GSF/Play Store or remove the `/data/app` updates
without reinstalling them.

---

## Step 2 — Install and configure PIFork and TrickyStore

### 2.1 PlayIntegrityFork

Install PlayIntegrityFork v19 as a Magisk module (for example under
`/data/adb/modules/playintegrityfix`), reboot, then edit
`/data/adb/modules/playintegrityfix/custom.pif.prop` with a current
Google-signed fingerprint. The known-working baseline was Pixel 6a Canary:

```ini
MANUFACTURER=Google
MODEL=Pixel 6a
FINGERPRINT=google/bluejay_beta/bluejay:CANARY/ZP11.261120.006/17159518:user/release-keys
ID=ZP11.261120.006.A1
DEVICE_INITIAL_SDK_INT=32
SECURITY_PATCH=2026-12-05
spoofBuild=1
spoofProps=1
spoofProvider=0
spoofVendingFinger=1
```

Also include the accompanying PIF image fields matching that fingerprint
(BRAND/PRODUCT/DEVICE/RELEASE etc. from the PIFork example or current
`pixel.prop`). Notes:

- Canary fingerprints expire; the baseline above was valid until roughly
  2027-01-26. Refresh when attestation fails.
- PIFork's process unmount is why Step 1.2 needs `/data/app` copies.
- Apply changes with the module's `killpi.sh` or a reboot.

### 2.2 TrickyStore and keybox

Install TrickyStore as a Magisk module. Put a valid RKP keybox at
`/data/adb/tricky_store/keybox.xml` and target the Google processes in
`/data/adb/tricky_store/target.txt`:

```text
com.google.android.gms!
com.android.vending!
```

The `!` suffix is generation mode; the Kompakt reports `teeBroken=true`, so the
keybox must be handled in that mode. A valid keybox can be obtained from the
MeowDump Integrity-Box `archive/Megatron` release and decoded as described in
component D. The baseline keybox leaf expired around 2027-01-02; refresh before
expiry or when `MEETS_STRONG_INTEGRITY` fails. Keep the file mode readable
(`644`).

---

## Step 3 — Build, install, and configure the LSPosed module

Build the module described in component B. Install the APK, then enable it and
set scopes in LSPosed (typically LSPosed Manager). Scopes needed for
tap-to-pay:

- `com.google.android.apps.walletnfcrel` — Wallet chime hook only.
- `com.mudita.launcher` — Play Store launcher visibility.
- Only add `android`/`system`/`com.android.systemui` if you also implement
  other hooks; they are not needed for payments.

Disable LSPosed FakeGapps and clear its scope rows. Do not add any fake Play
Store visibility hook to Wallet.

If you add system_server-scope hooks and hit the early-boot `/data/app` issue,
keep the module APK at a stable root-readable path, update the LSPosed DB
`apk_path`, and restore it via a Magisk `post-fs-data.sh` as described in
component B. Reboot cleanly to load scope changes; never kill `lspd` manually.
After reboot, check the LSPosed log for the module loading into the Wallet
process and the Wallet chime hook line.

### 3.1 Wallet chime setting

The module reads `Settings.Global` key `wallet_chime_muted` (default `1` =
muted). To toggle from root:

```sh
adb -s "$KOMPAKT" shell su -c 'settings put global wallet_chime_muted 1'  # 1 muted, 0 audible
adb -s "$KOMPAKT" shell su -c 'settings get global wallet_chime_muted'
```

If you build a settings app for it, declare `WRITE_SECURE_SETTINGS` and grant
it with `pm grant <your-package> android.permission.WRITE_SECURE_SETTINGS`.
Changes apply on the next payment without restarting Wallet.

---

## Step 4 — Install and configure Google Wallet, then enable NFC payment

1. Open Play Store (now visible via your launcher hook), sign in with the
   desired Google account, and let GMS/GSF/Play Store updates settle.
2. Install Google Wallet (`com.google.android.apps.walletnfcrel`) from Play
   Store.
3. Open Wallet, sign in, and add a supported card. Issuer verification may
   require an SMS or app confirmation; complete it.
4. Enable NFC and confirm the default payment service:

```sh
adb -s "$KOMPAKT" shell su -c 'svc nfc enable'
adb -s "$KOMPAKT" shell su -c 'settings get secure nfc_payment_default_component'
```

Expected value:

```text
com.google.android.gms/.tapandpay.hce.service.TpHceService
```

If it is empty/wrong, set it from Wallet's "Set up tap to pay" flow or the
system NFC payment settings. As root you can set the secure setting directly,
but first verify the component exists in the installed GMS (the component name
has been stable for the GMS versions above):

```sh
adb -s "$KOMPAKT" shell su -c 'settings put secure nfc_payment_default_component com.google.android.gms/.tapandpay.hce.service.TpHceService'
```

If a custom runtime NFC configuration/profile is active, restore stock NFC
configuration before testing Wallet.

---

## Step 5 — Verify Play Integrity and deploy auto-refresh

Before testing payment, confirm the full integrity verdict with your probe or
the Play Integrity checker app: it must show `MEETS_BASIC_INTEGRITY`,
`MEETS_DEVICE_INTEGRITY`, and `MEETS_STRONG_INTEGRITY`. If Data Saver is
enabled, whitelist the probe UID temporarily with
`cmd netpolicy add restrict-background-whitelist <probe-uid>` for the check,
then remove it.

If you built the auto-refresh probe + daemon from component D, deploy the
script into `/data/adb/service.d/` and make it executable (choose a name, for
example `99-integrity-refresh.sh`):

```sh
adb -s "$KOMPAKT" push <local>/99-integrity-refresh.sh /data/adb/service.d/99-integrity-refresh.sh
adb -s "$KOMPAKT" shell su -c 'chmod 755 /data/adb/service.d/99-integrity-refresh.sh'
```

Run one cycle manually or reboot and inspect the status/log files you chose.
Confirm the temporary Data Saver whitelist and Doze tempwhitelist entries are
removed at cycle end and that the probe verdict still contains all three
verdicts.

---

## Step 6 — Background/Doze settings needed for Wallet reliability

The Kompakt is battery-sensitive. Stock GMS power-whitelist entries cause
excessive idle drain, while over-restricting GMS breaks payments and
notifications. Apply:

- Remove GMS from the **full system Doze whitelist**:

  ```sh
  adb -s "$KOMPAKT" shell su -c 'cmd deviceidle sys-whitelist -com.google.android.gms'
  ```

  This persists in `/data/system/deviceidle.xml` as
  `<un-wl n="com.google.android.gms" />`. GMS/GSF remain in the `except-idle`
  list like Play Store.

- Keep Wallet, Play Store, and GMS free of AppOps background restrictions and
  user Doze whitelist entries. Keep GMS's UID in the Data Saver
  restrict-background whitelist so FCM can use network during maintenance
  windows:

  ```sh
  adb -s "$KOMPAKT" shell su -c 'cmd netpolicy list restrict-background-whitelist'
  adb -s "$KOMPAKT" shell su -c 'cmd netpolicy add restrict-background-whitelist <gms-uid>'
  ```

  Compute UIDs from `dumpsys package`/`stat -c %u /data/data/<pkg>`; they change
  on reinstall. Do not permanently whitelist the integrity probe or Play Store.

- Play Store background tuning: remove
  `allow-in-power-save-except-idle package="com.android.vending"` from
  `/product/etc/sysconfig/google.xml` via the module overlay, and either run
  the boot script from component C or apply its AppOps/netpolicy commands
  manually.

Verify with:

```sh
adb -s "$KOMPAKT" shell su -c 'dumpsys deviceidle whitelist'
adb -s "$KOMPAKT" shell su -c 'cmd netpolicy get restrict-background'
```

Tradeoff: with this policy, background notifications from GMS-backed apps may
be delayed until Doze maintenance windows rather than arriving in real time.

---

## Step 7 — End-to-end verification checklist

Run these in order and do not proceed past a failed check:

1. **Packages**
   - `pm path com.google.android.gms`, `com.google.android.gsf`, and
     `com.android.vending` resolve.
   - Data-app updates exist as expected once Play Store has updated.
   - microG/FakeGapps not present/enabled.
2. **GMS configuration**
   - DeviceConfiguratorOverlay enabled; GMS has `WRITE_DEVICE_CONFIG`.
   - Runtime permissions granted (phone/contacts/etc.).
   - Play Store icon visible in Mudita launcher.
3. **Integrity**
   - Probe verdict has BASIC + DEVICE + STRONG.
   - If using auto-refresh: cycle returns OK and restores Data Saver/Doze
     temporary whitelists.
4. **Wallet**
   - Opens without "Failed to load accounts"; signed in.
   - Card list/add flow works; issuer verification complete.
   - LSPosed log shows your Wallet chime hook loaded; chime behavior matches
     `wallet_chime_muted`.
5. **NFC/payment**
   - NFC is on.
   - `settings get secure nfc_payment_default_component` equals
     `com.google.android.gms/.tapandpay.hce.service.TpHceService`.
   - Stock NFC configuration is active.
6. **Real tap**
   - Tap the Kompakt at a payment reader. Confirm the transaction posts.

---

## Troubleshooting map

| Symptom | Likely cause / action |
| --- | --- |
| Wallet opens but says unavailable/error 19, cards UI fails | Missing/inactive DeviceConfiguratorOverlay (GMS not `config_deviceConfiguratorPackageName`), missing `WRITE_DEVICE_CONFIG`, or missing GMS data-app update. Fix the RRO, permissions, and ensure `/data/app` GMS is installed. |
| Wallet cannot list or add cards ("Not yet supported"/"Not yet implemented") | Still on microG or another non-official GMS; replace with official Google-signed GMS/GSF/Play Store and re-sign in. |
| `GoogleSignatureVerifier` errors in Wallet | FakeGapps still enabled, or a fake-Play-Store visibility hook is scoped to Wallet. Disable FakeGapps, clear that scope row, reboot; keep Wallet scope to the chime hook. |
| Play Integrity BASIC only, or DEVICE/STRONG fail | Expired keybox or PIF fingerprint, changed Google backend, or PIFork unmounted the system base leaving no `/data/app` update. Refresh keybox/fingerprint and verify data-app updates. |
| Auto-refresh fails right after boot with validator timeout | Slow boot broadcast backlog; your daemon should retry 4x with 15s pauses and sleep ~45s after boot/CE unlock. Confirm the probe receiver is installed and not force-stopped. |
| Chime hook not loaded | Wallet scope missing in LSPosed, module not loaded, or `apk_path` changed after app install. Fix scope/path and reboot; never kill `lspd` manually. |
| NFC tap does nothing | NFC off, default payment component unset/wrong, custom runtime NFC profile active, or GMS tap-and-pay disabled. Restore stock NFC configuration, set component, enable NFC. |
| Play Store hidden in launcher | LSPosed launcher hook not enabled/scoped to `com.mudita.launcher`, or hook error. Check LSPosed log. |
| Background notifications delayed | Expected result of Doze/AppOps tuning; GMS is except-idle with Data Saver whitelist, not full Doze whitelisted. Adjust only with the battery tradeoff in mind. |

---

## Clean-start versus rooted-with-microG conversion

The known-working device started rooted with microG. Before official GMS
worked, microG's `PayService` reached the Wallet main screen but could not list
or add cards, and microG-era signature/package-visibility spoofing (FakeGapps
and a fake Play Store package visibility hook) was in use. That detour is not
needed on a clean rooted MuditaOS start:

- Do not install microG, FakeGapps, or FakeStore.
- Do not apply a fake Play Store package-visibility hook to Wallet.
- Install official GMS/GSF/Play Store via the module built in component A from
  the start.
- Sign in fresh to Play Store and Wallet; microG accounts and credentials do
  not carry over.

If converting an existing rooted-with-microG device, remove/disable the microG
`com.google.android.gms` package and FakeGapps/FakeStore before installing the
Google packages module, clear leftover microG accounts, then follow Steps 1–7.
Expect previous microG accounts to be gone and Google sign-in to be required
again.
