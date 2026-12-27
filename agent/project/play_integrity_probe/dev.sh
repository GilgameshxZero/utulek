#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME=/home/gilgamesh/main.syncthing/utulek/agent/.obj/toolchain/jdk21/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=/home/gilgamesh/main.syncthing/utulek/agent/.obj/toolchain/android-sdk
export GRADLE_USER_HOME=/home/gilgamesh/main.syncthing/utulek/agent/.obj/gradle-home
./gradlew --project-cache-dir .obj/gradle-project-cache :app:publishDebugApk --offline "$@"
