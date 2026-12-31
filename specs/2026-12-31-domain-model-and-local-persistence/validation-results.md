# Phase 2 validation results

| Requirements | Verification | Result |
| --- | --- | --- |
| R1–R3 | `./gradlew :domain:test` and `:domain:dependencies --configuration compileClasspath` | Passed: seven pure JVM tests and no Android or infrastructure dependencies on the domain compile classpath. |
| R2–R4, R6 | Installed `inventory-debug-androidTest.apk`; ran `adb shell am instrument -w io.github.ptsinganos.pokeinventory.data.inventory.test/androidx.test.runner.AndroidJUnitRunner` | Passed: four Room tests covering concurrent adds, exact-key edits and deletion, identity collision and move, rollback, and file-backed reopen. |
| R5 | `./gradlew :core:database:connectedDebugAndroidTest` | Passed: the test-only migration preserved the card, printing details, verification state, and two distinct condition holdings. Room validated the resulting schema. |
| R4, R6 | App restart smoke test below | Passed: both offline instrumentation stages used the app's Hilt bindings, and the read stage found the saved holding and preference pair after a force-stop. |
| Regression | Debug app and all three instrumentation APKs assembled; Phase 1 unit tasks, app and library lint, and `spotlessCheck` | Passed. Other Phase 1 unit tasks had no test sources. Existing PR checks are unchanged. |
| Regression | `android run` and `android layout` on API 29 | Passed: the PokeInventory title appeared without a setup or permission prompt. |
| Regression | `aapt dump permissions app/build/outputs/apk/debug/app-debug.apk` | No Internet or runtime permission was requested. |

See the [schema history](../../core/database/README.md) for the test fixture
and future migration registration.

Device: `poke-phase1-api29` (Android 10/API 29, x86-64). The Android CLI's
default emulator startup failed because KVM was unavailable. The SDK emulator
booted with software CPU emulation (`ANDROID_I_WANT_MY_TCG=yes`, `-accel off`).
Airplane mode was enabled and `dumpsys connectivity` reported no active
default network.
The emulator still had the Phase 1 CI-signed fixture installed. Its APK
matched the published Phase 1 validation hash; it was removed before
installing the locally signed debug APK.

## Reproducing validation

Run the Phase 1 build, JVM, lint and formatting commands in the root README.
Also run lint on the new Android libraries:

```sh
./gradlew :core:database:lintDebug :data:inventory:lintDebug
```

On a disposable Android device or emulator, turn on airplane mode and ensure
Wi-Fi and mobile data are off. Run the Room suites:

```sh
./gradlew :core:database:connectedDebugAndroidTest \
  :data:inventory:connectedDebugAndroidTest
```

To exercise the production Hilt bindings across an app process restart, build
and install both APKs on the same disposable device. The following test writes
sample data and changes the last-used preferences; do not run it on an
installation containing a real collection.

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
android install --apks=app/build/outputs/apk/debug/app-debug.apk
android install --apks=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
app_id=io.github.ptsinganos.pokeinventory
runner="$app_id.test/androidx.test.runner.AndroidJUnitRunner"
fixture="phase-2-restart-$(date +%s)"
adb shell am instrument -w -e restartStage write -e restartFixture "$fixture" "$runner"
adb shell am force-stop "$app_id"
adb shell am instrument -w -e restartStage read -e restartFixture "$fixture" "$runner"
android run --apks=app/build/outputs/apk/debug/app-debug.apk \
  --activity="$app_id.MainActivity"
android layout
```

Both instrumentation invocations should report `OK (1 test)`. The final
layout should show the PokeInventory title without a setup or permission
prompt. Do not clear app data between the two stages.
