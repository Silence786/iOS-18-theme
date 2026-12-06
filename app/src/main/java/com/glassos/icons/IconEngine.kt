package com.glassos.icons

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Process
import android.os.UserHandle
import android.util.LruCache
import com.glassos.data.IconOverrideDao
import com.glassos.data.IconOverrideEntity
import com.glassos.glass.BackdropCache
import com.glassos.glass.IconStyle
import com.glassos.glass.ThemeSnapshot
import com.glassos.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream

data class IconPackInfo(
    val packageName: String,
    val label: String
)

class IconEngine(
    private val context: Context,
    private val iconOverrideDao: IconOverrideDao,
    private val backdropCache: BackdropCache
) {
    private val memoryCache = object : LruCache<String, Bitmap>(80) {}
    private val diskDir: File by lazy {
        File(context.cacheDir, "icon_cache").apply { mkdirs() }
    }

    private var lastAliasSwitchMs = 0L

    private val _cacheVersion = MutableStateFlow(0L)
    val cacheVersion: StateFlow<Long> = _cacheVersion.asStateFlow()

    fun buildCacheKey(packageName: String, snapshot: ThemeSnapshot, overrideHash: Int = 0): String {
        val styleHash = listOf(
            snapshot.iconStyle.name,
            snapshot.iconShape.name,
            snapshot.themeMode.name,
            snapshot.squircleExponent,
            snapshot.iconGloss,
            snapshot.iconRimLight,
            snapshot.iconInnerShadow,
            snapshot.iconGlyphScale,
            snapshot.iconPaddingDp,
            snapshot.iconSaturation,
            snapshot.effectiveAccentColor().value.toString(),
            snapshot.selectedIconPack,
            snapshot.legacyBgHandling,
            "hd288",
            overrideHash
        ).joinToString("_").hashCode()
        return "${packageName}_$styleHash"
    }

    suspend fun getRenderedIcon(
        packageName: String,
        className: String,
        userHandle: UserHandle = Process.myUserHandle(),
        snapshot: ThemeSnapshot
    ): Bitmap? = withContext(Dispatchers.IO) {
        val override = iconOverrideDao.getOverridesOnce().find { it.packageName == packageName }
        val overrideHash = override?.hashCode() ?: 0
        val key = buildCacheKey(packageName, snapshot, overrideHash)

        memoryCache.get(key)?.let { return@withContext it }

        val diskFile = File(diskDir, "$key.webp")
        if (diskFile.exists()) {
            BitmapFactory.decodeFile(diskFile.absolutePath)?.let { bmp ->
                memoryCache.put(key, bmp)
                return@withContext bmp
            }
        }

        val rendered = renderFresh(packageName, className, userHandle, snapshot, override) ?: return@withContext null
        memoryCache.put(key, rendered)
        try {
            FileOutputStream(diskFile).use { out ->
                rendered.compress(Bitmap.CompressFormat.WEBP_LOSSY, 96, out)
            }
        } catch (t: Throwable) {
            Logger.w("IconEngine", "Failed writing icon disk cache", t)
        }
        rendered
    }

    private fun renderFresh(
        packageName: String,
        className: String,
        userHandle: UserHandle,
        snapshot: ThemeSnapshot,
        override: IconOverrideEntity?
    ): Bitmap? {
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return null
        val activities = try {
            launcherApps.getActivityList(packageName, userHandle)
        } catch (_: Throwable) {
            emptyList()
        }
        val activityInfo = activities.find { it.componentName.className == className } ?: activities.firstOrNull()
        val rawDrawable = try {
            activityInfo?.getBadgedIcon(0) ?: context.packageManager.getApplicationIcon(packageName)
        } catch (_: Throwable) {
            return null
        }

        val customBmp = override?.customPath?.takeIf { it.isNotBlank() }?.let { path ->
            BitmapFactory.decodeFile(path)
        } ?: loadFromIconPackIfSelected(snapshot.selectedIconPack, override?.packEntry ?: "$packageName/$className")

        val styleOverride = override?.style?.takeIf { it.isNotBlank() }?.let { name ->
            runCatching { IconStyle.valueOf(name) }.getOrNull()
        }

        val backdrop = backdropCache.analysis.value.lightBlurBitmap
        return GlassIconRenderer.render(
            rawIcon = rawDrawable,
            snapshot = snapshot,
            styleOverride = styleOverride,
            customForeground = customBmp,
            backdropSample = backdrop
        )
    }

    fun clearCache() {
        memoryCache.evictAll()
        diskDir.listFiles()?.forEach { it.delete() }
        _cacheVersion.value++
    }

    fun discoverIconPacks(): List<IconPackInfo> {
        val pm = context.packageManager
        val intents = listOf(
            Intent("org.adw.launcher.THEMES"),
            Intent("com.novalauncher.THEME")
        )
        val seen = LinkedHashMap<String, IconPackInfo>()
        for (intent in intents) {
            val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (!seen.containsKey(pkg)) {
                    seen[pkg] = IconPackInfo(pkg, info.loadLabel(pm).toString())
                }
            }
        }
        return seen.values.toList()
    }

    private fun loadFromIconPackIfSelected(packPackage: String, componentKey: String): Bitmap? {
        if (packPackage.isBlank()) return null
        return try {
            val packRes = context.packageManager.getResourcesForApplication(packPackage)
            val appFilterId = packRes.getIdentifier("appfilter", "xml", packPackage)
            if (appFilterId == 0) return null
            val parser = packRes.getXml(appFilterId)
            var matchedDrawable: String? = null
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name == "item") {
                    val comp = parser.getAttributeValue(null, "component") ?: ""
                    val drawable = parser.getAttributeValue(null, "drawable")
                    if (comp.contains(componentKey, ignoreCase = true) && !drawable.isNullOrBlank()) {
                        matchedDrawable = drawable
                        break
                    }
                }
                parser.next()
            }
            val resId = matchedDrawable?.let { packRes.getIdentifier(it, "drawable", packPackage) } ?: 0
            if (resId != 0) {
                val d = packRes.getDrawable(resId, null)
                Bitmap.createBitmap(288, 288, Bitmap.Config.ARGB_8888).also { bmp ->
                    val c = android.graphics.Canvas(bmp)
                    d.setBounds(0, 0, 288, 288)
                    d.draw(c)
                }
            } else null
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Switches the GlassOS app's own launcher icon at runtime using activity-alias with a 2s safety guard.
     */
    fun switchAlternateAppIcon(aliasKey: String): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastAliasSwitchMs < 2000L) return false
        lastAliasSwitchMs = now

        val aliases = mapOf(
            "default" to "com.glassos.MainAliasDefault",
            "clear" to "com.glassos.MainAliasClear",
            "dark" to "com.glassos.MainAliasDark",
            "tinted" to "com.glassos.MainAliasTinted",
            "rainbow" to "com.glassos.MainAliasRainbow",
            "mono" to "com.glassos.MainAliasMono"
        )
        val targetAlias = aliases[aliasKey] ?: aliases.getValue("default")
        val pm = context.packageManager

        aliases.values.forEach { cls ->
            val state = if (cls == targetAlias) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            pm.setComponentEnabledSetting(
                ComponentName(context.packageName, cls),
                state,
                PackageManager.DONT_KILL_APP
            )
        }
        return true
    }
}
