#!/usr/bin/env bash
# Fast emulator iteration: debug build (release-signed), install, relaunch.
set -euo pipefail
cd "$(dirname "$0")"
DEVICE="${1:-10.8.40.48:5555}"
export JAVA_HOME=/home/gilgamesh/main.syncthing/utulek/agent/.obj/toolchain/jdk21/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=/home/gilgamesh/main.syncthing/utulek/agent/.obj/toolchain/android-sdk
export GRADLE_USER_HOME=/home/gilgamesh/main.syncthing/utulek/agent/.obj/gradle-home
export SMS2MAILDIR_SIGNING_PROPERTIES="$PWD/.signing/signing.properties"
./gradlew --project-cache-dir .obj/gradle-project-cache :app:publishDebugApk --offline
adb -s "$DEVICE" shell am force-stop com.gilgamesh.sms2maildir || true
adb -s "$DEVICE" install -r .bin/sms2maildir-debug.apk
adb -s "$DEVICE" shell am start -n com.gilgamesh.sms2maildir/.MainActivity >/dev/null
