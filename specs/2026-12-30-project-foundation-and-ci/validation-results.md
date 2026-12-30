# Phase 1 validation results

- Date: 2026-12-30.
- Revision: uncommitted Phase 1 implementation based on `7a8aae0`.
- Host: Linux x86-64, OpenJDK 17.0.18, Gradle 9.9.4, AGP 9.5.3,
  Android SDK 37.2 revision 2, Build Tools 36.0.0. See the root README
  and version catalog for the CI commands and remaining versions.
- Local validation artifact: `app-debug.apk`, SHA-256
  `fa7fa31c48f0fe909ba0d7ce76bbf4a8dd3817bff0bb40bb4dcb23e866ee22ba`.

| Requirement | Verification | Result |
| --- | --- | --- |
| R1, R3 | `./gradlew :app:assembleDebug` from a fresh copy without project build state | Passed. Produced `app/build/outputs/apk/debug/app-debug.apk`; `apksigner verify` passed. `aapt dump badging` confirmed the launcher, title, min SDK 29, and target SDK 36. The only requested permission is AndroidX's internal signature-level receiver permission; there is no network or runtime permission in the APK. |
| R1 | Kotlin 2.5.0 compatibility probe in a disposable copy | `:app:hiltJavaCompileDebug` rejected Kotlin 2.5 metadata with Hilt 2.61. The project uses the validated Kotlin 2.4.21 toolchain. |
| R2 | `:domain:compileKotlin`, `:domain:test`, and `:domain:dependencies --configuration compileClasspath`; inspect project declarations | Domain compile and test were `NO-SOURCE`. The compile classpath contains Kotlin stdlib and its transitive annotations only. No inter-project dependency edges, including no production use of `:testing`. |
| R3 | Install with `adb install -r`, launch with `adb shell am start -W`, and inspect with `adb shell uiautomator dump` on `poke-phase1-api29` (Android 10 x86-64) | Passed after retrying the software emulator. Installation succeeded, airplane mode was on with no default network, and the foreground Compose hierarchy showed “PokeInventory” with no permission or setup prompt. `am start -W` timed out waiting for the slow emulator, but the subsequent UI dump confirmed the screen rendered. |
| R4 | Documented unit-test, lint, and formatting command | Passed in the fresh copy. Lint reported zero errors and five warnings (target API, newer Kotlin, and launcher icon); Spotless passed. All five JVM test tasks and `:app:testDebugUnitTest` reported `NO-SOURCE`; no product behavior was tested by those tasks. |
| R4 | Deliberate formatting violation in a disposable copy, `./gradlew spotlessCheck` | Rejected the unformatted source and exited nonzero. |
| R4 | Deliberately failing JUnit test in a disposable copy, `./gradlew :domain:test` | The expected assertion failed and Gradle exited nonzero. The probe is not part of the implementation. |
| R4 | `actionlint .github/workflows/android-ci.yml` | Passed locally. |
| R4 | GitHub PR and published artifact | [PR #1](https://github.com/ptsinganos/poke-inventory/pull/1) passed **Android quality gates** in [run 52716650354](https://github.com/ptsinganos/poke-inventory/actions/runs/52716650354). Downloaded `pokeinventory-debug`; `apksigner verify` passed for `app-debug.apk` (SHA-256 `4ff3f8c2dde9667f8a4a3271c1fc6f84dadb7bd4cb57e2971a576acadc6f86e3`). The downloaded APK installed cleanly on the API 29 emulator with no default network, and the foreground UI hierarchy showed “PokeInventory”. The launch wait timed out on the software emulator, but the subsequent UI dump verified the screen. |
| R4 | Required-check enforcement | Passed with the active [Protect main ruleset](https://github.com/ptsinganos/poke-inventory/settings/rules/30877950). On [disposable PR #2](https://github.com/ptsinganos/poke-inventory/pull/2), the deliberate formatting failure caused [CI to fail](https://github.com/ptsinganos/poke-inventory/actions/runs/52717754948) and GitHub reported `BLOCKED`. Reverting the formatting violation restored a [passing check](https://github.com/ptsinganos/poke-inventory/actions/runs/52718279756) and GitHub reported `CLEAN`. The PR was closed without merging. |
