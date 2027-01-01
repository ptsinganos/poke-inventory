# Implementation Plan: Manual Inventory Management

## Task Group 1: Domain and persistence

1. Reuse Phase 2 creation, identity, quantity, and preference contracts; add only the operations needed by [R1](requirements.md#scope) and R3–R6.
2. Keep ordinary identity edits collision-safe. Add an explicit merge operation that transactionally rechecks the confirmed source and destination, validates the sum, updates the destination, and removes the source (R3–R4).
3. Delete the holding and capture its restoration data atomically. Restore only if its identity remains free. Enforce a one-shot Undo with an injectable monotonic clock for deadline tests (R5–R6).

## Task Group 2: Collection UI

1. Wire the collection feature through the app composition root. Observe local holdings and expose loading, empty, content, and error states (R2, R6).
2. Build create and edit forms with input validation and remembered defaults. Show explicit printing selection and merge confirmation where applicable (R1, R3–R4).
3. Add deletion confirmation and a timed Undo action. Retain its deadline through rotation in presentation state. Show actionable feedback for rejected writes, stale previews, and failed restores (R4–R6).
4. Externalize UI strings and verify accessibility semantics for list rows, forms, dialogs, and Undo (R2, R5).

## Task Group 3: Validation and cleanup

1. Run the [validation plan](validation.md) and record pass, failure, and skip results.
2. If a schema change is necessary, preserve existing data through a tested migration (R6). Do not add unrelated infrastructure.
