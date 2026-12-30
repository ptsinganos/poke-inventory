# PokeInventory --- Mission

## 1. Product mission

PokeInventory is a local-first Android application for recording,
managing, and browsing a personal Pokémon Trading Card Game (TCG)
collection.

Its central workflow is to identify a physical card from the device's
rear camera, let the user confirm its printing and physical condition,
and add the correct quantity to the collection. Users must also be able
to manage their collection manually when scanning is inconvenient or
unsuccessful.

The product should make collection entry fast and dependable without
sacrificing inventory accuracy. In particular, copies of the same
printing may have different languages, variants, or conditions and must
be represented separately when those attributes differ.

## 2. V1 product scope

### Platforms

-   V1 is a native Android application.
-   A web application or desktop companion may be considered in a later
    iteration, primarily for viewing and modifying the collection.
-   V1 should avoid unnecessary platform-specific coupling in its domain
    model and business logic, while remaining a focused Android
    implementation.

### Primary users and jobs

Users need to:

1.  Add cards to their collection through camera-assisted
    identification.
2.  Add cards manually when scanning fails or is not appropriate.
3.  Record the language, applicable printing variants, condition, and
    quantity of owned copies.
4.  Browse, search, filter, sort, and inspect only the cards they own.
5.  Export and import their collection in a portable format.
6.  Continue managing their collection when offline.

### Supported card data

V1 supports English and Japanese cards.

The inventory condition scale is:

-   Near Mint (NM)
-   Lightly Played (LP)
-   Moderately Played (MP)
-   Heavily Played (HP)
-   Damaged (DMG)

The predefined V1 printing variant attributes are:

-   Normal
-   Holo
-   Reverse Holo
-   First Edition
-   Unlimited
-   Promo
-   Prize Pack Series (PPS)

Variants must be modeled as extensible attributes rather than a rigid
mutually exclusive choice. Multiple applicable attributes may describe a
printing.

### Inventory semantics

The data model distinguishes three concepts:

-   **Card:** the underlying card identity, such as Charizard.
-   **Printing:** a particular release of a card, described by catalogue
    identity such as set and collector number, together with language
    and applicable variant attributes.
-   **Inventory holding:** the quantity of a particular printing owned
    in a particular condition.

A user may own multiple copies of the same printing in different
conditions. For example, two Near Mint copies and one Lightly Played
copy are separate holdings. Adding a newly scanned copy must never
silently increment a holding with a different condition or other
identity attributes.

Users may scan one representative copy and enter the number of identical
copies they own.

## 3. Scanning experience

The V1 scanning setup is intentionally controlled:

-   Use the Android device's built-in rear camera.
-   Scan unsleeved cards only.
-   Assume one card is placed flat beneath a relatively fixed camera
    position.
-   Expect a reasonably perpendicular camera, a fully visible card,
    diffuse lighting, and a contrasting, non-reflective background.
-   Tolerate modest positioning and lighting variation, but do not
    optimize V1 for arbitrary environments, sleeves, toploaders, or
    rigid holders.

The scanning screen supports two capture modes:

-   **Automatic capture:** continuously inspect camera frames and
    initiate identification when a sufficiently stable card is detected.
-   **Manual capture:** provide a capture button so the user can
    initiate identification when automatic detection is inconvenient or
    unreliable.

Both modes use the same downstream image-processing and identification
pipeline.

The intended flow is:

1.  CameraX supplies frames.
2.  Detect card boundaries and correct perspective.
3.  Crop predefined regions containing the card name and set/collector
    information.
4.  Run on-device OCR.
5.  Normalize the extracted text and create a provisional printing
    record.
6.  Present a lightweight confirmation screen.
7.  Let the user correct the identification and choose language,
    variants, condition, and quantity.
8.  Add the holding and return to scanning.

The app remembers the last-used language and condition and preselects
them for the next card. These are convenience defaults, not assumptions:
the user can change them for every card.

If detection fails, the preview should continue without interrupting the
user. If OCR fails or is uncertain, the user can retry, use manual
capture, correct the extracted details, or create an inventory entry
manually. Manual inventory creation must not depend on camera permission
or network availability.

## 4. Catalogue verification

TCGdex is the initial catalogue provider, subject to a proof-of-concept
evaluation.

The application must use a provider-independent domain abstraction, such
as `CardCatalogueRepository`. TCGdex-specific requests, response models,
and mappings belong in the data/infrastructure layer.

OCR and manual entry create provisional local printing data.
Verification is asynchronous and must never block inventory operations.

Verification outcomes:

-   **Exact match:** automatically mark the printing `VERIFIED`.
-   **Multiple plausible matches:** mark it `REQUIRES_REVIEW` and ask
    the user to resolve the ambiguity.
-   **No match:** mark it `REQUIRES_REVIEW`, preserve the entered/OCR
    details, and allow manual editing.
-   **Network or provider failure:** retain the pending work and retry
    later. Connectivity failure is not an identity failure and must not
    affect inventory.

The verification lifecycle includes `PENDING`, `VERIFIED`, and
`REQUIRES_REVIEW`. Retry/connectivity state should be represented
separately from identity status.

Verification should run shortly after a scan and periodically retry
unresolved records. Use persistent background work, such as WorkManager,
with batching where the provider supports it. Keep batching and
provider-specific details out of the domain layer. Verification must be
idempotent, cache useful catalogue results, minimize requests, and
preserve inventory quantities during metadata reconciliation.

The initial provider evaluation must verify:

-   English and Japanese coverage.
-   Matching quality using card name, set, and collector number.
-   Availability and accuracy of variant metadata.
-   Image availability.
-   Practical batching options.
-   Reliability and response performance.

Do not assume the provider can distinguish every physical printing
variant until this is demonstrated. Catalogue pricing and market
valuation are explicitly outside V1.

## 5. Collection experience

The collection screen displays owned cards only. V1 does not include a
full catalogue browser.

V1 collection functionality:

-   Grid and list layouts.
-   Card images and printing details.
-   Search by card name, set, and collector number.
-   Filters by set, language, variant, and condition.
-   Sorting by name, set, quantity, and recently added.
-   Total unique printings and total physical cards.
-   Manual creation, editing, and deletion of inventory holdings.
-   A short-lived Undo action after deleting a holding.

There is one default collection in V1. Custom collections, folders,
decks, or user-defined collection categories are deferred.

No market prices, collection valuation, or price tracking are included
in V1.

Deleting a holding removes that inventory entry. It does not necessarily
delete reusable catalogue metadata for the printing. Destructive actions
require confirmation, and deletion offers a short Undo window rather
than a full recycle bin.

## 6. Local-first operation, import, and export

Room is the single source of truth for the user's collection.

-   Collection creation, editing, deletion, browsing, and search work
    offline.
-   There are no user accounts or application backend in V1.
-   The remote catalogue is used only for verification and metadata
    enrichment.
-   API failures must never block inventory operations.
-   Previously verified catalogue data and retrieved card images are
    cached locally for offline use.
-   Images load asynchronously and never block collection browsing. A
    placeholder is shown when an image is unavailable.
-   Database migrations must preserve user collection data.
-   The data model should not preclude future synchronization, but
    synchronization is not implemented in V1.

Collection portability uses a versioned JSON format. It must preserve
printing identity, language, variant attributes, separate condition
holdings and quantities, and relevant verification state. The public
interchange format must not be a serialization of Room implementation
entities.

Import presents an explicit choice:

-   **Merge:** combine imported holdings with the existing collection
    using defined identity-matching rules and avoid accidental duplicate
    quantity increments.
-   **Replace:** replace the existing collection after explicit
    confirmation.

Validate the complete import before changing persistent data. Apply it
transactionally so a failed import cannot leave a partially changed
collection.

CSV export and full database backup are not V1 requirements.

## 7. Privacy

V1 follows a privacy-first design:

-   Camera frames, card photographs, image preprocessing, and OCR remain
    on-device.
-   Card photographs and camera frames are never uploaded to a remote
    service.
-   Only extracted card metadata required for catalogue verification is
    sent to TCGdex.
-   Collection contents are not included in analytics or telemetry by
    default.
-   V1 uses local logs only; no Crashlytics, analytics SDK, or remote
    telemetry service is included.
-   Logs must avoid sensitive collection contents and camera/OCR
    payloads.

## 8. Permissions, accessibility, and localization

The app remains useful without camera permission. Request camera
permission only when the user enters the scanning workflow, after
explaining why it is needed.

If permission is denied, collection browsing and manual inventory
management remain available. If permission is permanently denied,
explain how to enable it in Android settings. Do not require account
creation or onboarding before use.

The V1 application UI is English. UI strings must be externalized for
future localization. Card language support is independent of UI
language.

Accessibility requirements include:

-   Support Android font scaling.
-   Support screen readers with meaningful labels and semantics.
-   Use accessible touch targets.
-   Do not communicate condition or verification status through color
    alone.

## 9. Performance and reliability principles

Do not set arbitrary performance thresholds before profiling the first
working scanning prototype. Establish a baseline, then define measurable
targets for preview smoothness, detection latency, OCR latency, and
resource usage.

Architectural requirements:

-   Keep image processing, OCR, database work, and network operations
    off the main thread.
-   Maintain a responsive camera preview.
-   Frames may be skipped when processing cannot keep up; processing
    every frame is not required.
-   Attempt OCR only after a sufficiently stable card is detected.
-   Keep the app usable while catalogue verification runs in the
    background.
-   Prefer reliable identification and inventory correctness over a
    fixed frame-processing rate.

## 10. Testing philosophy

Prioritize tests that protect critical functionality and business
behavior. Do not pursue exhaustive method-by-method coverage or tests
that add little confidence.

High-value test areas:

-   Domain rules and inventory identity/quantity calculations.
-   Inventory operations, including condition separation and
    deletion/undo.
-   Card identification, matching, verification, and reconciliation.
-   Persistence, migrations, and data integrity.
-   Import/export validation and transactional behavior.
-   Critical user journeys, including scanning confirmation and
    collection management.
-   Representative OCR regression fixtures using English and Japanese
    card images, including varied layouts and realistic capture
    conditions.

Use unit, repository, integration, and UI/instrumentation tests where
they provide meaningful confidence. Unit tests should protect domain
rules and critical use cases from the beginning. Test failures should
reveal broken behavior, not merely implementation changes.

## 11. Delivery and release

CI/CD is part of initial project setup.

-   Use Git and documented repository conventions.
-   Centralize SDK and dependency versions.
-   Run build, unit tests, and lint in GitHub Actions.
-   Require successful CI checks before pull-request merges.
-   Publish build artifacts for debugging and testing.
-   Keep signing credentials outside the repository.
-   Use Firebase App Distribution for early tester releases.
-   Introduce Google Play internal testing and Play Console release
    automation when the application reaches release readiness.

## 12. Explicitly deferred beyond V1

Unless a later product decision changes scope, V1 excludes:

-   Web or desktop applications.
-   User accounts, cloud backend, and multi-device synchronization.
-   Full offline catalogue download or catalogue browsing.
-   Market prices, valuation, and price tracking.
-   Custom collections, folders, and decks.
-   CSV export and full database backup.
-   Sleeved-card, toploader, or rigid-holder scanning.
-   Arbitrary-environment scanning optimization.
-   Remote analytics, telemetry, and crash reporting.
-   External camera sources.
