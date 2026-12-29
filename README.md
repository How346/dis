# FocusGuard v4 (Polished UI/UX + Zero-Mismatch Study Blocker)

## Improvements in v4
- **Zero-Mismatch App Blocker Count**: Automatically syncs default and saved blocked apps with actually installed apps on the device so the Blocked count always matches the list.
- **Background-Accurate Focus Timer**: Uses persisted wall-clock end time (`timerEndTimeMs`) so minimizing the app or locking the screen never pauses or drifts your study timer.
- **Protection Mode Presets**: One-tap switching between `Track Only`, `Limit Guard`, and `Strict Study` so toggles never conflict.
- **Smarter Shorts/Reels Detection**: Filters out YouTube Home feed Shorts shelves and Instagram Home feed posts, ignoring `com.android.systemui` events so the Dynamic Island never flickers.
- **Auto-Hiding Test Pill**: `Test (3s)` previews the Dynamic Island overlay and cleanly dismisses itself after 3.5 seconds.
- **Interactive 7-Day Stats & Focus Score**: Tap any bar in the 7-day chart to inspect that day's exact Shorts, Reels, Blocked, and Focus stats.
