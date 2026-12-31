# Validation Plan: Manual Inventory Management

Requirement IDs refer to [requirements.md](requirements.md#scope).

## Automated Tests

### Unit Tests

- Reject blank name, set, or collector number, nonpositive quantity, and quantity overflow. Verify supported languages, conditions, multi-attribute variants, and editable remembered defaults (R1, R3).
- Verify collision preview shows the destination and combined persisted count. Verify cancellation makes no write and stale previews require reconfirmation (R4).
- Use a fake monotonic clock to verify Undo succeeds before the ten-second deadline, expires at the deadline, and cannot be applied twice (R5).

### Integration Tests

- Verify Room persists a provisional printing and holding across database reopen, keeps different condition holdings separate, and moves only the selected holding on a language or variant edit (R1, R3, R6).
- Verify a confirmed merge preserves total copies. Verify collision without confirmation, stale data, overflow, and an injected transaction failure leave both holdings unchanged (R4).
- Verify delete and restore preserve identity and quantity, occupied destinations are untouched, and a committed deletion remains absent after reopening the database (R5–R6).

### Compose UI Tests

- Create a provisional holding from the list, edit its quantity, confirm deletion, invoke Undo, and verify the restored row shows the edited quantity. Verify cancellation leaves the row intact (R1–R3, R5).

## Manual Verification

1. On an Android device or emulator, disable networking and keep camera permission ungranted. Create English and Japanese holdings, inspect provisional status, edit, and delete without prompts for camera or network access (R1–R3, R5–R6).
2. Create two condition holdings for the same printing. Edit one to collide, verify the preview, cancel and check both rows, then confirm and check that the destination contains the previous total (R2–R4).
3. Rotate during the Undo window and verify the deadline does not reset. Test expiry and restart the process after deletion; verify the deletion remains and expired or lost Undo is not offered (R5–R6).
4. Check large font scaling, screen-reader labels, touch targets, and verification and condition cues without relying on color (R2).

## Regression Testing

- Run the existing Gradle build, unit, and lint gates, plus relevant Room and Compose instrumentation tests. Preserve Phase 2 identity, preferences, persistence, and migration coverage.
- Record executed commands, device/API level, and any failures or skipped checks before marking Phase 3 complete.
