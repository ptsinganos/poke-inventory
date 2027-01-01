# Collection browsing validation results

## Implementation notes

- Room schema v3 adds nullable holding creation times and a separate
  collection-layout preference. The migration does not assign dates to
  existing holdings or modify entry defaults.
- Both layouts use the same owned-holdings snapshot for rows, set options,
  and collection-wide totals. Browsing rules run on a background dispatcher.
- The image UI reads only local files at
  `filesDir/printing-images/<URI-encoded printing ID>.image`. This is a read
  convention, not an image acquisition or remote cache workflow.

## Device

`Medium_Phone_API_35`, x86_64, 1080 × 2400 at 420 dpi; airplane mode on,
Wi-Fi and mobile data off. Instrumentation APKs were installed and run using
`/mnt/d/Android/Sdk/platform-tools/adb.exe`.

## Persistence

- Room migration: **passed** (1 test), including legacy inventory and preferences.
- Room repository: **passed** (8 tests), including creation-time preservation.
- App restart: **passed**, running separate instrumentation write and read phases
  with a force-stop between them. Grid, inventory, and entry defaults survived.

## CI and Compose journeys

- Debug build, CI unit targets, lint (app, feature, database, and inventory),
  and `spotlessCheck`: **passed**. The domain suite ran 13 tests.
- Offline Compose instrumentation: **passed** (6 tests). Covered browsing,
  combined filters, sorting, clearing no results, distinct loading/empty
  states, local/missing/unreadable images, recreation, and the existing manual
  create/edit/delete/Undo and merge workflows. On an earlier run the stale
  merge test raced preview creation; it now waits for the original preview
  before changing the destination quantity.

## Manual checks

- Seeded 400 printings and 500 holdings (1,300 copies) using the opt-in
  `CollectionSeedTest` on a disposable install. Entered successive query
  changes, cleared the search, and scrolled in both layouts. Totals stayed
  unchanged and no interaction stalls were observed in this smoke check.
  No timing threshold was applied.
- At font scale 2.0, inspected both layouts and scrolled to reach the
  condition, verification, Edit, and Delete controls. Condition and
  verification were present as text; sampled action targets measured at
  least 182 × 140 px (at least 48 × 48 dp).
- The fresh empty-to-browse and sort/filter flows were exercised by offline
  Compose tests rather than repeated end to end by hand. Spoken TalkBack
  announcements were not verified; the accessibility checks used Compose
  semantics and the device accessibility hierarchy.

## Follow-up regression checks

- `CollectionBrowsingJourneyTest`: **passed** (4 tests) on `emulator-5554`,
  including deletion of the last holding in the selected set and Undo.
- `InventoryRestartTest`: **passed** in both stages on `emulator-5554`,
  with a force-stop between stages. Grid was selected through the UI and
  remained selected after relaunch, with both collection totals intact.
- Spoken TalkBack verification remains open. Phase 4 is not signed off.
