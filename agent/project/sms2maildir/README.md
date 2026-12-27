# sms2maildir

Android app that copies incoming SMS messages into a configurable Maildir
directory on the phone, with a single e-ink-friendly settings screen.

## How it works

- A manifest `SMS_RECEIVED` receiver (`SmsReceiver`) reads every incoming SMS.
- The message is rendered as RFC 822 / UTF-8 text with From
  (`sender@<sender domain>`), To, Subject, Date, Message-ID, `X-SMS-Sender`,
  `X-SMS-Timestamp`, and the SMS body.
- The file is written to `<maildir>/tmp/`, fsynced, and atomically renamed into
  `<maildir>/new/`. `cur/` and `tmp/` are created if missing.
- If the maildir is unset, the storage permission is missing, or the write
  fails, the message is kept in the app's private `files/pending/` queue. The
  Settings screen shows the pending count and a **Retry pending** action.
- No internet permission and no network access are needed.

## Settings

- **Storage access** — grants `MANAGE_EXTERNAL_STORAGE` on Android 11+ (runtime
  storage permission on older versions).
- **Maildir directory** — target maildir path, e.g.
  `/storage/emulated/0/main.syncthing/monochrome/module/email/inbox.maildir`.
- **Test write** — verifies directory creation and writability without leaving a
  message behind.
- **To address** — value of the generated `To:` header (default
  `sms2maildir@localhost`).
- **Sender domain** — domain used in `From: <sender>@<domain>` (default
  `sms.local`).
- **SMS permission** — runtime `RECEIVE_SMS` permission.
- **Last SMS / Last result** — sender and outcome for the most recent message.
- **Queue** — appears when pending messages exist; retries them in order.

## Build

Fast emulator iteration (debug, release-signed):

```sh
./dev.sh                 # 10.8.40.48:5555
```

Release build:

```sh
export JAVA_HOME=/home/gilgamesh/main.syncthing/utulek/agent/.obj/toolchain/jdk21/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=/home/gilgamesh/main.syncthing/utulek/agent/.obj/toolchain/android-sdk
export GRADLE_USER_HOME=/home/gilgamesh/main.syncthing/utulek/agent/.obj/gradle-home
export SMS2MAILDIR_SIGNING_PROPERTIES="$PWD/.signing/signing.properties"
./gradlew --project-cache-dir .obj/gradle-project-cache \
  :app:publishReleaseApk --offline -x lintVitalAnalyzeRelease -x lintVitalRelease
```

Artifacts: `.bin/sms2maildir-debug.apk`, `.bin/sms2maildir-release.apk`.
Build intermediates stay under `.obj/`.

Unit tests: `./gradlew --project-cache-dir .obj/gradle-project-cache :app:testDebugUnitTest --offline`.
