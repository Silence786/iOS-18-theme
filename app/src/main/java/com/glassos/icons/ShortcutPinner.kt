package com.glassos.icons

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.glassos.MainActivity
import com.glassos.glass.ThemeSnapshot

/**
 * Pins Liquid Glass shortcuts onto third-party launchers (Pixel, OneUI, Nova, etc.)
 * using ShortcutManagerCompat.requestPinShortcut and IconCompat.createWithAdaptiveBitmap.
 */
class ShortcutPinner(
    private val context: Context,
    private val iconEngine: IconEngine
) {
    fun isPinningSupported(): Boolean =
        ShortcutManagerCompat.isRequestPinShortcutSupported(context)

    fun pinGlassSettingsShortcut(): Boolean {
        if (!isPinningSupported()) return false
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "com.glassos.action.OPEN_SETTINGS"
        }
        val info = ShortcutInfoCompat.Builder(context, "glassos_settings_pin")
            .setShortLabel("GlassOS Settings")
            .setLongLabel("GlassOS 18 Settings")
            .setIcon(IconCompat.createWithResource(context, com.example.R.mipmap.ic_launcher))
            .setIntent(intent)
            .build()
        return ShortcutManagerCompat.requestPinShortcut(context, info, null)
    }

    fun pinWallpaperHubShortcut(): Boolean {
        if (!isPinningSupported()) return false
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "com.glassos.action.OPEN_WALLPAPERS"
        }
        val info = ShortcutInfoCompat.Builder(context, "glassos_wallpapers_pin")
            .setShortLabel("Wallpaper Hub")
            .setLongLabel("GlassOS Wallpaper Hub")
            .setIcon(IconCompat.createWithResource(context, com.example.R.mipmap.ic_launcher))
            .setIntent(intent)
            .build()
        return ShortcutManagerCompat.requestPinShortcut(context, info, null)
    }

    suspend fun pinAppWithGlassIcon(
        packageName: String,
        className: String,
        label: String,
        snapshot: ThemeSnapshot
    ): Boolean {
        if (!isPinningSupported()) return false
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        val bmp: Bitmap = iconEngine.getRenderedIcon(packageName, className, snapshot = snapshot)
            ?: return false
        val info = ShortcutInfoCompat.Builder(context, "glass_app_$packageName")
            .setShortLabel(label)
            .setLongLabel("$label (GlassOS)")
            .setIcon(IconCompat.createWithAdaptiveBitmap(bmp))
            .setIntent(launchIntent)
            .build()
        return ShortcutManagerCompat.requestPinShortcut(context, info, null)
    }
}
