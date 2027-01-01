# Implementation Plan: Collection browsing and organization

## Task Group 1: Local state and browsing rules

1. Inspect the existing owned-holdings stream and local preferences. Add a layout preference without overwriting the last-used language and condition (R1).
2. Persist holding creation time if absent. Preserve it for updates and undo restorations, and preserve the destination's creation time on merge. If a migration is needed, retain legacy records with unknown dates and test preservation (R4).
3. Derive both totals and browse results from the same observed owned-inventory snapshot. Implement search, filters, sorting, and totals as testable rules; keep database and substantial computation off the main thread (R3–R6).

## Task Group 2: Collection presentation

1. Extend the current collection ViewModel and Compose screen with lazy list/grid layouts, browse controls, totals, and loading/empty/no-results states. Retain stable item keys and manual inventory entry points (R1, R3–R6).
2. Reuse the printing and holding details in both layouts. Render locally available images asynchronously behind the UI boundary, with no remote requests or new image acquisition workflow (R2).
3. Externalize UI strings and add accessible labels, selected states, touch targets, and non-color status cues (R6).

## Task Group 3: Validation and cleanup

1. Add domain and persistence tests and Compose journey coverage from the [validation plan](validation.md) (R1–R6).
2. Run the Android CI checks and offline emulator scenarios; record results and any unverified criteria (R1–R6).
