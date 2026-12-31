# Validation Plan: Domain Model and Local Persistence

## Automated Tests

### Unit Tests

- **R1–R2:** Verify equal variant sets in different orders; distinguish changed variants, languages and conditions; keep same-text provisional printings with different local IDs separate.
- **R3:** Verify exact-key adds, quantity replacement, rejection of nonpositive quantities and overflow, and explicit deletion. Verify that an identity edit targeting an existing holding returns the distinct collision result.

### Integration Tests

- **R2–R4:** Use actual Room storage. Add concurrently to one key and assert one holding with the exact sum. Add the same printing in NM and LP and add separate language/variant printings. Verify only the targeted holding changes on update or delete.
- **R3–R4:** Verify a successful identity edit preserves quantity and unrelated holdings, including other holdings referencing the original printing. Exercise a failure during a compound write and assert no partial data remains. Verify that an occupied destination returns the distinct collision result and leaves both holdings unchanged.
- **R4, R6:** Use a file-backed database. Assert preferences are initially unset; write inventory and preferences with networking disabled, close and reopen the database, then compare the persisted records and preferences.
- **R5:** Seed a pre-upgrade fixture with card and printing records, multiple conditions and quantities, variants, language and verification state; migrate using Room's migration test tooling. Validate the resulting schema and compare preserved records, relationships and values.

## Manual Verification

1. Run the Android suite on an emulator or device and exercise offline reads and writes through the production-wired repositories. Restart the app process without clearing data and verify the same records and preferences through a test harness; no feature UI is required. (R4, R6)
2. Record commands, API level and results. Report unavailable device checks as skipped, not passed.

## Regression Testing

- Run the documented Phase 1 build, unit, lint and formatting checks; confirm the app shell still starts and domain tests run without Android. Keep existing PR checks in place; do not require a new emulator CI gate for Phase 2.
