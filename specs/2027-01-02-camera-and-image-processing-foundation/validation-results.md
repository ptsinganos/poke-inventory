# Phase 5 validation notes

## Prototype configuration

- CameraX binds rear-camera preview and keep-latest YUV analysis to the scanning lifecycle. The analyzer uses a single worker and requests a resolution near 640×480. Manual taps coalesce into a request for the next analyzed frame; both triggers use the same preprocessing callback.
- Automatic capture requires all four normalized corners to remain within 0.025 of their original positions for 450 ms. After a successful capture, auto re-arms only after 400 ms of observations without a usable quadrilateral. Gaps over 250 ms reset the observation window. These are provisional heuristic settings, not measured performance targets. A card that is fully obscured can count as absent; replacing cards without a detectable gap does not re-arm auto.
- OpenCV uses rotation-corrected luminance and a convex, portrait-shaped contour, then warps to a 630×880 card plane. Crops are broad top (name) and bottom (set/collector) bands, not layout-specific text boxes. The card must be right-side up relative to the preview; geometry alone cannot distinguish an upside-down card. Layout coverage and thresholds need physical-device tuning.
- Crops are memory-only and independently owned. The app releases them immediately in Phase 5; Phase 6 can consume the existing capture callback instead. No scanner path writes inventory or image files, sends images, or logs image payloads.

## Automated checks

The debug APK, app instrumentation APK, and imaging instrumentation APK assembled successfully. The Gradle unit-test, Android lint, and Spotless gates passed.

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest \
  :core:imaging:assembleDebugAndroidTest :domain:test :core:camera:test \
  :app:lintDebug spotlessCheck
```

## Emulator results

On the Windows `Medium_Phone_API_35` emulator, using the corrected SDK at `/mnt/d/Android/Sdk/` and `platform-tools/adb.exe -P 5038`, both focused suites passed:

- `CardPreprocessorTest`: 3 tests covering synthetic skew/rotation fixtures, clipped-card rejection, and workspace reuse after cancellation.
- `ScanningPermissionJourneyTest`: 1 test covering the permission explanation and return to manual entry without camera access.

## Physical device results

On a Samsung Galaxy Note9 (`SM-N960F`, Android 10 / API 29, build `QP1A.190711.020.N960FXXU9FVH1`), the operator confirmed that the rear preview appeared and the app reported successful automatic capture without tapping the button. Removing the card and manually capturing the empty view produced retry guidance without interrupting the preview. Reintroducing the card produced another automatic success. After that success the manual button remained usable and the success message stayed visible; the unchanged message does not independently prove that new crops were emitted. The card layout, lighting and background details were not recorded.

## Device checks still open

On a Samsung Galaxy S23 (`SM-S911B`, Android 17 / API 37, build `CP2A.260605.016.S911BXXSAGZL3`), the operator confirmed the rear-camera preview, automatic capture, retry guidance with a live preview after manually capturing an empty view, and automatic re-arm after reinserting the card slightly off-center. The exact card layout, lighting and background details were not recorded.

The operator confirmed that preview resumed after pressing Home and reopening the app, and restarted after returning to the collection and reopening scanning. The original build automatically captured the same unmoved card again on resume, failing R2. The fix preserves the auto-capture gate across camera-session restarts within the scanning destination. The regression unit test, debug build, lint and Spotless passed. On the patched build, the operator confirmed that the same card did not auto-capture again after resume and that removing and reinserting it restored automatic capture.

On the Galaxy S23, the operator confirmed that permanently denying camera access showed **Open app settings**. With networking disabled and camera access denied, manual addition and deletion worked, and a scan attempt left holdings unchanged. Granting camera access via **Open app settings** started the rear preview on return without reopening scanning.

On the Galaxy S23, no scanner text was clipped at the largest font size. TalkBack announced the empty-view retry message without moving accessibility focus.

On the Galaxy S23, `adb shell dumpsys media.camera` showed PokeInventory as an active client of camera 0 while the scanner preview was live. After returning to the collection, the service recorded the app disconnecting and showed no active camera clients. This checks camera service ownership, not native memory cleanup.

The three synthetic `CardPreprocessorTest` fixtures also passed on both physical devices. They do not verify crops from the physical cameras.

On the Galaxy Note9, `adb shell dumpsys media.camera` showed PokeInventory holding camera 0 with the preview live. After pressing Home, the service recorded the app disconnecting and showed no active camera clients.

With the debug diagnostics harness on the Galaxy Note9, the operator observed one automatic capture and a separate increment of the manual counter after tapping **Capture card**. The displayed name and set/collector crops showed the expected regions. Successful-frame processing times were 20–30 ms; this excludes the stability wait, camera delivery, and UI rendering.

On the Note9, neither counter changed after pressing Home and resuming with the same card in place. Removing and reinserting the card increased the automatic counter by exactly one and left the manual counter unchanged.

On the Galaxy S23, the operator confirmed correct name and set/collector crops, one initial automatic capture, and a manual capture that incremented only the manual counter. The preview resumed with neither counter changing while the card remained in place. Removing and reinserting the card then added exactly one automatic capture and no manual captures. Successful-frame processing took about 10 ms.

Native memory cleanup verification and end-to-end latency profiling are deferred. Neither was validated by the camera-release or frame-processing checks above.
