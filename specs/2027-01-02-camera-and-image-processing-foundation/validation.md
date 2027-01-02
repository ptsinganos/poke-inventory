# Validation Plan: Camera and Image-Processing Foundation

## Automated Tests

### Unit Tests

- **R2:** Feed deterministic frame sequences with stable, jittering, missing, and removed/reinserted cards. Verify one automatic capture per presentation, no capture from unstable input, and manual availability before stability and during automatic re-arm. Verify simultaneous triggers cannot start overlapping work.
- **R3:** Use rotated and skewed fixtures with known landmarks. Verify upright corrected crops contain the expected regions in both capture modes. Verify invalid geometry produces no crops and maps to retry guidance for manual capture.
- **R4:** Verify busy analysis does not accumulate work and frame/native resources are released on success, rejection, exception, and cancellation.

### Integration and CI

- **R1, R5:** Exercise scanning entry and permission UI states, including the permanent-denial settings action and return to the collection. Check accessible semantics.
- **R2–R4:** Verify both triggers invoke the same preprocessing boundary and leaving scanning cancels work without publishing stale results.
- Run the configured build, unit, lint/format, and applicable instrumentation checks. Record commands, results, and any skips.

## Manual Verification

1. Test two physical Android devices with distinct rear cameras across different supported Android versions. Record model, OS, build, card layouts, background, and lighting.
2. On both devices, use a centered card and modest position and diffuse-light variations. Verify stable auto capture, no repeats while the card stays put, auto re-arm after removal, and usable manual capture even when auto has not fired (R2, R5).
3. Move or partially obscure the card, then manually capture with no usable boundary. Verify retry guidance, uninterrupted preview, and recovery when the card is repositioned. Verify correct crop orientation and contents via an on-device test harness (R3).
4. Repeat entry, exit, background, and resume while analyzing and after capture. Verify preview recovers, processing does not visibly stall it, and camera resources are released when leaving. Record preview responsiveness, detection/capture latency, and resource observations without imposing unprofiled numeric thresholds (R2, R4).
5. Verify controls and statuses with TalkBack and enlarged font, including retry guidance (R5).

## Regression Testing

- Verify no permission prompt outside scanning. Deny access, verify permanent-denial guidance, and return from settings after granting access (R1).
- With camera access denied and networking disabled, browse and manually manage holdings. Verify scanning attempts do not modify inventory (R1, R4).
- Check that scanning does not write image files, transmit images, or log image payloads (R4).
