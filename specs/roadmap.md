# PokeInventory --- V1 Roadmap

## Roadmap principles

The roadmap has eight phases, each with a concrete outcome and
completion criteria. The first phases establish technical foundations;
later phases deliver complete user-facing capabilities.

Work should remain small and independently verifiable within each phase.
Prefer completing a vertical slice over building large layers of unused
infrastructure. CI checks run throughout development, not only at the
end.

Performance thresholds will be set after profiling a working scanning
prototype. The roadmap prioritizes reliable behavior and inventory
correctness over premature optimization.

------------------------------------------------------------------------

## Phase 1 --- Project foundation and CI

**Status:** Complete (2026-12-30). See the [validation results](2026-12-30-project-foundation-and-ci/validation-results.md).

**Objective:** Establish a maintainable multi-module Android project and
automated quality checks.

### Work

1.  Create the Android repository and establish basic
    contribution/branch conventions.
2.  Create the multi-module Gradle project using Kotlin and Jetpack
    Compose.
3.  Establish initial module boundaries for `app`, `domain`, `core`,
    `data`, `feature`, and `testing`.
4.  Add Gradle version catalog and centralize SDK/dependency/plugin
    versions.
5.  Configure Hilt and application-level dependency composition.
6.  Add baseline lint and formatting conventions.
7.  Create GitHub Actions workflows for build, unit tests, and lint.
8.  Configure pull-request checks and publish useful build artifacts.
9.  Add a minimal application shell and verify a clean build.

### Completion criteria

-   The project builds from a clean checkout using documented commands.
-   Module dependency direction is documented and has no circular
    dependencies.
-   Domain code can compile without Android UI or infrastructure
    dependencies.
-   GitHub Actions runs build, tests, and lint on pull requests.
-   CI failures prevent a pull request from passing required checks.

------------------------------------------------------------------------

## Phase 2 --- Domain model and local persistence

**Status:** Complete (2026-12-31). See the [validation results](2026-12-31-domain-model-and-local-persistence/validation-results.md).

**Objective:** Implement the core inventory model and reliable local
storage before adding scanning.

### Work

1.  Define `Card`, `Printing`, and `InventoryHolding` as distinct
    concepts.
2.  Define condition, language, variant attributes, and verification
    states.
3.  Define inventory identity and quantity rules, including separate
    holdings for different conditions.
4.  Define domain repository contracts and the first critical inventory
    use cases.
5.  Implement Room entities, DAOs, database configuration, and domain
    mappings.
6.  Add transaction boundaries for inventory operations.
7.  Add migration infrastructure and a migration test strategy.
8.  Add high-value domain and persistence tests.
9.  Persist last-used language and condition preferences locally.

### Completion criteria

-   A printing can have multiple holdings with different conditions.
-   Quantity updates cannot accidentally merge holdings with different
    identity attributes.
-   Core inventory operations work offline.
-   Persistence survives application restarts.
-   Critical domain rules and repository behavior have meaningful
    automated tests.
-   A migration test demonstrates preservation of existing data.

------------------------------------------------------------------------

## Phase 3 --- Manual inventory management

**Status:** Complete (2026-12-31). See the [validation results](2026-12-31-manual-inventory-management/validation-results.md).

**Objective:** Deliver a usable collection workflow without depending on
the camera or catalogue API.

### Work

1.  Implement manual creation of a card/printing record and inventory
    holding.
2.  Allow English or Japanese language selection.
3.  Allow applicable V1 variant attributes: Normal, Holo, Reverse Holo,
    First Edition, Unlimited, Promo, and PPS.
4.  Allow condition and quantity entry.
5.  Allow editing a holding's quantity, condition, language, and variant
    attributes as appropriate.
6.  Allow deletion with confirmation and a short-lived Undo action.
7.  Keep unverified/manual records valid and locally usable.
8.  Build the first collection list/grid presentation sufficient to
    inspect and manage entries.
9.  Add tests for manual creation, editing, deletion, undo, and separate
    condition holdings.
10. When an identity edit targets an existing holding, offer an explicit
    merge. Show the destination and resulting quantity before confirmation.
    Apply the merge atomically on confirmation; leave both holdings
    unchanged on cancellation or failure.

### Completion criteria

-   A user can create, edit, and delete holdings without camera
    permission or network connectivity.
-   Manual records can remain provisional/unverified.
-   Deletion can be undone within the supported window.
-   Identity edits never silently merge holdings. A confirmed merge
    preserves the total number of copies.
-   Collection data remains correct after restart.
-   The main manual inventory journey is covered by high-value tests.

------------------------------------------------------------------------

## Phase 4 --- Collection browsing and organization

**Status:** Complete (2027-01-01). See the [validation results](2027-01-01-collection-browsing-and-organization/validation-results.md).

**Objective:** Complete the V1 collection-management experience.

### Work

1.  Implement grid and list layouts and persist the selected layout.
2.  Display card images when available and useful printing details.
3.  Implement search by card name, set, and collector number.
4.  Implement filters by set, language, variant, and condition.
5.  Implement sorting by name, set, quantity, and recently added.
6.  Display total unique printings and total physical cards.
7.  Ensure the collection screen shows owned cards only; do not add a
    full catalogue browser.
8.  Add empty states, loading states, and accessible screen-reader
    labels.
9.  Verify font scaling, touch targets, and status indicators that do
    not rely on color alone.

### Completion criteria

-   Users can find and inspect their owned cards using all agreed
    search/filter/sort options.
-   Grid/list choice persists.
-   Collection totals reflect inventory quantities and unique printings
    correctly.
-   Browsing remains responsive with locally stored data.
-   Core collection journeys have UI and/or integration coverage.

------------------------------------------------------------------------

## Phase 5 --- Camera and image-processing foundation

**Status:** Complete (2027-01-02). See the [validation results](2027-01-02-camera-and-image-processing-foundation/validation-results.md). Native memory cleanup verification and end-to-end latency profiling are deferred.

**Objective:** Establish a reliable on-device capture pipeline for the
fixed, unsleeved-card setup.

### Work

1.  Request camera permission only when the user enters scanning.
2.  Integrate CameraX with the built-in rear camera.
3.  Provide a stable preview and a manual capture button.
4.  Implement frame handling that avoids main-thread work and unbounded
    queues.
5.  Implement initial card-boundary detection using OpenCV/Android APIs.
6.  Add stability detection for automatic capture.
7.  Implement perspective correction and region-of-interest cropping.
8.  Handle failed detection without interrupting the preview.
9.  Add deterministic image/native-resource cleanup.
10. Test on representative Android devices and capture conditions.

### Completion criteria

-   The scanning screen works with the built-in rear camera.
-   Manual capture is available even if automatic detection is
    unreliable.
-   Automatic capture initiates only after a sufficiently stable card is
    detected.
-   Both capture modes produce input for the same downstream pipeline.
-   Camera preview remains responsive under the initial supported setup.
-   Denying camera permission does not disable manual inventory or
    collection browsing.

------------------------------------------------------------------------

## Phase 6 --- OCR, identification, and confirmation

**Objective:** Turn captured card images into user-confirmable
provisional printing records.

### Work

1.  Define the `CardTextRecognizer` abstraction.
2.  Integrate on-device ML Kit Text Recognition.
3.  Extract the card name and set/collector information from the
    corrected card image.
4.  Normalize text and parse candidate identification fields.
5.  Support English and Japanese OCR configurations and relevant card
    layouts.
6.  Create provisional local printing records from extracted evidence.
7.  Build the lightweight confirmation and correction UI.
8.  Let the user select language, variants, condition, and quantity.
9.  Remember the last-used language and condition as preselected values.
10. Allow retry, manual capture, manual correction, and manual inventory
    creation when OCR fails or is uncertain.
11. Add representative English/Japanese OCR regression fixtures and
    workflow tests.

### Completion criteria

-   A captured card can pass through preprocessing and OCR to a
    confirmation screen.
-   Uncertain OCR is not silently treated as a verified identity.
-   Users can correct extracted details before adding inventory.
-   Language, variants, condition, and quantity are recorded correctly.
-   Last-used language and condition are preselected but remain
    editable.
-   OCR regression tests cover representative English and Japanese
    fixtures.

------------------------------------------------------------------------

## Phase 7 --- Catalogue verification and metadata enrichment

**Objective:** Verify provisional printings asynchronously without
making inventory dependent on network availability.

### Work

1.  Evaluate TCGdex coverage and matching feasibility for English and
    Japanese.
2.  Verify matching by name, set, and collector number.
3.  Evaluate variant metadata, images, batching, reliability, and
    response performance.
4.  Implement a provider-independent `CardCatalogueRepository` contract.
5.  Implement the TCGdex data-layer adapter and provider-to-domain
    mapping.
6.  Cache verified catalogue metadata and card images locally.
7.  Implement verification states and exact/ambiguous/no-match behavior.
8.  Integrate persistent background work using WorkManager.
9.  Retry pending/unresolved records and batch requests where practical.
10. Implement a user review path for ambiguous and unmatched records.
11. Ensure verification is idempotent and metadata reconciliation never
    changes inventory quantities or conditions.
12. Test provider failures, retries, matching, caching, and
    reconciliation.

### Completion criteria

-   Exact unambiguous matches become `VERIFIED`.
-   Ambiguous or unmatched records become `REQUIRES_REVIEW` and remain
    editable.
-   Network/provider failures retain retryable work and never block
    collection operations.
-   Verification can run after scanning and retry unresolved records
    later.
-   Previously retrieved metadata and images are available offline.
-   TCGdex limitations and supported matching behavior are documented
    based on the evaluation.
-   No market-price dependency is introduced.

------------------------------------------------------------------------

## Phase 8 --- Portability, hardening, and release readiness

**Objective:** Make the application safe to use as a personal collection
system and prepare a release candidate.

### Work

1.  Define and document the versioned JSON interchange schema.
2.  Implement JSON export without exposing Room entities as the public
    format.
3.  Implement import validation.
4.  Implement user-selected Merge and Replace import modes.
5.  Make import atomic and transactional; test rollback on
    invalid/failing input.
6.  Define duplicate/repeated-import behavior so quantities are not
    accidentally added more than once.
7.  Add critical end-to-end tests across manual entry, scanning
    confirmation, verification, and collection browsing.
8.  Add database migration and representative OCR regression checks to
    CI where practical.
9.  Profile scanning, preview smoothness, detection latency, OCR
    latency, and resource use on representative devices.
10. Set performance targets based on measured results and address the
    highest-impact bottlenecks.
11. Review local logging to ensure collection and image/OCR content are
    not recorded.
12. Configure secure release signing outside the repository.
13. Configure Firebase App Distribution for tester builds.
14. Prepare Google Play internal testing and release automation when
    ready.
15. Complete accessibility, permission-denial, offline, and failure-path
    validation.

### Completion criteria

-   JSON export/import preserves printing identity, language, variants,
    separate holdings, quantities, and relevant verification state.
-   Users explicitly choose Merge or Replace.
-   Invalid imports do not partially modify the collection.
-   Critical user journeys and data-integrity rules are covered by
    tests.
-   Performance targets are based on profiling rather than guesses.
-   CI produces a release candidate and tester distribution works
    through Firebase App Distribution.
-   Signing secrets are not committed to source control.
-   The application meets the agreed V1 scope and is ready for Google
    Play internal testing.

------------------------------------------------------------------------

## Cross-phase engineering rules

These apply throughout all phases:

-   Keep domain rules independent of Android UI, camera, OCR, Room, and
    network implementations.
-   Prefer small vertical slices with observable completion criteria.
-   Add tests when introducing critical business behavior; prioritize
    failure-prone and data-integrity paths.
-   Do not add tests solely to maximize method or line coverage.
-   Keep the app usable offline for all collection operations.
-   Treat catalogue verification as enrichment, never as a prerequisite
    for inventory changes.
-   Do not silently merge holdings with different conditions or other
    identity attributes.
-   Keep camera processing and OCR on-device.
-   Do not add analytics, remote telemetry, or crash reporting in V1.
-   Profile before setting hard performance thresholds.
-   Keep CI green and useful throughout development.
-   Record any scope change that adds significant complexity or changes
    the agreed V1 behavior.
