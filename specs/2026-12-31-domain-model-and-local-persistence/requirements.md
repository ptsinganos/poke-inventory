# Requirements: Domain Model and Local Persistence

## Context

Deliver [roadmap Phase 2](../roadmap.md#phase-2----domain-model-and-local-persistence). Support accurate, offline collection management ([mission §§2 and 6](../mission.md)) before adding entry or scanning screens.

## Scope

- **R1 — Model inventory.** Distinguish `Card` (underlying identity), `Printing` (release, set and collector details, language and variants), and `InventoryHolding` (printing, condition and owned quantity). Support English and Japanese; NM, LP, MP, HP and DMG; and an extensible set of Normal, Holo, Reverse Holo, First Edition, Unlimited, Promo and PPS attributes. Treat variant ordering as irrelevant.
- **R2 — Preserve identity.** Give each printing a stable local ID. Use printing ID plus condition as the holding key; the referenced printing fixes the language and variant set. Keep different conditions, languages and variant sets separate. Never infer equality between provisional printings from matching descriptive text. Represent `PENDING`, `VERIFIED` and `REQUIRES_REVIEW`; start new provisional records as `PENDING`, independently of connectivity.
- **R3 — Expose inventory operations.** Provide domain contracts and use cases to create local card/printing records with a holding, add to an explicitly identified holding or create it if absent, read holdings, set quantity, edit identity, and delete explicitly. Accept only positive quantities and reject overflow without mutation. For a language or variant edit, move only the selected holding to an explicitly selected or newly created printing; do not mutate a shared printing to edit a holding. Reject an identity edit when the destination holding already exists, return a distinct collision result, and leave both holdings unchanged.
- **R4 — Persist atomically and offline.** Use Room as the source of truth. Make compound changes transactional and protect uniqueness and references at the database level. Prevent lost increments from concurrent adds. Preserve data across database reopen and app restart without network access.
- **R5 — Preserve schema history.** Export and version Room schemas, register explicit migrations as needed, and demonstrate migration with representative pre-existing data. Do not use destructive fallback for collection data.
- **R6 — Remember entry preferences.** Persist the last-used language and condition as a pair in Room. Return unset values before the first save; leave first-use UI defaults to a later phase.

## Out of Scope

- Manual entry/edit screens, explicit holding merge, deletion confirmation and Undo (Phase 3); collection browsing UI (Phase 4); scanning, OCR, catalogue verification execution, import/export and sync.

## Technical Constraints

- Follow the [technical stack](../tech-stack.md): pure Kotlin domain, explicit domain mappings in `data:inventory`, Room in `core:database`, Hilt composition at the app boundary, and asynchronous persistence via coroutines/Flow. Keep Room and Android types out of domain contracts.
