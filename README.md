# FocusGuard v6 (Precision Shorts/Reels Tracker, Auto Dynamic Island & Full-Screen Study Shield)

## Critical Fixes & New Features in v6
1. **Root-Cause Fix for Dynamic Island Auto-Appear & Glitching**:
   - Fixed the self-reset bug where FocusGuard's own Dynamic Island overlay triggered `com.focusguard.app` accessibility events and prematurely hid/reset the tracker.
   - Uses `AccessibilityService.windows` (`TYPE_APPLICATION`) to inspect YouTube/Instagram directly so the overlay window never masks the active app.
2. **Accurate 1-to-1 Shorts & Reels Counter (650-Node Spatial Scanner)**:
   - Supports YouTube, YouTube ReVanced, Instagram, and Instagram Lite.
   - Skips off-screen preloaded ViewPager pages using screen bounds, detects Comments/Share overlays to pause counting, tracks a 25-video LRU fingerprint cache (handle/author + title/caption + audio + comments), and combines forward pager indices + full-screen swipe delta.
3. **Auto-Appearing Live Dynamic Island**:
   - Pops in automatically the moment you open Shorts or Reels.
   - Displays live count, quota ring, AND a real-time **scroll duration timer** (`2m 15s`).
   - Tap to expand **Exit Feed**, **Block Now**, and **App** quick controls.
4. **New Features**:
   - **Full-Screen Mindful Study Shield (`BlockScreenOverlay.kt`)**: Calming full-screen block screen with motivational quotes when a blocked app or daily limit is triggered (plus optional 2-min break snooze on daily-limit blocks).
   - **Per-App Daily Time Limits (`UsageStatsHelper.kt`)**: Set 15m/30m/45m/60m daily limits per app in the Apps tab + live Top Apps screen time breakdown in Stats.
   - **Mindful Check-in Nudges**: Gentle Dynamic Island check-in every 5, 10, or 15 Shorts/Reels.
   - **Daily Focus Goal & Study Streak**: Consecutive day streak tracker with flame badge on Home.
