# Validation Plan: Collection browsing and organization

## Automated Tests

### Unit Tests

- **R3:** Match name, set, and collector number independently, including Japanese text and trimmed mixed-case input. Verify blank queries, each filter, multi-attribute variant matching, combined filters and search, and clearing.
- **R4:** Verify all four sort orders, stable ties, and unknown legacy creation times after known times.
- **R5:** Use two holdings for one printing and a second distinct printing. Verify physical quantities are summed and the first printing is counted once. Verify browse controls do not change totals.

### Integration Tests

- **R1, R4:** Persist layout through recreation and relaunch without changing entry preferences. If the schema changes, run the migration test and verify inventory and existing preferences survive. Verify creation time is preserved on quantity edits, Undo, and for the destination of a confirmed merge.
- **R1–R6:** Use Compose tests to browse multiple owned holdings, switch layouts, search and combine filters, sort, clear a no-results state, and verify visible details and totals. Verify a printing with no holding is absent and totals follow inventory changes.
- **R2, R6:** Use deterministic image fixtures to verify local image rendering and missing/unreadable placeholders. Verify loading, empty collection, no results, and accessibility semantics.
- Run the build, unit tests, lint, and formatting checks defined in [Android CI](../../.github/workflows/android-ci.yml), plus relevant connected instrumentation tests.

## Manual Verification

1. On an offline Android emulator, start with an empty collection, add several holdings, then search, filter, sort, and switch layouts. Force-stop and relaunch to verify layout persistence and inventory totals (R1–R6).
2. In both layouts, use TalkBack and the emulator's largest font size. Verify meaningful control and status announcements, readable and reachable details, touch targets of at least 48 dp, and status cues that do not depend on color (R2, R6).
3. Use a representative seeded local collection to exercise rapid query changes and scrolling in both layouts. Record the emulator configuration and fixture size and check for visible stalls or blocked interaction. Do not apply an unprofiled latency threshold (R6).

## Regression Testing

- Verify offline manual creation, editing, confirmed deletion, Undo, and confirmed/canceled merge; preserve separate condition holdings and quantity correctness after restart (R1, R5).
- Delete the last holding in the selected set while another set still has holdings. Verify the selected set remains visible and selectable in the picker during the no-results state, and Undo restores the holding under the same filter (R1, R3).
- Run `InventoryRestartTest` in `write` and `read` stages with the same unique `restartFixture` on a disposable offline install. Force-stop the app between stages. The write stage selects Grid through the UI; the read stage launches the collection screen and checks Grid selection and both collection totals (R1, R5).
