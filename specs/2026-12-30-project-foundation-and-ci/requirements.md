# Requirements: Project foundation and CI

## Context

Establish the build and quality gates for [roadmap Phase 1](../roadmap.md#phase-1-----project-foundation-and-ci). Support the native Android and platform-independent domain goals in [mission §§2, 9](../mission.md) and the testing and delivery goals in [mission §§10–11](../mission.md).

## Scope

- **R1 — Reproducible build:** Create a Kotlin multi-module Gradle project with a checked-in wrapper. Centralize SDK, dependency, and plugin versions. Document clean-checkout prerequisites, commands, and branch and contribution conventions. (Mission §§2, 11.)
- **R2 — Module boundaries:** Establish `:app`, `:domain`, `:core:common`, `:data`, `:feature`, and `:testing`. Document their roles and allowed dependencies. Keep the graph acyclic, keep domain pure Kotlin, and prevent features from depending on concrete data implementations. Use `:testing` only for test support. (Mission §§2, 9–10.)
- **R3 — App shell:** Configure Hilt at the application boundary and launch a single Compose screen displaying “PokeInventory” from a string resource. Launch without permissions or network access. (Mission §§2, 7–8.)
- **R4 — Quality gates:** Establish Android Lint and Kotlin formatting checks. Run the debug build, unit tests, lint, and formatting verification on pull requests in GitHub Actions. Require those checks on the default branch and publish the debug APK from successful builds. (Mission §§10–11.)

## Out of Scope

- Defer navigation flows, inventory, persistence, scanning, catalogue integration, and import/export to later phases.
- Defer specialized submodules and their dependencies until needed. Exclude emulator-based CI tests, release signing, and distribution automation.

## Technical Constraints

- Follow [tech stack §§1–4, 12–15](../tech-stack.md). Use API 29 as the minimum, the latest stable compile SDK at initialization, and a centralized target SDK aligned with the documented Google Play policy. Select compatible stable tooling and document the chosen versions.
- Keep signing credentials and secrets out of source control. Do not introduce telemetry or unnecessary runtime dependencies.
