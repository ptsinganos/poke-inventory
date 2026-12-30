# Implementation Plan: Project foundation and CI

## Task Group 1: Bootstrap the project

1. Select compatible stable Gradle, AGP, Kotlin, Compose, Hilt, SDK, and JDK versions. Add the Gradle wrapper and version catalog; centralize SDK settings and use shared conventions where they reduce duplication. ([R1](requirements.md#scope))
2. Register the six approved modules. Use JVM Kotlin for domain. Document allowed edges (`app` to feature/data as needed, feature to domain, data to domain/core, and test support only on test configurations); add only dependencies needed by the scaffold. ([R2](requirements.md#scope))
3. Add and register the Hilt application and launcher activity. Render the externalized app title on one Compose screen. ([R3](requirements.md#scope))

## Task Group 2: Establish quality gates

1. Configure Android Lint and a non-mutating Kotlin formatting check. Wire JVM and Android unit-test tasks without introducing placeholder business behavior or coverage quotas. ([R4](requirements.md#scope))
2. Add a pull-request workflow that runs debug assembly, unit tests, lint, and formatting verification. Give required checks stable names and upload the debug APK when assembly succeeds. ([R4](requirements.md#scope))
3. Document and configure required checks for the default branch with a repository administrator. Verify enforcement before marking the phase complete. ([R4](requirements.md#scope))

## Task Group 3: Document and verify

1. Document clean-checkout setup, exact local commands matching CI, module boundaries, contribution conventions, and artifact retrieval. ([R1, R2, R4](requirements.md#scope))
2. Execute the [validation plan](validation.md) and record evidence and blockers. ([R1–R4](requirements.md#scope))
