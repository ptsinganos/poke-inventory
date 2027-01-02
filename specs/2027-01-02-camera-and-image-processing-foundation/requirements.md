# Requirements: Camera and Image-Processing Foundation

## Context

Deliver [roadmap Phase 5](../roadmap.md#phase-5----camera-and-image-processing-foundation) and support the [scanning mission](../mission.md#3-scanning-experience) without making local collection workflows depend on the camera.

## Scope

- **R1 — Entry and permissions:** Request camera permission only after the user opens scanning and sees an explanation. Handle denial, explain how to enable access in Android settings after permanent denial, and keep collection browsing and manual inventory accessible without permission or connectivity.
- **R2 — Preview and capture:** Show a lifecycle-bound preview from the built-in rear camera. Keep manual capture available whenever the camera is active, without requiring prior stable detection. Automatically capture only after consistent card-boundary observations over time. After either mode succeeds, suppress automatic capture until the card leaves the view; keep manual capture available. Serialize capture requests so manual and automatic triggers cannot start overlapping work.
- **R3 — Shared preprocessing:** Send both capture modes through the same boundary detection, perspective correction, and card-name and set/collector crop pipeline. Produce upright, in-memory crops for Phase 6. If a manual capture lacks a usable boundary, show retry guidance without emitting crops. Failed detection must not interrupt preview.
- **R4 — Reliability and privacy:** Process frames off the main thread and drop stale frames rather than queueing them. Release camera and native image resources on success, failure, cancellation, and screen exit. Keep frames and crops on-device and out of persistent storage and logs.
- **R5 — Supported setup and UI:** Support one flat, fully visible, unsleeved card beneath a relatively fixed, near-perpendicular camera with diffuse light and a contrasting non-reflective background. Tolerate modest lighting and positioning changes. Externalize UI strings and provide accessible controls and status messages.

## Out of Scope

OCR, printing identification, confirmation, inventory writes, catalogue verification, external cameras, and scanning cards in sleeves or holders.

## Technical Constraints

Follow the [scanning architecture](../tech-stack.md#7-scanning-and-identification-pipeline): use CameraX and OpenCV/Android APIs, keep platform types out of the Kotlin domain, and retain API 29 compatibility. Centralize dependency versions. Record prototype performance before proposing hard targets.
