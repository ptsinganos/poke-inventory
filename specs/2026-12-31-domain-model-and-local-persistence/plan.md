# Implementation Plan: Domain Model and Local Persistence

## Task Group 1: Domain rules and contracts

1. Define models, local IDs, verification states and order-independent variant equality. (R1–R2)
2. Define inventory and preference contracts and implement the critical use cases. Specify invalid quantity, overflow, missing records and identity collisions as explicit failures. Return a distinct collision result without writing changes so Phase 3 can offer an explicit merge. (R3, R6)
3. Cover identity and quantity rules with JVM tests. (R1–R3)

## Task Group 2: Room and application composition

1. Configure Room and schema export using centralized Gradle versions. Add entities, foreign keys, uniqueness constraints, DAOs and preference storage. (R2, R4–R6)
2. Implement explicit mappings and repositories. Wrap compound writes and read-modify-write increments in transactions; preserve unrelated holdings when editing or deleting. Wire the repositories with Hilt without adding UI. (R3–R4, R6)

## Task Group 3: Migration and verification

1. Document schema history and migration registration. If no prior production schema exists, use a documented test-only legacy schema and explicit migration to the current schema; do not ship an artificial production upgrade path. (R5)
2. Run the [validation plan](validation.md), retain existing PR checks, and record device/API, commands, outcomes and any skipped checks. (R1–R6)
