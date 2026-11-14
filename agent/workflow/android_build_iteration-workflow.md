# Fast Android build/install iteration

Goal: seconds per iteration, not a minute. Measured on maildirt (Kotlin + Compose,
Gradle 8.9, R8 release).

## Rules

* Keep the Gradle daemon on. Do **not** pass `--no-daemon` while iterating; use
  it only for a final clean milestone build if desired.
* Add `--offline` once dependencies are cached.
* Iterate with the **debug** build (`:app:publishDebugApk`), not the release
  build. Debug skips R8; a real code change rebuilds in ~2–6 s warm.
* Only build release (`:app:publishReleaseApk`) for milestones/devices.
  R8 adds ~40–60 s.
* Do not run `clean`. Never clean between iterations.

## One-time project setup

In `app/build.gradle.kts`, sign the debug build with the release key when the
signing properties exist:

```kotlin
buildTypes {
    debug {
        if (hasReleaseSigning) {
            signingConfig = signingConfigs.getByName("release")
        }
    }
}
```

Why: same certificate means `adb install -r .bin/maildirt-debug.apk` replaces an
installed release build without uninstalling, so app-private config and stored
credentials survive. Without this, debug and release signatures differ and
iteration would wipe state.

Enable caching in `gradle.properties`:

```
org.gradle.caching=true
org.gradle.daemon=true
```

Keep artifact layout tasks configuration-cache-friendly by capturing plain
`File` values at configuration time, not `project`/`rootProject` inside
`doLast`. Project currently does not use Gradle configuration cache because the
installed JDK lacks `jlink` for `androidJdkImage`; don't enable it until that is
fixed.

## JDK

Use the full local JDK at
`.obj/toolchain/jdk21/usr/lib/jvm/java-21-openjdk-amd64` (extracted from
`openjdk-21-jdk-headless` plus `openjdk-21-jre-headless`). The system
`/usr/lib/jvm/java-21-openjdk-amd64` is JRE-only and has no `jlink`, which
makes Java compile tasks fail with `JdkImageTransform ... jlink does not exist`.

## Helper script

`project/<name>/dev.sh [device]` builds debug, force-stops, installs, relaunches.
Default device is the test emulator `10.8.40.48:5555`.

When installing an Android release, also mirror the APK to the archive:
`/home/gilgamesh/main.syncthing/monochrome/archive.syncthing/app/<name>-release.apk`
(for example `maildirt-release.apk`, `smsgatec-release.apk`).

```bash
./dev.sh                 # emulator
./dev.sh 10.8.58.57:5555 # only if a debug build is intended for that device
```

## Measured

* No change, warm daemon: ~1 s.
* One Kotlin change, debug: ~2–3 s build + ~2 s install.
* Cold debug build: ~40 s.
* Release publish: ~70 s (R8).
