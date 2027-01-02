# Implementation Plan: Camera and Image-Processing Foundation

## 1. Wire scanning entry and camera preview

1. Add a scanning destination and accessible permission explanation, denial, settings, and exit actions (R1, R5).
2. Bind the rear-camera preview to the scanning lifecycle. Present a recoverable state when the camera cannot start (R2).
3. Keep CameraX integration in `core:camera`, image processing in `core:imaging`, and presentation in `feature:scanning`. Compose implementations at the app boundary without adding Android dependencies to the domain (R1–R4).

## 2. Implement detection and capture

1. Analyze frames on a bounded background path using CameraX keep-latest backpressure. Close each frame exactly once, including failure and cancellation paths (R4).
2. Detect and order a plausible card quadrilateral in rotation-normalized coordinates. Track temporal consistency and reset on lost or unstable detections. Document and tune stability and card-removal criteria using fixtures and the prototype (R2, R5).
3. Route auto and manual requests through one capture coordinator. Prevent overlap, re-arm auto after confirmed card removal, and keep manual capture independent of stability (R2).
4. Correct perspective and crop the name and set/collector regions through one preprocessing entry point. Document the initial crop assumptions, expose successful crops only in memory, and provide retry guidance on unusable manual captures (R3–R5).

## 3. Validate and document

1. Add deterministic fixtures and tests for geometry, capture coordination, and resource ownership (R2–R4).
2. Execute the [validation plan](validation.md), record device conditions and observed performance, and document limitations and skipped checks (R1–R5).
