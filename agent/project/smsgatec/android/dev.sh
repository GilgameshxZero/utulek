#!/usr/bin/env bash
# Fast emulator iteration: debug build (release-signed), install, relaunch.
set -euo pipefail
cd "$(dirname "$0")"
DEVICE="${1:-10.8.40.48:5555}"
JDK_LOCAL="$(cd ../../.. && pwd)/.obj/toolchain/jdk21/usr/lib/jvm/java-21-openjdk-amd64"
if [ -x "$JDK_LOCAL/bin/javac" ]; then
    export JAVA_HOME="${JAVA_HOME:-$JDK_LOCAL}"
else
    export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}"
fi
export ANDROID_HOME=/home/gilgamesh/main.syncthing/utulek/agent/.obj/toolchain/android-sdk
export GRADLE_USER_HOME=/home/gilgamesh/main.syncthing/utulek/agent/.obj/gradle-home
export SMSGATEC_SIGNING_PROPERTIES="$PWD/.signing/signing.properties"
./gradlew --project-cache-dir .obj/gradle-project-cache :app:publishDebugApk --offline
adb -s "$DEVICE" shell am force-stop com.gilgamesh.smsgatec || true
adb -s "$DEVICE" install -r .bin/smsgatec-debug.apk
adb -s "$DEVICE" shell am start -n com.gilgamesh.smsgatec/.MainActivity >/dev/null
