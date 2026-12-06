# GlassOS 18 — Liquid Glass Theme & Launcher for Android

**GlassOS 18** transforms any Android 8.0+ (API 26+) device into a responsive, fluid **Liquid Glass** experience built with Jetpack Compose, Material 3, AGSL RuntimeShaders (Android 13+), RenderEffect real-time blur (Android 12+), and a high-speed Kawase/StackBlur backdrop pipeline (Android 8–11).

---

## Core Features

- **Custom Liquid Glass Launcher (`HOME`)**: Multi-page home grid (`4×5` to `6×8`), frosted floating Dock, automatic categorized **App Library** (alphabetical A–Z index + category buckets), expandable glass **Folders**, interactive **Jiggle Edit Mode** (`+` widget picker, resize/remove/reorder), and **Spotlight Search** with instant math (`6 * 7`) & unit conversion (`10 km to mi`).
- **Real-Time Liquid Glass Engine**:
  - **Android 13+ (API 33+)**: Live AGSL `RuntimeShader` specular rim sheen, chromatic refraction edge dispersion, subtle frost grain, and gyroscope tilt highlights.
  - **Android 12 (API 31–32)**: Native hardware `RenderEffect.createBlurEffect` + Compose specular highlights.
  - **Android 8–11 (API 26–30)**: Downsampled CPU StackBlur backdrop caching with pre-blurred wallpaper layers and Adaptive Quality scaling.
- **Liquid Glass Icon Engine**: Restyles installed app icons into iOS-inspired **Squircle** (`n = 4.2`), Circle, Rounded Square, Teardrop, Hexagon, or custom Superellipse shapes across 5 glass finishes (*Liquid Glass, Frosted Tile, Tinted Monochrome, Original, Outline Glass*), supports third-party icon packs (`ADW` / `Nova`), pinned home shortcuts, and runtime alternate GlassOS app icons (`activity-alias`).
- **Wallpaper Hub & Live Parallax Engine**: Curated gradient/mesh wallpapers out of the box, optional Unsplash/Pexels/Pixabay/Wallhaven/Custom JSON feeds, secure in-app WebView wallpaper picker, MediaStore download saving, WorkManager auto-changer, and a real-time gyroscope/touch `GlassLiveWallpaperService`.
- **Control Center, Notification Shade & Accessibility**: Pull-down Control Center & Notification overlays (`SYSTEM_ALERT_WINDOW`), expandable **Dynamic Island Pill** (media/timer/charging states), Notification Listener unread badges, and `GlassAccessibilityService` global actions (Lock Screen, Screenshot, Back, Home, Recents, Split Screen, Notifications, Quick Settings).
- **Theme Engine & Portability**: 8 built-in presets (*Liquid Clear, Midnight Smoke, Rose Quartz, Emerald Mist, Neon Cyber, Solar Gold, Monochrome Ink, High Contrast*), real-time theme tuning, and `.glasstheme` ZIP export/import + QR share code.

---

## Building an APK on GitHub (Automated CI/CD)

This repository includes `.github/workflows/build.yml`. Every push or pull request to `main` / `master` (or manual **Run workflow** in the **Actions** tab) automatically:
1. Runs JVM & Robolectric unit tests (`./gradlew :app:testDebugUnitTest`).
2. Builds `app-debug.apk` (`./gradlew :app:assembleDebug`).
3. Uploads **`GlassOS-18-debug-apk`** as a downloadable GitHub Actions artifact.

### Generating a Signed Release APK on GitHub
To also build **`GlassOS-18-release-apk`** (`assembleRelease` with R8 minification enabled):
1. Encode your `.jks` upload keystore to Base64:
   ```bash
   base64 -w 0 my-upload-key.jks
   ```
2. In your GitHub repository go to **Settings → Secrets and variables → Actions** and add:
   - `KEYSTORE_BASE64`: the single-line Base64 output
   - `STORE_PASSWORD`: your keystore password
   - `KEY_PASSWORD`: your key password (key alias `upload`)
3. Trigger the workflow on `main`/`master` or via **Actions → GlassOS 18 Android CI/CD → Run workflow**.

---

## Building Locally (Android Studio / CLI)

```bash
# Run unit tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug

# Output location:
# app/build/outputs/apk/debug/app-debug.apk
```

---

## Setting GlassOS 18 as Your Default Launcher

1. Open **GlassOS 18** and complete the onboarding cards (or open **Settings → Permissions & Health**).
2. Tap **Set Default Launcher** (opens Android's `Settings → Apps → Default apps → Home app`).
3. Choose **GlassOS 18** and press the **Home** button.

### How to Revert to Your Stock Launcher
- Open **Android Settings → Apps → Default apps → Home app** and select your manufacturer's default launcher (e.g., *One UI Home*, *Pixel Launcher*, *MIUI Launcher*), **or** open **GlassOS Settings → Permissions & Health → Revert to Stock Launcher**.

---

## Enabling Accessibility Service & Privacy Guarantee

1. Open **GlassOS Settings → Permissions & Health → Enable Accessibility**.
2. In Android **Settings → Accessibility → Installed apps / Downloaded services**, tap **GlassOS 18 Accessibility** and toggle it **On**.
3. Confirm the Android system prompt.

> **Strict Privacy Guarantee**: `GlassAccessibilityService` does **not** capture screen text, keystrokes, passwords, OTPs, or personal content (`canRetrieveWindowContent="false"`). It only detects global navigation gestures/hot-zones and reads `TYPE_WINDOW_STATE_CHANGED` package names locally on-device to refresh overlays.

---

## Adding Optional Wallpaper API Keys (Never Stored in Code)

Out of the box, GlassOS 18 works **without any API key** using built-in curated aurora gradients and public Wallhaven search.
To unlock **Unsplash**, **Pexels**, or **Pixabay** inside the Wallpaper Hub:
1. Open **GlassOS 18 → Wallpaper Hub** (or **Settings → Wallpapers**).
2. Tap **Wallpaper API Keys** (the key icon in the top bar).
3. Paste your personal API key for Unsplash, Pexels, or Pixabay and tap **Save**.
   - Keys are encrypted locally on-device using Android `EncryptedSharedPreferences` (AES-256) and are **never** included in exported `.glasstheme` files.

---

## OEM Troubleshooting (Xiaomi / Oppo / Vivo / Samsung)

Some manufacturers aggressively kill background overlays and accessibility services:
- **Xiaomi / Redmi / POCO (MIUI / HyperOS)**: Enable **Autostart** in *App Info*, set Battery Saver to **No restrictions**, and enable **Display pop-up windows while running in the background** (needed for Control Center overlays).
- **Oppo / Realme / OnePlus (ColorOS / OxygenOS)**: Enable **Allow auto-launch** and lock GlassOS 18 in Recents.
- **Vivo / iQOO (Funtouch OS)**: Enable **Autostart** and **Display over other apps** in *iManager*.
- **Samsung (One UI)**: Under *Battery → Background usage limits*, add GlassOS 18 to **Never sleeping apps** so the Live Wallpaper and Control Center hot-zone stay responsive.

---

## Honest Android Platform Limitations

Without root or system-level firmware signing, Android enforces strict app sandboxing:
- GlassOS 18 **cannot** modify the internal UI of third-party apps (e.g., WhatsApp, Chrome, Play Store) or override the system Lock Screen's secure biometric/PIN challenge.
- On Android 8–11 (API 26–30), real-time window-behind blur is unavailable to normal apps; GlassOS 18 automatically activates its downsampled StackBlur backdrop cache so frosted cards still render smoothly at 60 fps.
- Notification unread dots/counts require granting **Notification Access**; otherwise launcher icons work normally without badges.
