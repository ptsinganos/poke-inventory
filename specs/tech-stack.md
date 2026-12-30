# PokeInventory --- Technical Stack and Architecture

## 1. Technology baseline

- Language: Kotlin (Primary application and domain language.)
- UI: Jetpack Compose (Native Android UI.)
- Architecture: Clean Architecture + MVVM (Keep presentation, domain, 
and infrastructure responsibilities explicit.)
- Dependency injection: Hilt (Compose application dependencies at the 
app boundary.)
- Local persistence: Room (Single source of truth for collection data.)
- Camera: CameraX (Built-in Android rear camera.)
- Image processing: OpenCV + Android native APIs (Card boundary detection, 
perspective correction, and region cropping.)
- OCR: ML Kit Text Recognition (On-device recognition, behind an
application-owned abstraction.)
- Async work: Kotlin Coroutines + Flow (Asynchronous operations and 
observable local state.)
- Persistent background work: WorkManager (Deferred/retryable catalogue 
verification.)
- Catalogue provider: TCGdex initially (Subject to a documented 
proof-of-concept evaluation.)
- Networking: Retrofit or Ktor with a serialization library (Choose during 
provider spike; do not couple domain code to the HTTP client.)
- Unit/repository tests: JUnit + MockK (Test business rules and 
infrastructure behavior.)
- UI tests: Compose UI Testing (Critical user journeys and accessible 
semantics.)
- CI: GitHub Actions (Build, test, lint, and artifact publication.)
- Early distribution: Firebase App Distribution (Tester builds before
Play testing.)
- Logging: Local logging (No remote diagnostics or analytics in V1.)

Use the latest stable compatible versions when the project is
initialized. Centralize versions and plugin declarations using Gradle
version catalogs and shared build conventions where useful. Avoid
pinning versions in feature modules.

## 2. SDK policy

-   Minimum SDK: API 29 (Android 10), unless a concrete compatibility or
    implementation requirement justifies raising it.
-   Compile SDK: latest stable SDK available when the project is
    initialized.
-   Target SDK: latest stable level required by Google Play at release
    time.
-   Centralize SDK values so they are not scattered across modules.
-   Verify library compatibility before changing the minimum SDK. Any
    increase must be an explicit, documented decision rather than a
    workaround applied without evaluation.

## 3. Architecture goals

The architecture must make card identification and collection management
independent of UI implementation and Android platform details.

Core principles:

1.  Domain business rules are pure Kotlin and have no Android, Compose,
    CameraX, Room, or networking dependencies.
2.  Presentation depends on domain contracts and use cases, not concrete
    data implementations.
3.  Data/infrastructure modules implement domain repository interfaces.
4.  Camera capture, image processing, OCR, catalogue lookup, and
    inventory management communicate through well-defined interfaces.
5.  Android-specific implementations remain in infrastructure/data
    modules.
6.  The app module composes dependency injection, application startup,
    and top-level navigation.
7.  Avoid circular dependencies.
8.  Keep module boundaries meaningful; do not create modules solely to
    maximize module count.
9.  Keep provider-specific and platform-specific types out of domain
    contracts.
10. Design the domain and interchange model so future web/desktop
    clients are possible, without introducing cross-platform complexity
    into V1.

## 4. Proposed multi-module structure

Start with a multi-module Gradle project. The following is a logical
starting point; exact Gradle module boundaries may be adjusted to avoid
unnecessary fragmentation.

``` text
PokeInventory/
├── app/
├── core/
│   ├── common/
│   ├── database/
│   ├── network/
│   ├── camera/
│   └── imaging/
├── domain/
├── data/
│   ├── inventory/
│   ├── catalogue/
│   └── verification/
├── feature/
│   ├── scanning/
│   ├── collection/
│   └── carddetails/
└── testing/
```

### Module responsibilities

-   `app`: application class, top-level navigation, Hilt composition,
    and app-level configuration.
-   `core:common`: genuinely shared primitives and utilities; keep it
    small.
-   `core:database`: Room database, entities, DAOs, and migration
    infrastructure.
-   `core:network`: HTTP client configuration and common network
    infrastructure.
-   `core:camera`: CameraX integration and camera-source implementation.
-   `core:imaging`: OpenCV-backed image-processing implementation and
    image data types that are not domain concepts.
-   `domain`: entities/value objects, business rules, repository
    contracts, and use cases. Keep pure Kotlin where practical.
-   `data:inventory`: inventory repository implementation and Room
    mappings.
-   `data:catalogue`: catalogue provider implementation, TCGdex mapping,
    and catalogue caching.
-   `data:verification`: orchestration/persistence integration for
    background verification, as appropriate to the final module
    boundaries.
-   `feature:scanning`: scanning UI and presentation logic.
-   `feature:collection`: collection browsing and inventory-management
    UI.
-   `feature:carddetails`: card/printing details and holding edit UI.
-   `testing`: shared test fixtures and test utilities, not a dumping
    ground for production code.

### Dependency direction

A simplified dependency direction is:

``` text
app
 ├── feature modules
 ├── data implementations
 └── infrastructure composition

feature modules ──> domain
data implementations ──> domain
data implementations ──> core infrastructure
core infrastructure ──> platform/library APIs

domain ──> Kotlin standard library (and narrowly selected pure-Kotlin libraries)
```

The app/composition root wires interfaces to implementations using Hilt.
Feature modules must not depend on concrete data implementations. Domain
must not depend on Android or infrastructure modules.

## 5. Domain model

Keep the following concepts distinct.

### Card

Represents the underlying card identity, independent of a particular
release.

### Printing

Represents a specific release/printing of a card. Catalogue identity may
include provider-independent identifiers and normalized attributes such
as set and collector number. Language and applicable variant attributes
must be represented explicitly.

### Inventory holding

Represents the user's owned quantity for a particular printing and
condition. A suitable logical identity includes the printing, language,
applicable variant attributes, and condition.

For example, two Near Mint copies and one Lightly Played copy of the
same printing must be represented as separate holdings.

### Condition

Use a controlled V1 condition scale: `NM`, `LP`, `MP`, `HP`, and `DMG`.
Provide user-facing labels Near Mint, Lightly Played, Moderately Played,
Heavily Played, and Damaged.

### Variant attributes

V1 includes Normal, Holo, Reverse Holo, First Edition, Unlimited, Promo,
and Prize Pack Series (PPS). Model variants as extensible attributes
that can represent multiple applicable properties; do not assume one
exclusive enum value is sufficient.

### Language

V1 supports English and Japanese. Keep language representation
extensible. OCR configuration, card layout handling, normalization,
catalogue mapping, and regression fixtures must all be considered when
adding a language.

### Verification status

Use identity states such as:

-   `PENDING`
-   `VERIFIED`
-   `REQUIRES_REVIEW`

Represent retry/connectivity failures separately from identity status. A
network failure must not imply that a card identity is invalid.

## 6. Repository and use-case boundaries

Define domain-facing contracts for the capabilities the application
needs. Likely contracts include:

-   Inventory/holding repository.
-   Printing/card catalogue repository.
-   Verification work repository or queue abstraction, if needed by the
    domain.
-   Collection import/export boundary where appropriate.

Use cases should express business operations, for example:

-   Add or update a holding.
-   Change a holding's condition or quantity.
-   Delete a holding and support undo.
-   Search/filter/sort owned holdings.
-   Resolve or review a provisional printing.
-   Import a collection using merge or replace semantics.
-   Export a versioned collection document.

Avoid exposing Room entities, Retrofit/Ktor DTOs, ML Kit types, OpenCV
`Mat`, or Android `Context` through domain contracts.

## 7. Scanning and identification pipeline

Recommended logical pipeline:

``` text
CameraX rear-camera frames
        |
        v
Card stability / boundary detection
        |
        v
Perspective correction
        |
        v
Crop name and set/collector regions
        |
        v
CardTextRecognizer abstraction
        |
        v
Text normalization and candidate extraction
        |
        v
Provisional printing record
        |
        v
Confirmation and correction UI
        |
        v
Inventory holding creation
        |
        v
Background catalogue verification
```

### Camera and frame processing

-   Use CameraX for the built-in rear camera.
-   Support automatic stable-card capture and a manual capture button.
-   Both capture modes feed the same identification pipeline.
-   Keep frame processing off the main thread.
-   Drop frames when the processing pipeline is busy rather than
    accumulating an unbounded queue.
-   Avoid OCR on every frame; run it only after stable card detection.
-   Release native image resources deterministically.

### Image processing

Use OpenCV and Android APIs for:

-   Card boundary detection.
-   Perspective correction.
-   Region-of-interest cropping.
-   Image normalization where justified by profiling.

V1 assumes a controlled setup and unsleeved cards. Avoid adding
complexity for sleeves, toploaders, or arbitrary environments.

### OCR abstraction

Define an application-owned interface such as `CardTextRecognizer`. The
initial implementation uses on-device ML Kit Text Recognition. This
allows OCR implementation replacement without changing scanning
presentation or domain logic.

Keep OCR output as extracted evidence/candidates. Do not treat raw OCR
text as a verified catalogue identity.

### Capture and confirmation behavior

-   Automatic capture waits for sufficiently stable detection.
-   Manual capture is available at all times while the camera is active.
-   Failed detection leaves the preview usable.
-   Uncertain OCR is presented for correction.
-   The confirmation step collects language, variants, condition, and
    quantity.
-   Remember the last-used language and condition as defaults, but allow
    changes for each card.
-   Do not silently merge a new copy into a holding with a different
    condition or other identity attributes.
-   Allow scanning one representative copy and entering the quantity of
    identical copies.

## 8. Catalogue integration and verification

Use TCGdex as the initial provider, subject to evaluation. Keep the
provider behind a domain-facing `CardCatalogueRepository` contract.

The provider evaluation spike must establish:

-   English and Japanese coverage.
-   Exact matching feasibility using name, set, and collector number.
-   Variant metadata coverage and limitations.
-   Card image availability.
-   Batch request capabilities or a practical request strategy.
-   Reliability, rate limits, and response performance.

Use direct REST integration through Retrofit or Ktor rather than
coupling domain logic to a provider-specific SDK. The final HTTP client
choice can be made during the spike.

Verification rules:

  -----------------------------------------------------------------------
  Result                  Identity state          Behavior
  ----------------------- ----------------------- -----------------------
  Exact unambiguous match `VERIFIED`              Associate catalogue
                                                  identity automatically.

  Multiple plausible      `REQUIRES_REVIEW`       Preserve
  matches                                         candidates/details and
                                                  ask user to resolve.

  No match                `REQUIRES_REVIEW`       Preserve OCR/manual
                                                  data and allow editing.

  Network/provider        Keep pending/retry      Retry later; do not
  failure                 state                   change inventory.
  -----------------------------------------------------------------------

Run verification shortly after a scan and periodically retry unresolved
records using WorkManager. Batch pending records where supported; an
initial small batch (for example, 10) can be evaluated and tuned. The
domain layer must not know provider batching details.

Verification must be idempotent. Cache catalogue results, minimize
network requests, and ensure metadata reconciliation never changes the
user's holding quantities or conditions.

Do not introduce market-price APIs or pricing dependencies in V1.

## 9. Persistence and caching

Room is the single source of truth for collection data.

-   Keep database entities and DAOs in the database/infrastructure
    layer.
-   Map between persistence models and domain models explicitly.
-   Use transactions for operations that must be atomic.
-   Provide migrations that preserve user data.
-   Cache verified catalogue metadata and retrieved card images.
-   Load images asynchronously and provide placeholders.
-   Keep previously retrieved card images available offline where cache
    retention permits.
-   Do not download the full catalogue.
-   Persist last-used language and condition locally.
-   Keep the model open to future synchronization without implementing
    sync now.

## 10. Import/export design

Use a versioned JSON document as the public interchange format.

The document should preserve:

-   Schema version.
-   Printing identity and descriptive metadata.
-   Language.
-   All applicable variant attributes.
-   Separate condition holdings and quantities.
-   Relevant verification state and provider identifiers where
    appropriate.

Do not serialize Room entities directly as the public format.

Import modes:

-   `MERGE`: combine imported holdings with existing data according to
    explicit identity and quantity rules.
-   `REPLACE`: replace the collection after confirmation.

Validate before mutation and apply changes transactionally. Define
duplicate handling carefully so repeated imports do not accidentally add
quantities more than once. The import design should include a clear
policy for how repeated imports are recognized and how merge quantities
are combined.

## 11. Background execution and concurrency

-   Use Coroutines and Flow for asynchronous application operations and
    observable state.
-   Use WorkManager for persistent, retryable verification work.
-   Keep CPU-intensive image processing away from the main thread.
-   Bound camera frame processing; skip frames when necessary.
-   Avoid unbounded queues and duplicate verification jobs.
-   Make background work safe to retry and idempotent.
-   Do not require a continuously running service for catalogue
    verification.

## 12. UI and user preferences

-   Jetpack Compose with MVVM presentation state.
-   One default collection in V1.
-   Collection-only browsing; no full catalogue browser.
-   Grid/list layout, search, filters, sorting, and collection totals.
-   Manual create/edit/delete of holdings.
-   Short-lived deletion Undo.
-   Remember last-used card language and condition.
-   English UI strings externalized for future localization.
-   Support font scaling, screen readers, accessible touch targets, and
    non-color status cues.

## 13. Privacy and diagnostics

-   Camera frames, images, preprocessing, and OCR remain on-device.
-   Send only extracted metadata required for TCGdex verification.
-   No account/backend in V1.
-   No analytics, remote telemetry, or Crashlytics.
-   Use local logs only and avoid recording card/collection content or
    image/OCR payloads.
-   Camera permission is requested only when the scanning workflow is
    entered.
-   Manual collection functionality remains available without camera
    permission.

## 14. Testing strategy

Prioritize high-value tests that protect critical functionality and
business behavior. Do not require exhaustive tests for every method.

### Domain tests

Test business rules such as:

-   Holding identity and quantity behavior.
-   Condition separation.
-   Variant/language distinctions.
-   Add, edit, delete, and undo behavior.
-   Verification-state transitions.
-   Reconciliation without inventory quantity changes.
-   Merge/replace semantics and validation.

### Repository and infrastructure tests

Test:

-   Room persistence and transaction behavior.
-   Database migrations and data preservation.
-   Mapping between domain, database, and catalogue models.
-   API matching and provider response handling.
-   Caching and retry behavior.

### Integration and user-journey tests

Cover representative critical paths:

-   Scan/capture → OCR → confirmation/correction → add holding.
-   Manual creation → pending verification → review or verified state.
-   Collection search/filter/sort.
-   Separate holdings for the same printing with different conditions.
-   Import merge and replace, including invalid input and rollback.
-   Offline collection operations.

### OCR regression fixtures

Maintain a representative set of real card images for automated OCR
regression testing. Include English and Japanese cards, relevant layout
variations, and realistic variation in lighting/positioning within the
supported fixed setup. Treat these fixtures as test assets and ensure
their use is appropriate for the project.

### UI and device tests

Use Compose UI tests for important user journeys and accessibility
semantics. Use instrumentation/device tests for camera integration and
platform-specific behavior where they provide meaningful confidence.

Avoid using code coverage percentage as the primary measure of test
quality. Prefer tests that would fail when important product behavior
breaks.

## 15. Build, CI, and release engineering

Set up CI from the beginning.

-   Git repository and documented contribution conventions.
-   Gradle version catalog and centralized SDK/dependency versions.
-   Shared Gradle conventions where they reduce duplication.
-   GitHub Actions for build, unit tests, and lint.
-   Pull-request checks required before merge.
-   Build artifacts available for debugging/testing.
-   Signing keys and credentials stored outside the repository and
    supplied securely to CI.
-   Firebase App Distribution for early tester releases.
-   Google Play internal testing and Play Console release automation in
    later release-readiness work.

Keep workflows understandable and incrementally extensible. Do not
introduce a complex release pipeline before the application has a
testable build.

## 16. Future compatibility without V1 overengineering

Preserve these boundaries because they enable future options:

-   Domain business rules independent of Android UI.
-   Provider-independent catalogue contracts.
-   Versioned portable JSON format.
-   Explicit repository and use-case boundaries.
-   No Android-specific persistence types in public interchange models.
-   Extensible language and variant modeling.

Do not implement a web/desktop client, cloud synchronization, multi-user
accounts, or a cross-platform domain framework in V1.
