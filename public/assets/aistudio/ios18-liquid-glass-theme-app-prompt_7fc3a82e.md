# MASTER PROMPT: "GlassOS 18" — Full iOS 18 Liquid Glass Theme + Launcher for Android

Copy everything below this line into Google AI Studio (or any coding AI) as ONE prompt.

---

## 0. ROLE

You are a senior Android engineer (Kotlin, Jetpack Compose, AGSL/OpenGL shaders), a senior UI/UX designer who knows Apple iOS 18 and the "liquid glass" material perfectly, and a release engineer who ships working APKs. You write complete, compilable, production-quality code. You never write placeholders like "TODO", "implement later" or "..." inside code. Every file you output is complete.

## 1. PRODUCT GOAL

Build a native Android app called **GlassOS 18**. It turns a normal Android phone into a full iOS 18 experience with a real-time **liquid glass** look:

1. A complete custom **Launcher** (home screen, dock, app library, folders, widgets, search, control center, notification shade style).
2. A **liquid glass icon engine** that restyles every installed app icon and the GlassOS app icon itself.
3. A **wallpaper hub** that browses a website/API, previews, downloads and applies wallpapers (home, lock, both).
4. An **Accessibility Service** and the permission flow that lets the theme reach as far as Android legally allows.
5. A huge **customization settings** area. Every change applies in real time with no restart.
6. A **theme system** to save, export, import and share themes.

The result must feel like a flagship phone: smooth 60/120 fps, no jank, no crashes.

## 2. HONEST PLATFORM RULES (follow these, do not fake things)

1. Without root, no app can restyle other apps' internal UI. So the strategy is:
   - Be the **default launcher** (HOME intent) so we fully control the home screen, dock, app library, folders, search, recents-style switcher and gestures.
   - Draw **overlays** (SYSTEM_ALERT_WINDOW) for the Control Center, glass status-bar pull-down and gesture hints.
   - Use an **AccessibilityService** for global gestures (open Control Center, lock screen, screenshot, back/home/recents), reading foreground app package, and triggering overlays.
   - Use **WallpaperManager** and a **WallpaperService** (live/parallax wallpaper) for wallpapers.
   - Use **pinned shortcuts + adaptive icons + an icon-pack-compatible provider** so other launchers can also use the glass icons.
2. Real glass blur uses:
   - Android 12+ (API 31+): `RenderEffect.createBlurEffect`, `Window.setBackgroundBlurRadius`, `WindowManager.LayoutParams.setBlurBehindRadius`, and AGSL `RuntimeShader` for refraction/specular.
   - Android 8–11: pre-blurred wallpaper bitmap (RenderScript replacement: a fast Kawase/dual-filter blur on GPU through OpenGL ES or `Bitmap` downsample + stack blur) with a cached "glass backdrop".
3. If a feature is impossible on a given Android version, show a clear in-app message and use the best fallback. Never silently fail.
4. Do NOT clone Apple trademarks or assets. Use original vector icons designed in the iOS style. Use the system font fallback chain (see typography). Name everything GlassOS.

## 3. TECH STACK (fixed, do not change)

1. Language: Kotlin 2.x only.
2. UI: Jetpack Compose + Material3 as a base, with fully custom glass components.
3. Architecture: MVVM + Unidirectional Data Flow, Hilt for DI, Kotlin Coroutines + Flow.
4. Persistence: DataStore (Proto) for settings, Room for themes/folders/layout/wallpaper history.
5. Networking: Retrofit + OkHttp + kotlinx.serialization, Coil for images with disk cache.
6. Background: WorkManager for wallpaper auto-change and downloads. DownloadManager for large files.
7. Graphics: AGSL shaders (API 33+), RenderEffect (API 31+), GLSL ES 3.0 fallback via `GLSurfaceView` for API 26–30.
8. minSdk 26, targetSdk 35, compileSdk 35. Gradle Kotlin DSL, version catalog (`libs.versions.toml`).
9. Single module `app` plus clean packages (listed in section 4).
10. R8/ProGuard on for release, with correct keep rules for serialization, Hilt, Room.

## 4. PROJECT STRUCTURE (create exactly this)

```
app/src/main/java/com/glassos/
  GlassApp.kt                       Application, Hilt entry
  MainActivity.kt                   Settings/Hub activity
  launcher/
    LauncherActivity.kt             HOME activity
    HomeScreen.kt                   pages, grid, widgets
    Dock.kt
    AppLibrary.kt
    FolderView.kt
    SearchOverlay.kt
    JiggleEditMode.kt
    LauncherViewModel.kt
    GestureDetectorHost.kt
  glass/
    GlassEngine.kt                  blur + refraction pipeline
    GlassSurface.kt                 composable modifier
    GlassTokens.kt                  all design tokens
    GlassShaders.kt                 AGSL/GLSL strings
    BackdropCache.kt
    GlassFallback.kt
  icons/
    IconEngine.kt
    IconShapeMask.kt
    IconPackProvider.kt
    GlassIconRenderer.kt
    ShortcutPinner.kt
  wallpaper/
    WallpaperHubScreen.kt
    WallpaperRepository.kt
    WallpaperApi.kt
    WallpaperApplier.kt
    GlassLiveWallpaperService.kt
    WallpaperWorker.kt
    BrowserWallpaperPicker.kt       in-app WebView to pick from any website
  overlay/
    OverlayService.kt
    ControlCenterOverlay.kt
    NotificationShadeOverlay.kt
    LockScreenPreview.kt
  access/
    GlassAccessibilityService.kt
    PermissionManager.kt
    OnboardingScreen.kt
  settings/
    SettingsScreen.kt
    SettingsViewModel.kt
    SettingsSchema.kt               declarative list of ALL settings
  theme/
    ThemeModel.kt
    ThemeRepository.kt
    ThemeExporter.kt
    PresetThemes.kt
  data/ ... Room DB, DAOs, DataStore serializers
  util/ ... Haptics, Perf, Logger
```

Also produce: `AndroidManifest.xml`, `res/xml/accessibility_service_config.xml`, `res/xml/wallpaper.xml`, `res/xml/shortcuts.xml`, `res/xml/backup_rules.xml`, `res/xml/file_paths.xml`, `res/mipmap-anydpi-v26/ic_launcher.xml` (adaptive liquid glass icon), vector drawables and `proguard-rules.pro`.

## 5. MANIFEST AND PERMISSIONS (exact behaviour)

1. Declare:
   - `INTERNET`, `ACCESS_NETWORK_STATE`
   - `SET_WALLPAPER`
   - `READ_MEDIA_IMAGES` (API 33+), `READ_EXTERNAL_STORAGE` (maxSdk 32), `WRITE_EXTERNAL_STORAGE` (maxSdk 28)
   - `SYSTEM_ALERT_WINDOW`
   - `QUERY_ALL_PACKAGES` (needed for launcher app list; add a comment about Play policy)
   - `POST_NOTIFICATIONS`
   - `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SPECIAL_USE`
   - `VIBRATE`
   - `BIND_ACCESSIBILITY_SERVICE` (on the service itself)
   - `EXPAND_STATUS_BAR` (best effort)
   - `REQUEST_DELETE_PACKAGES` (uninstall from edit mode)
   - `BIND_APPWIDGET` handling via `AppWidgetHost`
2. LauncherActivity intent filters: `MAIN`, `HOME`, `DEFAULT`, `LAUNCHER_APPS_SHORTCUT`. `launchMode="singleTask"`, `stateNotNeeded`, `excludeFromRecents="false"`.
3. Register `GlassLiveWallpaperService` with `android.service.wallpaper` meta-data.
4. Register `GlassAccessibilityService` with the config XML (see section 13).
5. Register `OverlayService` as a foreground service with a quiet, low-importance notification channel.
6. Add `FileProvider` for sharing exported themes and wallpapers.

## 6. FIRST RUN: ONBOARDING AND PERMISSION FLOW

Build a beautiful liquid glass onboarding with 7 steps. Each step has an animated glass card, a clear explanation in simple language, a "Grant" button that opens the exact system screen, and detection when the user returns (use `LifecycleResumeEffect` to re-check). The user can skip any step and finish later from Settings > Permissions.

1. Welcome: animated glass orb refracting a gradient. Language picker (English, Urdu, Hindi, Arabic, Spanish).
2. Set as default launcher: use `RoleManager.ROLE_HOME` on API 29+, fallback to `Settings.ACTION_HOME_SETTINGS`.
3. Overlay permission: `Settings.ACTION_MANAGE_OVERLAY_PERMISSION` with package URI.
4. Accessibility: `Settings.ACTION_ACCESSIBILITY_SETTINGS`. Show a step-by-step mini guide with arrows: Installed apps > GlassOS 18 > Use service. Explain exactly what the service does and does NOT do (never reads passwords, never stores screen content, never sends data anywhere).
5. Notifications: runtime `POST_NOTIFICATIONS`.
6. Media/Wallpaper access: runtime image permission and wallpaper permission explanation.
7. Choose starting theme and icon style with live preview. Finish button applies everything.

Rules:
1. `PermissionManager` exposes `StateFlow<PermissionState>` for each permission, updated on resume.
2. A persistent "Health" card in Settings shows all permissions in green/orange/red with one-tap fix.
3. If the accessibility service gets killed by the OEM (Xiaomi, Oppo, Vivo, Samsung), show an "OEM battery guide" screen with generic steps (autostart, no battery restriction, lock in recents).
4. Never ask again for something the user already denied twice in a session; show the manual guide instead.

## 7. DESIGN TOKENS (iOS 18 look, liquid glass material)

Implement every token in `GlassTokens.kt` as typed Kotlin objects. All of them are overridable by the theme and settings in real time.

### 7.1 Color
1. System colors (light and dark): blue `#0A84FF`/`#007AFF`, green `#30D158`, red `#FF453A`, orange `#FF9F0A`, yellow `#FFD60A`, pink `#FF375F`, purple `#BF5AF2`, teal `#64D2FF`, indigo `#5E5CE6`, gray ladder 1 to 6.
2. Glass tints: ultra-thin, thin, regular, thick, chrome. Each has `tintAlpha`, `blurRadius`, `saturationBoost`, `brightnessShift`.
3. Dynamic accent: extract dominant color from the wallpaper (Palette API + custom k-means) and offer "Auto accent" in settings.
4. Automatic light/dark switching: follow system, scheduled (sunset to sunrise), or manual.

### 7.2 Typography
1. Font chain: `SF Pro` is NOT bundled. Use "Inter" bundled as the primary substitute and fall back to system sans. Offer 4 font choices in settings: Inter, Roboto Flex, Outfit, System.
2. Text styles identical in scale to iOS: Large Title 34, Title1 28, Title2 22, Title3 20, Headline 17 semibold, Body 17, Callout 16, Subhead 15, Footnote 13, Caption1 12, Caption2 11.
3. Dynamic text size slider (80% to 200%) that respects Android font scale.
4. Bold text toggle, tracking adjustment.

### 7.3 Shape and spacing
1. App icon superellipse (squircle) with continuous corners: implement the real iOS continuous-curve path (not a plain rounded rect). Corner exponent adjustable 3.0 to 6.0.
2. Corner radius tokens: small 8, medium 14, large 22, xlarge 34, widget 24, dock 36.
3. 4pt spacing grid.

### 7.4 Motion
1. Spring specs: `snappy` (response 0.35, damping 0.85), `smooth`, `bouncy`, `interactive`.
2. Durations: 120, 220, 350, 500 ms.
3. App open/close animation: icon zooms to full screen with glass morph, reverse on close (use shared-element style transition with `ActivityOptions.makeCustomAnimation` plus overlay snapshot).
4. Reduce-motion mode replaces everything with 150ms cross-fades.

## 8. LIQUID GLASS ENGINE (the heart of the app)

Create `GlassEngine` + `Modifier.liquidGlass(...)` that can be applied to ANY composable.

### 8.1 Layers (draw order, bottom to top)
1. **Backdrop capture**: sample what is behind the glass (wallpaper or underlying layer). Use `graphicsLayer { renderEffect = ... }` on API 31+, otherwise `BackdropCache` bitmap crop.
2. **Blur**: gaussian/dual-Kawase, radius 0 to 80 dp, adjustable.
3. **Saturation + brightness**: ColorMatrix, saturation 1.0 to 2.2.
4. **Refraction**: AGSL shader that offsets backdrop sampling near the edges using a signed-distance function of the rounded shape. Parameters: `refractionStrength` (0 to 1), `edgeWidth`, `chromaticAberration` (0 to 0.02).
5. **Tint**: translucent color layer, with luminosity-aware alpha so text stays readable.
6. **Inner highlight**: 1 to 1.5 dp gradient stroke, white at top-left fading to transparent bottom-right (specular rim).
7. **Inner shadow**: soft dark inner shadow at bottom-right for depth.
8. **Outer shadow**: soft ambient shadow, offset y 6 to 10 dp, blur 20 dp, alpha 0.15.
9. **Specular sheen**: moving highlight that responds to the device gyroscope/accelerometer (tilt) — subtle, with a setting to disable.
10. **Noise grain**: 2% noise texture to avoid banding.

### 8.2 AGSL shader requirements
1. Provide full AGSL source in `GlassShaders.kt` for: `glassRefraction`, `specularSheen`, `noiseGrain`, `chromaticSplit`, `edgeGlow`, `meshGradientWallpaper`.
2. Provide the same effects as GLSL ES 3.0 for fallback.
3. All uniforms updated per frame from `GlassState` (size, cornerRadius, strength, time, tilt).
4. Avoid per-frame allocations. Reuse `RuntimeShader`, `Paint`, `RenderEffect` instances; update uniforms only.
5. Budget: glass panel must render in under 2 ms on a mid-range phone (Snapdragon 7-series).

### 8.3 Glass presets (selectable)
1. **Clear Glass** — almost transparent, strong specular rim.
2. **Frosted** — heavy blur, soft tint (classic iOS).
3. **Liquid** — refraction on, edge distortion, chromatic split, moving sheen.
4. **Dark Smoke** — dark tint, low saturation.
5. **Tinted** — uses accent color.
6. **Solid** — accessibility fallback (no transparency).

### 8.4 Performance safety
1. `GlassQualityManager`: automatically lowers quality (blur samples, refraction off, sheen off) when frame time exceeds 14 ms for 30 frames, when battery saver is on, or when device is thermally throttled (`PowerManager.getCurrentThermalStatus`). Restore when stable.
2. Max N simultaneous live-blur panels (default 6); older panels share a cached blurred backdrop.
3. Settings: Quality (Ultra / High / Balanced / Battery), plus "Adaptive".
4. FPS counter debug overlay in a hidden developer menu.

## 9. LAUNCHER (full iOS 18 home experience)

### 9.1 Home screen
1. Pages with horizontal pager, page dots with glass capsule, long-press dots to reorder or hide pages.
2. Grid: default 4x6 (adjustable 3x4 up to 6x8) with icon size 50 to 120% and label on/off, label lines 1/2.
3. iOS 18 free-placement mode: icons can be placed anywhere, not only grid slots (toggle).
4. Edit mode: long-press anywhere gives jiggle animation (random phase, ±2°), "−" badge to remove, drag to reorder, drag onto another icon to create a folder, drag to page edge to change page with 600 ms hover delay.
5. Quick action menu on long-press icon (like iOS): glass menu showing app shortcuts (Android static/dynamic shortcuts via `LauncherApps`), "Remove from Home", "Edit Home Screen", "Share app", "App info", "Uninstall". Background dims and blurs, the pressed icon scales 1.08.
6. Smooth haptics: `HapticFeedbackConstants` per interaction, intensity settable.

### 9.2 Dock
1. Glass dock with 4 (adjustable up to 6) icons, capsule shape, floating 12 dp above bottom.
2. Dock magnify-on-drag option.
3. Dock hide on landscape or always visible option.

### 9.3 Widgets
1. Host Android widgets with `AppWidgetHost` and `AppWidgetManager`, with rounded glass container clipping (radius from token).
2. Provide 6 built-in GlassOS widgets, each a Compose glance-like custom view drawn inside the launcher:
   - Clock (analog + digital styles, world clocks)
   - Weather (uses Open-Meteo, no key required)
   - Calendar (next 3 events, needs READ_CALENDAR optional)
   - Battery (phone + connected Bluetooth devices)
   - Notes (quick sticky text)
   - Smart Stack (swipe vertically between widgets, auto-rotate by time of day)
3. Widget sizes: small 2x2, medium 4x2, large 4x4. Drag and drop to resize with snap.
4. Widget gallery sheet with search, categories, live preview.

### 9.4 Folders
1. Folder icon shows 3x3 mini-preview with glass background.
2. Open animation: zoom from the folder with blurred home behind.
3. Multi-page folders, rename with inline text field, drag out to home.

### 9.5 App Library (swipe past last page)
1. Auto categories using `ApplicationInfo.category` plus a local keyword classifier (Social, Productivity, Games, Utilities, Entertainment, Finance, Photo and Video, Travel, Other) and a "Suggestions" + "Recents" top tiles.
2. Each category tile shows 4 large icons (2x2) or a mini-grid; tap a mini icon to launch, tap the title to open the full category list.
3. Search bar at top with live filter, alphabetical list with side index scrubber (A–Z) with haptic ticks.
4. Hide apps / lock apps (biometric) from library via settings.

### 9.6 Search (Spotlight style)
1. Pull down on home or swipe from center to open glass search sheet.
2. Search apps, contacts (optional permission), settings screens, web (opens default browser), calculator expressions, unit conversions.
3. Keyboard-friendly, recent searches list, clear history.

### 9.7 Gestures
1. Swipe up from bottom: go home with scale animation.
2. Swipe up and hold: recents (use `ACTION_RECENTS` through accessibility).
3. Swipe down from top-right: Control Center overlay. Swipe down from top-left: notification shade glass style (see section 11).
4. Double tap empty home: lock screen (accessibility `GLOBAL_ACTION_LOCK_SCREEN`, API 28+).
5. Pinch on home: edit mode. Two-finger swipe: page overview.
6. Every gesture can be remapped in Settings > Gestures.

### 9.8 Lock screen preview (only inside app)
1. Because Android lock screen cannot be replaced safely, build a **Lock Screen Studio** inside the app: design the clock font, widgets, wallpaper depth effect, and preview it. Apply the wallpaper to lock screen through `WallpaperManager.FLAG_LOCK`. Explain this limit clearly in the UI.

## 10. LIQUID GLASS APP ICONS (home screen and every app)

### 10.1 GlassOS app icon itself
1. Provide adaptive icon (foreground + background + monochrome for Android 13 themed icons) drawn as a **liquid glass orb/tile**: a rounded squircle with subtle gradient, bright rim light, inner glow, refraction highlight and tiny sparkle.
2. Provide static PNGs for all densities (mdpi to xxxhdpi) plus a 512x512 Play Store icon, generated from vector.
3. Provide **alternate icons** switchable at runtime via `activity-alias` + `PackageManager.setComponentEnabledSetting`: Clear Glass, Dark Glass, Tinted Glass, Rainbow Glass, Monochrome. Switching must not crash the launcher; add a 2-second guard and a confirmation dialog.

### 10.2 Restyling all installed app icons (inside our launcher)
`IconEngine` renders each app's icon through this pipeline:
1. Load icon (`LauncherApps.getActivityList` → `getBadgedIcon`), prefer adaptive icon layers (foreground + background).
2. Normalize: scale foreground to safe zone, remove legacy white backgrounds when possible, flatten to bitmap at 192x192.
3. Apply squircle mask with the chosen exponent.
4. Apply glass styles (user-selectable):
   - **Liquid Glass**: translucent colored tile (color derived from icon dominant color), glossy top highlight, rim light, soft inner shadow, glyph rendered slightly embossed with specular edge.
   - **Frosted Tile**: blurred backdrop tile + glyph.
   - **Tinted/Monochrome**: single accent color glyph on glass tile (iOS 18 tinted look), accent adjustable, with dark/light variants.
   - **Original**: only squircle mask.
   - **Outline Glass**: transparent tile with bright border.
5. Cache result in memory (LruCache) and disk (WebP), keyed by package + style + size + theme hash. Re-render only the changed items when settings change.
6. Support **icon packs** (ADW/Nova/Apex standard `appfilter.xml`): list installed icon packs, apply, then optionally put glass layer on top.
7. Per-app overrides: long-press an icon > Edit > pick custom image from gallery, any icon pack icon, or a glass style specific to that app.
8. Show a live preview strip in Settings > Icons that animates when sliders move (radius, glass strength, gloss, shadow, rim light, glyph size, padding).

### 10.3 Home screen shortcut (the user asked: app icon on the home screen like liquid glass)
1. `ShortcutPinner` can pin a shortcut to **other launchers** using `ShortcutManagerCompat.requestPinShortcut` with the rendered liquid glass bitmap as `IconCompat.createWithAdaptiveBitmap`. Use it for: GlassOS Settings, Wallpaper Hub, and any installed app (long-press > "Add glass shortcut to my other launcher").
2. Explain in UI that the original app icon on non-GlassOS launchers cannot be altered without a launcher.

### 10.4 Badges and indicators
1. Notification dots rendered as glass red circles, with count option, driven by `NotificationListenerService` (optional permission; if not granted, show nothing).
2. Download progress ring around icons while updating.

## 11. OVERLAYS (Control Center and shade)

Implement in `OverlayService` using `WindowManager` with `TYPE_APPLICATION_OVERLAY`.

### 11.1 Control Center
1. Opened via swipe from top-right (edge hot zone, 24 dp, height adjustable) detected by an invisible overlay view, or accessibility global action.
2. Layout like iOS 18: top connectivity block (Airplane, Mobile data, Wi-Fi, Bluetooth), media player glass card (via `MediaSessionManager`, needs notification listener), brightness vertical slider, volume vertical slider, tiles: Flashlight (`CameraManager.setTorchMode`), Screen rotation lock, Do Not Disturb/Focus, Screen mirroring, Timer, Calculator, Camera, Screen record, Battery saver, Hotspot, Dark mode toggle, Low power, Accessibility shortcuts, NFC, Location.
3. Each tile is a glass capsule. Pressing tile with active state fills it with accent glass. Long-press expands a detail panel (e.g., Wi-Fi network list placeholder opens system panel using `Settings.Panel.ACTION_INTERNET_CONNECTIVITY`).
4. Where Android blocks direct toggling (Wi-Fi, Bluetooth, Airplane on API 29+), open the correct **Settings Panel** or settings intent instead. Never pretend the toggle worked.
5. Customize: add/remove/reorder tiles in Settings > Control Center, 3 layouts (iOS, Compact, Wide).
6. Dim and blur the app behind the overlay; tap outside or swipe up to close; spring open/close animation.

### 11.2 Notification shade style
1. Provide a glass-styled shade **only inside our launcher and via our own notification mirror** (when notification listener permission granted): grouped by app, swipe to dismiss, tap to open pending intent, quick reply when actions available.
2. System status-bar pull-down stays system. Do not claim otherwise.
3. Settings: show on home swipe-down yes/no.

### 11.3 Status bar and navigation bar
1. Make status bar and nav bar transparent in the launcher with edge-to-edge (`enableEdgeToEdge`, `WindowCompat.setDecorFitsSystemWindows(false)`).
2. Auto-contrast icons depending on wallpaper luminance at the status bar region.
3. Optional **Dynamic Island style pill** overlay that shows media/timer/call/charging activity as an expanding glass capsule near the camera cutout (use `DisplayCutout` bounds). It is purely decorative and driven by notification listener + battery + media sessions. Toggleable, with position offset sliders.

## 12. WALLPAPER HUB (download from websites, apply anywhere)

### 12.1 Sources
1. **Built-in curated gallery**: ship 40 original procedural wallpapers generated by AGSL/mesh gradients (iOS 18 style blobs, aurora, glass bubbles, dark gradients, solid colors) so the app works offline with zero API keys.
2. **Online sources** (user-selectable, each isolated behind `WallpaperProvider` interface):
   - Unsplash API (needs free access key from the user, stored in settings, never hard-coded in the repo)
   - Pexels API (free key)
   - Pixabay API (free key)
   - Wallhaven API (works without key for SFW)
   - Custom **JSON feed URL**: the user pastes any URL returning `[{ "id", "title", "thumb", "full", "author" }]`
3. If keys are missing, show friendly onboarding card explaining how to get a free key (steps and the official site URL as text), with a field to paste it. The app must remain fully usable without any key.

### 12.2 Browse inside any website
1. `BrowserWallpaperPicker`: an in-app WebView (JavaScript on, safe browsing on, third-party cookies off, file access off, mixed content blocked) with address bar, back/forward, share.
2. Long-press any image in the page > bottom glass sheet: "Preview", "Download", "Set as wallpaper". Use `WebView.HitTestResult` for IMAGE_TYPE and SRC_IMAGE_ANCHOR_TYPE.
3. Download with OkHttp (follow redirects, respect Content-Type image/*, size limit 50 MB, progress notification), then decode with `BitmapFactory` with inSampleSize safeguards to avoid OOM.
4. Show a clear message that user is responsible for respecting each website's license and terms. Show author/source credit when API provides it.

### 12.3 Download and storage
1. Save to `Pictures/GlassOS/` through MediaStore (API 29+) or app-private directory when permission is denied. No storage permission needed on API 29+.
2. Downloads manager screen: queue, progress, pause/resume (HTTP Range), retry, delete, share.
3. Favorites collection stored in Room. History of last 100 applied wallpapers.
4. Search with debounce 400 ms, categories (Abstract, Nature, Dark, Minimal, Cars, Space, Anime-safe, Gradients), infinite paging with Paging 3.

### 12.4 Preview and apply
1. Full-screen preview with a **device frame** showing exactly how it will look: home with dock, lock screen with clock, blurred variants, each live-updating with the current glass theme.
2. Editor: crop to screen ratio with pinch/zoom, blur slider, dim slider, brightness, saturation, vignette, noise, rotate/flip, parallax strength, "perspective zoom" like iOS.
3. Apply targets: Home, Lock, Both (`WallpaperManager.setBitmap` with `FLAG_SYSTEM`/`FLAG_LOCK`), or **GlassOS Live Wallpaper**.
4. Handle `SecurityException`, low memory, and Samsung/Xiaomi quirks gracefully with an actionable error sheet.

### 12.5 Live wallpaper (GlassLiveWallpaperService)
1. `WallpaperService.Engine` rendering with OpenGL ES 3.0 at configurable 30/60 fps.
2. Modes: Static image with parallax (gyroscope), animated mesh gradient (iOS 18 style flowing blobs), glass bubbles floating, aurora, time-of-day gradient.
3. Respond to page scroll (`onOffsetsChanged`) with smooth parallax.
4. Pause when screen off (`onVisibilityChanged`) to save battery. Battery saver reduces fps.
5. Settings screen for the wallpaper (`android:settingsActivity`).

### 12.6 Auto-change
1. WorkManager periodic job: change every 15 min/1 h/6 h/daily/on unlock (via broadcast with caution), from favorites, a category or a folder.
2. Option "Light wallpaper in day, dark wallpaper at night".

### 12.7 Wallpaper-driven theming
1. After any wallpaper change, recompute palette and luminance maps and push them to `GlassEngine` in real time (tint, text color, icon label color, accent).
2. Pre-blur the wallpaper once at 3 sizes for dock, folders and widgets to make glass cheap.

## 13. ACCESSIBILITY SERVICE (what to implement)

`GlassAccessibilityService : AccessibilityService`.

1. `accessibility_service_config.xml`:
   - `accessibilityEventTypes="typeWindowStateChanged|typeWindowsChanged"`
   - `accessibilityFeedbackType="feedbackGeneric"`
   - `canPerformGestures="true"`, `canRetrieveWindowContent="false"` (we do not read screen content), `accessibilityFlags="flagDefault|flagRequestFilterKeyEvents"` only if needed.
   - `description` string clearly explaining purpose.
2. Features:
   - `performGlobalAction`: back, home, recents, notifications, quick settings, lock screen, take screenshot, power dialog.
   - Detect the foreground package via `TYPE_WINDOW_STATE_CHANGED` to auto-switch theme profiles per app (for example dark glass in video apps) and to hide/show overlay hot zones in fullscreen games or videos.
   - Edge gesture detection through a transparent overlay view and `dispatchGesture` when needed.
   - Trigger the Dynamic Island pill from window changes.
3. Privacy contract (put this text in the app and README):
   - The service does not read text, passwords, or window content.
   - No data leaves the device. No analytics.
   - Can be turned off anytime in system settings.
4. Reconnection: implement `onServiceConnected`, `onUnbind`, a heartbeat via `OverlayService`, and a "Service not running" banner in the app.
5. Provide a `Settings > Accessibility Service` page: status, test buttons for each global action, gesture map editor.

## 14. APP ACCESSIBILITY (for users, built into GlassOS)

Make GlassOS itself fully accessible:
1. TalkBack: every control has `contentDescription`, role, state description and custom actions (for jiggle mode reorder provide "Move left/right" actions).
2. Large touch targets (min 48 dp).
3. **Reduce Transparency** (replaces glass with solid colors), **Increase Contrast** (stronger borders and text), **Reduce Motion**, **Bold Text**, **Button Shapes**, **Color Filters** (protanopia, deuteranopia, tritanopia sim-fix matrices), **Grayscale**.
4. Contrast checker: automatically ensure text contrast ≥ 4.5:1 over any glass backdrop by adjusting tint or text color.
5. Respect system settings: `Settings.Global.ANIMATOR_DURATION_SCALE`, font scale, high-contrast text, display size.
6. Support RTL layouts and right-to-left languages fully (Urdu, Arabic).
7. Support Switch Access and keyboard navigation with visible focus rings in glass style.

## 15. SETTINGS (build a very large, searchable, real-time settings app)

Create `SettingsSchema.kt` as a declarative list of typed settings (`Toggle`, `Slider`, `Choice`, `ColorPicker`, `Action`, `Info`) so UI is generated automatically and every setting has: key, title, subtitle, category, default, range, step, `requiresRestart=false`, `applyRealtime=true`, search keywords, and a "Reset" per-item and per-category.

Settings UI: glass-styled iOS Settings look with search bar, grouped rounded lists, icons in colored squares, large title collapsing on scroll, haptic ticks on sliders. A **live preview pane** (mini phone) sits at the top of Appearance pages and updates while dragging.

### 15.1 Categories and items (implement all)

**A. Appearance**
1. Theme mode: Light / Dark / Auto / Scheduled.
2. Accent color: 12 presets + custom HSV picker + Auto from wallpaper.
3. Glass preset (section 8.3).
4. Glass blur radius 0–80.
5. Glass tint opacity 0–100.
6. Glass saturation 0.5–2.2.
7. Glass brightness −30 to +30.
8. Refraction strength 0–100.
9. Chromatic aberration 0–100.
10. Specular rim intensity 0–100.
11. Rim thickness 0.5–3 dp.
12. Inner shadow strength 0–100.
13. Outer shadow strength 0–100.
14. Grain amount 0–10.
15. Tilt sheen on/off + sensitivity.
16. Corner roundness global scale 70–130%.
17. Font choice, font size, bold.
18. App animation style: iOS Zoom, Fade, Slide, Glass Morph.
19. Animation speed 0.5x–2x.

**B. Home Screen**
1. Grid columns 3–6 and rows 4–8.
2. Icon size 50–120%.
3. Icon label on/off, size, color auto/white/black, shadow.
4. Free placement on/off.
5. Dock icons count 3–6, dock height, dock blur.
6. Page dots style and position.
7. Lock layout.
8. Show notification dots, dot style.
9. Show app library, library layout.
10. Hide status bar, hide nav bar (immersive).
11. Auto-add new apps on/off.
12. Folder style: Glass / Dark / Plain, folder icon preview size.
13. Wallpaper scroll with pages on/off.
14. Double-tap to lock on/off.
15. Orientation: portrait / auto.

**C. Icons**
1. Icon style (section 10.2).
2. Icon shape: iOS squircle, circle, rounded square, teardrop, hexagon, super-ellipse custom.
3. Gloss, rim light, inner shadow, glyph size, padding, saturation.
4. Icon pack picker.
5. Alternate GlassOS app icon picker.
6. Per-app overrides list (search, reset all).
7. Regenerate icon cache button, clear cache.
8. Legacy icon background handling: none, white remove, auto tint.

**D. Wallpaper**
1. Source selection and API keys fields (stored encrypted via `EncryptedSharedPreferences`/Keystore).
2. Default apply target (Home / Lock / Both).
3. Auto-change interval and source.
4. Live wallpaper mode, fps, parallax strength.
5. Download folder, Wi-Fi only downloads, cache size and clear.
6. Safe content filter (SFW only) on by default.

**E. Control Center and Gestures**
1. Tile list editor, layout style.
2. Hot-zone size and position.
3. Gesture mapping table.
4. Haptic strength.
5. Dynamic Island pill on/off, size, offset X/Y, supported activities.

**F. Widgets**
1. Widget corner radius, glass style per widget, padding.
2. Smart Stack rotation on/off.
3. Weather units, location (manual or device), refresh interval.

**G. Accessibility** (section 14 items).

**H. Permissions and Health** (section 6 health card).

**I. Performance and Battery**
1. Quality (Ultra/High/Balanced/Battery/Adaptive).
2. Max live blur panels.
3. Target FPS 60/90/120.
4. Disable effects when battery under X%.
5. FPS overlay (developer).

**J. Themes**
1. Save current look as a theme with name and thumbnail.
2. 12 built-in presets: iOS Light, iOS Dark, Midnight Glass, Sunset Liquid, Aurora, Mono Tinted, Pastel, Neon, Forest, Ocean, Rose, Graphite.
3. Export `.glasstheme` (zip with JSON + wallpaper + icon overrides), import via file picker or share intent, QR code share.
4. Schedule themes (day/night/location).

**K. Backup and Reset**
1. Backup layout (home pages, folders, widgets) to a JSON file, restore.
2. Reset layout, reset theme, reset everything with typed confirmation.

**L. About**
1. Version, licenses, privacy policy text, contact, "Rate".
2. Hidden developer menu (tap version 7 times).

Every setting must apply immediately (collect DataStore `Flow` → recompose the whole launcher). No setting may require restarting the app.

## 16. REAL-TIME APPLY ARCHITECTURE

1. A single `StateFlow<ThemeSnapshot>` (immutable data class) is the single source of truth. All glass surfaces, icons, widgets, overlays and the wallpaper service read it.
2. The launcher, overlays (another process/service context) and the live wallpaper share state through a bound `ThemeBus` (in-process `SharedFlow`) plus a `ContentProvider`/DataStore observer fallback if the wallpaper service runs in another process.
3. Debounce heavy recomputation (icon regeneration) by 150 ms, but render slider changes instantly using the cheap path (shader uniforms).
4. Icon regeneration runs in a background pool with progressive replacement: placeholders first, high quality later, no flicker (cross-fade 120 ms).
5. When the system theme, wallpaper, or font scale changes, recompute within one frame budget plus background work.

## 17. DATA MODEL (Room + DataStore)

1. `HomeItem`: id, type (APP/FOLDER/WIDGET/SHORTCUT), packageName, className, userHandle, pageIndex, cellX, cellY, spanX, spanY, freeX, freeY, parentFolderId, label override.
2. `FolderEntity`, `PageEntity`, `WidgetEntity` (appWidgetId, provider, size).
3. `ThemeEntity`: id, name, json, thumbnailPath, createdAt, builtIn.
4. `WallpaperEntity`: id, source, remoteId, localPath, author, url, favorite, appliedAt.
5. `IconOverride`: package, style, customPath, packEntry.
6. Migrations defined and tested from version 1.
7. Settings in Proto DataStore with defaults; schema versioned.

## 18. NETWORKING DETAILS

1. Retrofit services for Unsplash, Pexels, Pixabay, Wallhaven, plus generic feed.
2. Central `OkHttpClient`: timeouts 15/30 s, retry with exponential backoff for idempotent calls, disk cache 50 MB, certificate pinning NOT applied (public APIs), cleartext blocked via `network_security_config.xml` (HTTPS only).
3. Rate-limit handling (HTTP 429 → show "try later", respect `Retry-After`).
4. Offline mode: show cached pages and curated gallery, queue downloads for later.
5. Never log API keys. Redact in logs.
6. Keys are entered by the user at runtime. Do not embed any real key in code. Provide a `local.properties` optional dev key reading through BuildConfig for developers only.

## 19. LANGUAGES

1. English default, plus Urdu, Hindi, Arabic, Spanish, Turkish, Indonesian strings in `strings.xml` files.
2. Use `AppCompatDelegate.setApplicationLocales` for per-app language at runtime.
3. All strings externalized, none hard-coded in Compose.

## 20. SECURITY AND PRIVACY

1. No analytics, no ads, no tracking. Everything is on-device.
2. The accessibility service and notification listener only read what is needed for the described features.
3. Export files never include API keys.
4. WebView hardened as in section 12.2, and URLs validated before loading (https/http only).
5. FileProvider paths limited to exact folders.
6. Show a clear in-app privacy page.

## 21. ERROR HANDLING AND EDGE CASES (handle all)

1. Launcher crash loop protection: if the launcher crashes 3 times within 60 s, fall back to a safe mode (no glass effects, default grid) and show a repair screen.
2. Uninstalled/updated app broadcasts: update grid and cache instantly (`LauncherApps.Callback`).
3. Work profile and multiple users: respect `UserHandle` and show badge.
4. Foldables and tablets: responsive grid, two-pane settings, dock adjustments.
5. Landscape layout.
6. Process death: restore edit mode state, current page, open folder.
7. Huge wallpapers: downsample to 2x screen size max, avoid OOM, release bitmaps.
8. Device without gyroscope: disable sheen tilt silently.
9. Devices below API 31: glass uses fallback pipeline automatically and shows a small "Compatibility mode" chip in Settings.
10. Permission revoked at runtime: features degrade gracefully with banner.

## 22. TESTING

1. Unit tests: icon cache keys, theme JSON serialization, color contrast function, grid placement algorithm, wallpaper URL validation.
2. Compose UI tests: onboarding flow, settings search, edit mode drag and drop.
3. Macrobenchmark + baseline profile for launcher startup (< 400 ms cold to first frame).
4. Manual QA checklist file `QA.md` with at least 60 items.

## 23. BUILD AND DELIVERY

1. Provide complete, ready-to-open Android Studio project: `settings.gradle.kts`, root and app `build.gradle.kts`, `libs.versions.toml`, `gradle.properties`, `proguard-rules.pro`, `.gitignore`, `README.md`.
2. Provide a GitHub Actions workflow `.github/workflows/build.yml` that builds a **debug APK** and uploads it as an artifact, and builds a signed release when secrets exist.
3. Provide exact commands: `./gradlew assembleDebug`, install via `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
4. README includes: how to set as default launcher, how to enable accessibility (with screenshots description), how to add API keys, how to revert to the old launcher, and troubleshooting per phone brand.

## 24. OUTPUT FORMAT (very important)

1. First print the **file tree**.
2. Then output files **one by one**, each in its own code block, with the exact path as a heading above it. Start with Gradle files, then manifest and resources, then `glass/`, `icons/`, `launcher/`, `wallpaper/`, `overlay/`, `access/`, `settings/`, `theme/`, `data/`.
3. Every file must be complete and compile together. No pseudo-code, no "rest of code here".
4. If the answer is too long for one reply, continue in the next reply with "CONTINUE: next file is <path>", never skip files, never summarize instead of writing code.
5. After all files, print a **verification checklist**: each feature in this prompt mapped to the file/function that implements it.
6. At the very end, list the **known limitations** honestly (what Android does not allow) and the optional API keys the user may add.

## 25. QUALITY BAR (acceptance criteria)

1. App installs and launches on Android 8 to 15 without crash.
2. Set as default launcher works; home, dock, app library, folders, widgets function.
3. Every slider in Settings changes the preview and the real launcher within 100 ms.
4. Glass looks convincing: visible blur of wallpaper, bright rim, subtle refraction at edges, soft shadows.
5. Wallpaper Hub can: browse curated offline gallery, add an API key and browse online, open any website in the in-app browser and download an image, preview, edit and set as home/lock/both.
6. Accessibility service runs, performs global gestures, and has a visible status.
7. The GlassOS app icon is a liquid glass icon, and alternate icons can be switched.
8. No hard-coded secrets, no ads, no analytics.
9. Frame time stays under 16 ms on a mid-range device in normal use.
10. All code compiles with zero errors and zero blocking warnings.

## 26. FUTURE-PROOFING (also implement hooks, not full features)

1. Plugin interface `GlassPlugin` for third-party widgets and effects.
2. Theme marketplace JSON endpoint (configurable URL) — just the client.
3. Cloud-free backup through Storage Access Framework.
4. Remote config disabled by default.
5. Feature flags in DataStore for experimental effects (water ripple on touch, depth wallpaper using a segmentation mask via ML Kit subject segmentation, haptic-synced sheen).

## 27. START NOW

Begin with step 24.1 (file tree) and write the code in the order described. Do not ask me questions. If something is ambiguous, choose the most reasonable option, state your assumption in one line, and continue.
