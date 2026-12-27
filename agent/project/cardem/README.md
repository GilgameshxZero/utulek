# cardem

E-ink-friendly Android UI for the Kompakt NFC card-emulation backend
(`/data/adb/nfc_cards/cardctl`). It lists the **Stock** NFC profile and any
saved card profiles, switches the active profile through root, and can add new
profiles (name, UID, ATQA, SAK).

The **WeWork** profile (`UID 3C536508`, `ATQA 0400`, `SAK 28`) is preloaded. It
uses the proven SN220U configuration: patched `libnfc-nci.so` requests
`LA_SEL_INFO=0x28`, `LI_A_RATS_TB1=0x40`, and default listen routing goes to
the host.

## Boot behavior

Profiles are runtime bind mounts, but the selected profile name persists in
`/data/adb/nfc_cards/active_name`. A Magisk `service.d` script,
`/data/adb/service.d/98-cardem-restore.sh`, runs after boot and calls
`cardctl boot`, restoring the pre-boot profile (Stock or a saved card profile).
No Magisk module overlays `/system` or `/vendor`.

## Requirements

- Root (Magisk) granted to `com.gilgamesh.cardem`.
- Backend at `/data/adb/nfc_cards/cardctl`, with `/data/adb/nfc_cards/nfcbind`
  (bind-mount helper; source in `../nfc_card_emulator/nfcbind.c`),
  `/data/adb/service.d/98-cardem-restore.sh` (boot restore script; source in
  `../nfc_card_emulator/98-cardem-restore.sh`),
  `/data/adb/nfc_cards/original_libnfc-nci.so` (stock lib), and
  `/data/adb/nfc_cards/libnfc-nci.28.so` (SAK-28 patched lib).

## Build

```sh
./dev.sh                  # 10.8.58.57:5555 by default
```

Release build:

```sh
export JAVA_HOME=/home/gilgamesh/main.syncthing/utulek/agent/.obj/toolchain/jdk21/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=/home/gilgamesh/main.syncthing/utulek/agent/.obj/toolchain/android-sdk
export GRADLE_USER_HOME=/home/gilgamesh/main.syncthing/utulek/agent/.obj/gradle-home
export CARDEM_SIGNING_PROPERTIES="$PWD/../sms2maildir/.signing/signing.properties"
./gradlew --project-cache-dir .obj/gradle-project-cache \
  :app:publishReleaseApk --offline -x lintVitalAnalyzeRelease -x lintVitalRelease
```

Artifacts: `.bin/cardem-debug.apk`, `.bin/cardem-release.apk`.
Build intermediates stay under `.obj/`.
