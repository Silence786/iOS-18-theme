# GlassOS 18 — Manual QA & Verification Checklist

## 1. Build & First Launch
- [ ] Clean install of `app-debug.apk` succeeds on API 26–36 without crashing.
- [ ] Custom Liquid Glass launcher icon (adaptive icon + monochrome themed icon) renders cleanly on the Android home screen and app drawer.
- [ ] Onboarding screen displays device capabilities accurately (API level, AGSL shader availability, RenderEffect support).
- [ ] All onboarding cards allow **Skip / Continue** without dead-end blockers.

## 2. Launcher Home Screen, Dock & Navigation
- [ ] Setting GlassOS 18 as `HOME` app opens `LauncherActivity` smoothly on pressing the Home button.
- [ ] Horizontal pager smoothly swipes across home screen pages and into the final **App Library** page.
- [ ] Tapping any app icon launches the target activity with smooth animation and haptic feedback.
- [ ] Long-pressing empty home screen space (or pinching) activates **Jiggle Edit Mode** with animated `+`, Reset, Done, and icon badge shake.
- [ ] Dragging/tapping apps in Dock persists dock pinned apps across app restarts (Room `LauncherItemDao`).
- [ ] Swiping down on empty home screen opens **Spotlight Search Overlay**.
- [ ] Typing math (`6*7`) or unit queries (`10 km to mi`) shows live instant results; typing app names filters installed apps.
- [ ] Pressing system Back from Folder, App Library, Search, or Jiggle Mode closes the overlay cleanly instead of closing the launcher.

## 3. Liquid Glass Engine & Material Fidelity
- [ ] Switching presets (*Clear Glass, Frosted, Liquid, Dark Smoke, Tinted, Solid*) updates all panels immediately without restart.
- [ ] Adjusting **Blur Radius**, **Tint Opacity**, **Refraction Strength**, and **Specular Rim** updates `GlassSurface` / `liquidGlass` modifiers in real time.
- [ ] Dynamic Wallpaper Luminance automatically switches text between light and dark with WCAG >= 4.5:1 readability.
- [ ] Enabling **Reduce Transparency** converts translucent glass panels to crisp solid high-contrast surfaces.
- [ ] Enabling **Reduce Motion** suppresses jiggle wobble and switches springs to quick fades.
- [ ] FPS overlay (Settings → Performance) stays smooth during scrolling.

## 4. Liquid Glass Icon Engine & Alternate App Icons
- [ ] Switching icon shape (*Squircle, Circle, Rounded Square, Teardrop, Hexagon, Superellipse*) re-renders home/dock/library icons cleanly.
- [ ] Switching icon style (*Liquid Glass, Frosted Tile, Tinted Monochrome, Original, Outline Glass*) clears stale cache entries and displays updated icons.
- [ ] Pinning a shortcut via `ShortcutPinner` triggers system pin confirmation when supported.
- [ ] Switching GlassOS alternate app icon (`activity-alias`) updates the GlassOS launcher icon after the 2-second safety cooldown.

## 5. Wallpaper Hub, WebView Picker & Live Wallpaper
- [ ] Curated gradients & mesh wallpapers preview full-screen with mock iOS-style Lock Screen / Home Screen overlays.
- [ ] Applying wallpaper to **Home**, **Lock Screen**, or **Both** succeeds via `WallpaperManager` and updates `BackdropCache` accent colors.
- [ ] Tapping **Save to Gallery** writes PNG/JPEG to `Pictures/GlassOS/` using MediaStore (no `READ_EXTERNAL_STORAGE` permission requested).
- [ ] Opening **Wallpaper API Keys** saves/reads encrypted keys via `EncryptedSharedPreferences`.
- [ ] Opening **Web Wallpaper Picker** blocks `javascript:`/`file://` schemes and prompts image download confirmation when tapping downloadable image URLs.
- [ ] Previewing and applying **GlassOS Live Parallax** launches `WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER` cleanly.

## 6. Overlays, Dynamic Island, Notifications & Accessibility
- [ ] With `SYSTEM_ALERT_WINDOW` granted, starting `OverlayService` attaches top hot-zones without blocking normal touch areas.
- [ ] Swiping down from top-right opens **Control Center** with functional Wi-Fi/Bluetooth panels, screen brightness slider, media volume slider, Flashlight toggle, Dark Mode toggle, and screenshot/lock shortcuts.
- [ ] Swiping down from top-left opens **Notification Shade** displaying active notifications (when Notification Listener is granted) or clean guidance prompt.
- [ ] **Dynamic Island Pill** expands/collapses on tap, handles dragging offset adjustments, and persists position in Settings.
- [ ] Enabling `GlassAccessibilityService` allows Lock Screen (`GLOBAL_ACTION_LOCK_SCREEN`), Screenshot (`GLOBAL_ACTION_TAKE_SCREENSHOT`), Back, Home, and Recents.
- [ ] Denying optional permissions gracefully degrades without crashes or endless dialogs.

## 7. Settings, Localization & Theme Export/Import
- [ ] Every section in Settings (*Appearance, Home Screen, Icons, Wallpapers, Control Center, Accessibility, Themes, Performance, Permissions*) persists automatically via DataStore.
- [ ] Switching language (*English, Urdu, Hindi, Arabic, Spanish, Turkish, Indonesian*) updates localized UI strings dynamically.
- [ ] Exporting a `.glasstheme` file creates a valid ZIP archive with `theme.json` and zero API keys.
- [ ] Importing a `.glasstheme` file restores visual preferences without resetting onboarding or current app language.
- [ ] Tapping **Reset All Settings** resets preferences back to GlassOS defaults cleanly.
