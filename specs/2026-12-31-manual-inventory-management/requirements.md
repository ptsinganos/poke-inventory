# Requirements: Manual Inventory Management

## Context

Deliver [roadmap Phase 3](../roadmap.md#phase-3----manual-inventory-management). Support the [mission's manual entry, accurate inventory, and offline workflows](../mission.md#2-v1-product-scope) on top of [Phase 2 persistence](../2026-12-31-domain-model-and-local-persistence/requirements.md).

## Scope

- **R1 — Create manually.** Require a nonblank card name, set, and collector number. Accept English or Japanese, any of NM/LP/MP/HP/DMG, a positive quantity, and optional applicable variant attributes from Normal, Holo, Reverse Holo, First Edition, Unlimited, Promo, and PPS. Allow multiple applicable attributes. Preselect locally remembered language and condition when available; keep both editable. Save the card, printing, and holding atomically. Start new printings as `PENDING` and keep them usable without verification.
- **R2 — Inspect holdings.** Show a simple owned-holdings list with an entry point for creation and controls for editing and deletion. Display name, set, collector number, language, variants, condition, quantity, and verification status. Show different conditions as separate holdings. Externalize English UI strings and support font scaling, screen readers, accessible touch targets, and text cues for status.
- **R3 — Edit a holding.** Allow quantity, condition, language, and variant edits. Keep the current printing for condition-only changes. When changing language or variants, allow explicit selection of a compatible local printing or creation of a new provisional printing. Move only the selected holding; never mutate the shared printing or infer equality from provisional text.
- **R4 — Confirm identity merges.** If the target holding already exists, show its identity and the resulting quantity before offering confirmation. Merge atomically only after confirmation, preserving the combined persisted copy count and rejecting overflow. Do not fold a simultaneous quantity adjustment into the merge; allow it separately. If the preview becomes stale, require a fresh preview and confirmation. Leave both holdings unchanged on cancellation or failure.
- **R5 — Delete and undo.** Confirm deletion before removing the selected holding. Offer Undo for ten seconds after successful deletion; preserve the original deadline through rotation, but not across process death. Restore the original identity and quantity at most once. Reject restoration if the identity is occupied; never merge or overwrite it. Do not require deleting reusable printing metadata.
- **R6 — Keep inventory local and durable.** Support all Phase 3 operations without network connectivity or camera permission. Preserve committed collection state across restart and leave persistent inventory unchanged on invalid input or failed writes.

## Out of Scope

Defer grid layout, layout preferences, images, search, filtering, sorting, and collection totals to Phase 4. Exclude scanning, OCR, catalogue requests or verification workers, import/export, and sync.

## Technical Constraints

Follow the [technical stack](../tech-stack.md): use Compose/MVVM, Coroutines/Flow, Hilt at the app boundary, pure Kotlin domain rules, and Room as the collection source of truth. Preserve Phase 2 stable printing IDs and holding keys. Keep Android and Room types out of domain contracts.
