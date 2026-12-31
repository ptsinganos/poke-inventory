# Validation Results: Manual Inventory Management

## Implementation notes

- **R1–R3:** The Compose collection screen observes Room-backed holdings. New
  printings start as `PENDING`. During creation, an explicitly selected local
  printing can also receive copies in a different condition. The app saves
  the last-used language and condition in the same transaction as manual
  creation or addition.
- **R3–R4:** A compatible edit destination belongs to the same stable card
  identity and release (set and collector number) and matches the selected
  language and variants. Matching provisional descriptions alone do not
  make printings interchangeable. Merge confirmation rechecks both rows in
  the transaction and uses their persisted quantities, not form input.
- **R5–R6:** Undo retains an in-memory, one-shot ticket with an absolute
  monotonic deadline. Deletion and snapshot capture are atomic, and a restore
  never overwrites or adds to an occupied holding. Room remains at schema
  version 2; no migration was needed for this phase.

## Build and automated checks

```sh
./gradlew spotlessApply
./gradlew --continue :app:assembleDebug :app:assembleDebugAndroidTest \
  :domain:test :core:common:test :data:test :feature:test :testing:test \
  :app:testDebugUnitTest :app:lintDebug :feature:lintDebug \
  :data:inventory:lintDebug :core:database:lintDebug spotlessCheck \
  :data:inventory:assembleDebugAndroidTest :core:database:assembleDebugAndroidTest
```

Device: `Medium_Phone_API_35` (`emulator-5554`, Android API 35). Device
commands used `/mnt/d/Android/Sdk/platform-tools/adb.exe -s emulator-5554`.
With airplane mode on and Wi-Fi and mobile data off, `dumpsys connectivity`
reported no active default network. The app manifest declares neither
camera nor internet permission.

| Check | Result |
| --- | --- |
| Debug builds, CI unit gates, Android lint, and Spotless | Passed. Ten domain tests ran; the other unit targets had no test sources. Android lint reported no errors; app lint retained non-blocking SDK, dependency, and application metadata warnings. |
| `am instrument -w io.github.ptsinganos.pokeinventory.database.test/androidx.test.runner.AndroidJUnitRunner` | Passed: 1 migration regression test. |
| `am instrument -w io.github.ptsinganos.pokeinventory.data.inventory.test/androidx.test.runner.AndroidJUnitRunner` | Passed: 8 Room tests, including merge overflow, rollback after an injected failure, reopening the database, explicit printing selection, and occupied Undo destinations. |
| `am instrument -w -e class io.github.ptsinganos.pokeinventory.ManualInventoryJourneyTest io.github.ptsinganos.pokeinventory.test/androidx.test.runner.AndroidJUnitRunner` | Passed: 3 Compose journeys, covering English/Japanese creation, editable remembered defaults, quantity edit, deletion cancellation, Undo after recreation, condition separation, stale merge reconfirmation, and expiry after rotation. |
| `am instrument -w -e class io.github.ptsinganos.pokeinventory.InventoryRestartTest -e restartStage <write\|read> -e restartFixture <same unique name> io.github.ptsinganos.pokeinventory.test/androidx.test.runner.AndroidJUnitRunner` | Passed both stages with `am force-stop io.github.ptsinganos.pokeinventory` before each. The retained holding, provisional status and preferences survived; the deleted condition stayed absent. |
| `settings put system font_scale 2.0`, then run `ManualInventoryJourneyTest#createEditCancelDeletionAndUndoAcrossRecreation` | Passed. The first run found an ambiguous assertion when a restart fixture was also visible. Scoped the assertion to its fixture row and reran both the full suite and the large-font journey successfully. |

## Device inspection

- Cold-launched `MainActivity` after the restart test and inspected the
  accessibility hierarchy using `uiautomator dump`. The retained holding
  showed quantity 7, Lightly Played and Pending in text; the deleted holding
  and Undo action were absent.
- The hierarchy exposed contextual Edit and Delete labels. At 420 dpi, both
  sampled action targets measured at least 126×126 px (48×48 dp).
- Spoken TalkBack output was not tested. Accessibility verification used
  the Compose semantics tests and the Android accessibility hierarchy.
