# Debug camera diagnostics

Build with `./gradlew :app:assembleDebug`. Install `app/build/outputs/apk/debug/app-debug.apk` with the Windows SDK's `platform-tools/adb.exe -P 5038 -s <serial> install -r <Windows APK path>` (use `wslpath -w` for the APK path from WSL). The release build has no diagnostics UI.

1. On each device, open **Scan a card** with no card in view and tap **Start camera diagnostics**. Record the model, OS, card layout, background, and lighting.
2. Hold an upright card steady with all corners visible. Verify that **Automatic** increases by one and that the in-memory name and set/collector crops are upright and contain the expected text. Repeat with modest position and diffuse-light variations.
3. Leave the card in place, press Home, and return. Verify preview recovery and unchanged counts. Tap **Capture card** and verify that only **Manual** increases by one. Remove the card for at least one second, then reinsert it and verify one additional automatic capture.
4. Remove or partially obscure the card and tap **Capture card**. Verify retry guidance, a live preview, and unchanged successful capture counts. A failed attempt leaves the previous successful crops visible.
5. Record the processing time after each successful frame and note any visible preview stalls. The displayed value includes luma extraction and preprocessing, not the stability wait, sensor delivery, or UI rendering. Record end-to-end latency separately if measured.

Only the latest successful crop pair is retained in memory. Stopping diagnostics or leaving scanning clears the panel and resets its counters. Backgrounding without leaving scanning preserves the panel and counters as long as the activity is not recreated. Do not take screenshots if image retention is unwanted. Native memory cleanup requires separate repeated-session profiling.
