# FocusGuard v3 (Bug-Fixed Study Blocker + Dynamic Island)

## Key Fixes in v3
1. **Accessibility Status Bug Fixed**: Uses 3-layer detection (`FocusAccessibilityService.isServiceRunning`, `AccessibilityManager.getEnabledAccessibilityServiceList`, and both full/short `ComponentName` checks) + instant `ON_RESUME` refresh.
2. **Shorts & Reels Counting Fixed**: Replaced fragile hardcoded-only View IDs with a fast multi-signal UI tree scanner (detecting selected Shorts/Reels tabs, Remix/Audio/Like/Comment controls, and `@username`/creator signature changes) so every swipe reliably increments the counter and updates the Dynamic Island pill.
3. **Dynamic Island Animation Race Fixed**: Cancels pending hide animations cleanly when a new video or alert arrives so the pill never flickers or disappears prematurely.
