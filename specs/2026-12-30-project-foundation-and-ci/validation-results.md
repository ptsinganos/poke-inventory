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
| R3 | Install and launch with `android run`, then inspect with `android layout` on `poke-phase1-api29` (Android 10 x86-64) | Installed with airplane mode on, Wi-Fi and data disabled, and no default network. Full smoke test blocked: the software-emulated device timed out and `android layout` lost the ADB channel before verification of the screen and prompts. |
| R4 | Documented unit-test, lint, and formatting command | Passed in the fresh copy. Lint reported zero errors and five warnings (target API, newer Kotlin, and launcher icon); Spotless passed. All five JVM test tasks and `:app:testDebugUnitTest` reported `NO-SOURCE`; no product behavior was tested by those tasks. |
| R4 | Deliberate formatting violation in a disposable copy, `./gradlew spotlessCheck` | Rejected the unformatted source and exited nonzero. |
| R4 | Deliberately failing JUnit test in a disposable copy, `./gradlew :domain:test` | The expected assertion failed and Gradle exited nonzero. The probe is not part of the implementation. |
| R4 | `actionlint .github/workflows/android-ci.yml` | Passed locally. |
| R4 | Actual GitHub PR, required-check enforcement, published artifact retrieval and installation | Blocked: no GitHub remote or repository-admin access in this checkout. Use the README procedure on the hosted repository. No workflow run or uploaded artifact verified. |
