# Requirements: Collection browsing and organization

## Context

Complete [Phase 4](../roadmap.md#phase-4-----collection-browsing-and-organization) by extending the existing manual collection screen. Support the [mission's collection experience](../mission.md#5-collection-experience) and [offline operation](../mission.md#6-local-first-operation-import-and-export).

## Scope

- **R1 — Browse owned holdings.** Offer list and grid layouts and persist the selected layout locally across app restarts. Default to the existing list layout. Show one entry per holding, keeping different conditions separate. Preserve manual create, edit, delete, and Undo.
- **R2 — Inspect printing details.** Make name, set, collector number, language, variants, condition, quantity, and verification status available in both layouts. Load available local images asynchronously; show a placeholder for missing or unreadable images without blocking browsing.
- **R3 — Search and filter.** Match a trimmed, case-insensitive substring in any of card name, set, or collector number; treat blank input as no search. Allow one selection each for set, language, variant, and condition. Combine active categories and search with AND. Match a variant if it is among the printing's attributes. Allow clearing search and filters.
- **R4 — Sort results.** Offer name and set A–Z, quantity highest first, and recently added newest first by holding creation time. Use stable holding IDs to break ties. Do not present an invented creation date for legacy holdings; sort unknown dates after known dates.
- **R5 — Show collection-wide totals.** Count distinct owned printing IDs and sum quantities across all owned holdings. Keep both totals independent of search, filters, sort, and layout; update them after inventory changes.
- **R6 — Support accessible offline browsing.** Distinguish initial loading, an empty collection, and no matching results. Externalize English strings. Support meaningful screen-reader labels, font scaling, accessible touch targets, and text or other non-color cues for condition and verification status. Keep local browsing responsive.

## Out of Scope

Exclude catalogue browsing, remote image fetching and caching (Phase 7), scanning, OCR, verification workers, custom collections, valuation, import/export, and sync.

## Technical Constraints

Follow the [approved architecture](../tech-stack.md): use Compose/MVVM, Hilt, Flow, and Room as the collection source of truth. Keep features independent of concrete persistence and domain logic independent of Android. Preserve inventory data during any schema migration.
