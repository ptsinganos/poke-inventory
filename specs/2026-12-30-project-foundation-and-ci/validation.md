# Validation Plan: Project foundation and CI

## Automated Tests

### Unit Tests

- **R2, R4:** Run `./gradlew :domain:test` independently and run the JVM and Android debug unit-test tasks through the documented CI command. Confirm failures propagate to the required check. Report any `NO-SOURCE` tasks separately; they do not prove behavior was tested.

### Integration Tests

- **R1, R3, R4:** From a clean checkout with only documented prerequisites, run the wrapper command for `:app:assembleDebug` and the documented lint and formatting commands. Require successful exit codes and a debug APK.
- **R2:** Run `./gradlew :domain:compileKotlin` independently. Inspect the domain compile classpath and project dependencies; confirm that domain has no Android or infrastructure dependencies, features do not depend on data implementations, testing is not on production classpaths, and the module graph is acyclic.
- **R4:** Open a pull request and confirm that build, unit tests, lint, and formatting verification run and report results. Download the published debug APK and confirm it is installable.

## Manual Verification

1. **R3:** Install the debug APK on an API 29 device or emulator. With networking disabled, launch the app and confirm it displays “PokeInventory” without crashing, requesting permissions, or requiring setup.
2. **R4:** Verify required checks in the default-branch ruleset or branch protection. Use a disposable PR with a deliberate formatting failure to confirm that the required check blocks a normal merge. Restore passing checks and verify that the CI block clears. If repository permissions prevent verification, record it as blocked, not passed.
3. **R1–R4:** Record the tested revision, toolchain, commands, device/API, workflow run, artifact, and pass/fail/blocked results.

## Regression Testing

- Re-run the documented build and quality gates after build configuration or dependency changes. Recheck the dependency graph when module edges change.
- Repeat the offline launch smoke test after changes to the application startup or dependency injection wiring.
