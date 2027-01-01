# PokeInventory

A local-first Android app for managing a Pokémon TCG collection. The current
build supports manual inventory management in a Compose collection list.
Create a provisional printing or add copies to an explicitly selected local
printing, edit holdings, confirm merges, and undo deletion for ten seconds.
Inventory is stored in Room and does not require network or camera access.

## Build from a clean checkout

- Use JDK 17 (CI uses Eclipse Temurin). Set `JAVA_HOME` if needed.
- Set `ANDROID_HOME` to the SDK directory and install the platform and build
  tools with the [Android CLI](https://developer.android.com/tools/agents/android-cli).
  Review and accept the Android SDK licenses as prompted:

  ```sh
  android sdk install platforms/android-37.2 build-tools/36.0.0 platform-tools
  ```

- Use the checked-in wrapper; no system Gradle is required. The first build
  needs internet access for dependency downloads.

```sh
./gradlew :app:assembleDebug
./gradlew --continue :domain:test :core:common:test :data:test \
  :feature:test :testing:test :app:testDebugUnitTest :app:lintDebug spotlessCheck
```

These are the CI commands. Apply formatting locally with
`./gradlew spotlessApply`. Use `gradlew.bat` instead of `./gradlew` on Windows.
The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`.

The wrapper pins Gradle 9.9.4. The [version catalog](gradle/libs.versions.toml)
pins AGP 9.5.3, Kotlin and its Compose compiler 2.4.21, Compose BOM 2026.12.00,
Hilt 2.61, KSP 2.3.16, Room 2.8.4, Spotless 8.12.0, and ktlint 1.8.0. The minimum SDK
is API 29; the compile SDK is Android 17 QPR2 (37.2). The target SDK is API 36,
the [Google Play requirement for new apps and updates as of August 2026](https://developer.android.com/google/play/requirements/target-sdk).
Recheck that policy before release.

## Module boundaries

| Module | Responsibility | Allowed production project dependencies |
| --- | --- | --- |
| `:app` | Android launcher, Compose shell, Hilt composition root | `:domain`, concrete data and infrastructure, and `:feature` |
| `:domain` | Pure Kotlin business rules and contracts | None |
| `:core:common` | Shared non-domain primitives | None |
| `:core:database` | Room database, DAOs, entities, and schema history | None |
| `:data:inventory` | Inventory and preference repositories, domain mappings | `:domain`, `:core:database` |
| `:data` | JVM scaffold retained for the existing build checks | None |
| `:feature` | Collection and manual inventory presentation | `:domain`, never concrete data implementations |
| `:testing` | Shared test fixtures and utilities | None in Phase 1; consume only from test configurations |

For device tests and the process-restart smoke test, see the
[manual inventory validation record](specs/2026-12-31-manual-inventory-management/validation-results.md).

## Contributing and CI

Create a short-lived branch from the default branch, keep changes scoped to
the relevant spec, run the local checks above, and open a pull request.
Include validation results and any skipped checks in the PR. Do not commit
build outputs, local SDK settings, credentials, or signing keys.

On the PR's **Checks** tab, open **Android CI** to inspect build and test
logs. On the corresponding Actions run summary, download and extract the
`pokeinventory-debug` artifact. To smoke test it on an API 29 device with
networking disabled, run `adb install -r app-debug.apk`, open PokeInventory,
and verify that the title appears with no permission or setup prompts.

### Default-branch protection (repository administrator)

1. Open a passing PR so GitHub registers the **Android quality gates** check
   from the **Android CI** workflow.
2. Under **Settings → Rules → Rulesets**, create an active branch ruleset
   targeting the default branch (or update its branch protection rule).
   Require a pull request and require status checks before merging. Select
   **Android quality gates** from GitHub Actions and avoid bypasses for
   normal contributors.
3. On a disposable PR, introduce an unformatted Kotlin change and confirm
   the failing check blocks merging. Correct it, confirm the block clears,
   and record the run links and artifact/device results in the feature
   validation record.
