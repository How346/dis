# FocusGuard v5 (Precision Counter + Fluid Dynamic Island + Luxury Dark UI)

## Key Upgrades in v5
1. **Accurate 1-to-1 Shorts & Reels Counting**:
   - Filters out off-screen preloaded ViewPager2/RecyclerView nodes using `isVisibleToUser` and `getBoundsInScreen` so preloaded next/previous videos never scramble counts.
   - Detects open Comments/Share bottom sheets so scrolling comments never increments the Reel/Short counter and closing comments never double-counts the current video.
   - Uses a 280ms post-swipe settle debounce + visible video fingerprint LRU cache + spatial right-edge action-bar verification so each watched video counts cleanly once.
2. **Smooth, Glitch-Free Interactive Dynamic Island**:
   - Uses hardware-accelerated fluid spring/ease-out interpolation, tabular numerals (`tnum`), glowing status dot, and an animated circular quota ring right inside the pill.
   - **Tap to Expand**: Smoothly reveals quick **Exit Feed** and **Dashboard** buttons right on the Dynamic Island.
   - **Notch / Punch-Hole Safe**: Supports `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES` plus a **Top Position Slider (0–56dp)** on Home to align perfectly on any phone.
   - Eliminates WindowManager attach/detach race glitches using `isAttachedToWindow`.
3. **Flagship UI/UX Polish**:
   - Ambient state-reactive top gradient, circular Focus Score gauge, floating pill bottom navigation bar, one-tap Social Pack blocker, and 7-day analytics with estimated time saved.
