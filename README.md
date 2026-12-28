# FocusGuard v2 (Regain-Style Study & Dynamic Island Blocker)

Complete Native Android app built with Kotlin & Jetpack Compose.

## What's New in v2
- **Dynamic Island Live Counter Overlay**: Floating black pill at the top of your screen when scrolling YouTube Shorts or Instagram Reels showing live count, daily quota (`5/20`), and color-coded warnings (normal -> amber -> red) with smooth pop-in & bounce animations.
- **Strict Study Mode + Auto-Block at Limit**: Blocks selected distracting apps completely and automatically exits Shorts/Reels when your daily quota is reached, showing a sleek Dynamic Island alert pill.
- **4-Tab Modern Dark UI**:
  - **Home**: One-tap permissions setup, Strict Study Mode hero card, live Dynamic Island preview & "Test Pill" button, and Daily Limit slider.
  - **Focus**: Animated circular Pomodoro ring timer (15/25/45/60 min) with auto-Study Mode toggle.
  - **Apps**: Searchable list of installed apps with real app icons and Blocked-only filter.
  - **Stats**: 7-day stacked bar chart for Shorts & Reels plus daily breakdown.

## How to Build APK via GitHub Actions
1. Upload all extracted files (including `.github/workflows/build.yml`) to your GitHub repository.
2. Open the **Actions** tab and run **Build FocusGuard APK**.
3. Download **FocusGuard-v2-debug-apk** from **Artifacts** and install `app-debug.apk`.
4. Open FocusGuard and tap both setup banners:
   - **Enable Accessibility Blocker**
   - **Enable Dynamic Island Overlay** (Display over other apps)
