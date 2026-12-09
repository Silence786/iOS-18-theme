package com.glassos.icons

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.util.LruCache
import com.glassos.data.IconOverrideDao
import com.glassos.data.IconOverrideEntity
import com.glassos.glass.BackdropCache
import com.glassos.glass.IconStyle
import com.glassos.glass.ThemeSnapshot
import com.glassos.util.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipInputStream

data class IconPackInfo(
    val packageName: String,
    val label: String
)

class IconEngine(
    private val context: Context,
    private val iconOverrideDao: IconOverrideDao,
    private val backdropCache: BackdropCache
) {
    private val cacheIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val memoryCache = object : LruCache<String, Bitmap>(160) {}
    private val diskDir: File by lazy {
        File(context.cacheDir, "icon_cache").apply { mkdirs() }
    }

    private var lastAliasSwitchMs = 0L

    private val _cacheVersion = MutableStateFlow(0L)
    val cacheVersion: StateFlow<Long> = _cacheVersion.asStateFlow()

    suspend fun getOverridesMap(): Map<String, IconOverrideEntity> = withContext(Dispatchers.IO) {
        iconOverrideDao.getOverridesOnce().associateBy { it.packageName }
    }

    fun buildCacheKey(packageName: String, snapshot: ThemeSnapshot, overrideHash: Int = 0): String {
        val styleHash = listOf(
            snapshot.iconStyle.name,
            snapshot.iconShape.name,
            snapshot.themeMode.name,
            snapshot.useBuiltInIosDarkPack,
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
            "hd288_v3",
            overrideHash
        ).joinToString("_").hashCode()
        return "${packageName}_$styleHash"
    }

    suspend fun getRenderedIcon(
        packageName: String,
        className: String,
        userHandle: UserHandle = Process.myUserHandle(),
        snapshot: ThemeSnapshot,
        label: String = "",
        preloadedOverrides: Map<String, IconOverrideEntity>? = null
    ): Bitmap? = withContext(Dispatchers.IO) {
        val override = if (preloadedOverrides != null) {
            preloadedOverrides[packageName]
        } else {
            iconOverrideDao.getOverridesOnce().find { it.packageName == packageName }
        }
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

        val rendered = renderFresh(packageName, className, label, userHandle, snapshot, override)
        memoryCache.put(key, rendered)
        try {
            FileOutputStream(diskFile).use { out ->
                val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                rendered.compress(fmt, 94, out)
            }
        } catch (t: Throwable) {
            Logger.w("IconEngine", "Failed writing icon disk cache", t)
        }
        rendered
    }

    private fun renderFresh(
        packageName: String,
        className: String,
        label: String,
        userHandle: UserHandle,
        snapshot: ThemeSnapshot,
        override: IconOverrideEntity?
    ): Bitmap {
        val styleOverride = override?.style?.takeIf { it.isNotBlank() }?.let { name ->
            runCatching { IconStyle.valueOf(name) }.getOrNull()
        }
        val effectiveStyle = styleOverride ?: snapshot.iconStyle

        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val activities = try {
            launcherApps?.getActivityList(packageName, userHandle) ?: emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
        val activityInfo = activities.find { it.componentName.className == className } ?: activities.firstOrNull()
        val resolvedLabel = label.ifBlank { activityInfo?.label?.toString() ?: packageName }

        if (snapshot.useBuiltInIosDarkPack &&
            override?.customPath.isNullOrBlank() &&
            styleOverride == null &&
            snapshot.selectedIconPack.isBlank() &&
            (effectiveStyle == IconStyle.IOS_DARK || effectiveStyle == IconStyle.LIQUID_GLASS)
        ) {
            Ios18DarkIconPack.renderIfMatched(
                packageName = packageName,
                label = resolvedLabel,
                snapshot = snapshot,
                size = 288
            )?.let { return it }
        }

        val pm = context.packageManager
        val rawDrawable = runCatching { activityInfo?.getBadgedIcon(0) }.getOrNull()
            ?: runCatching {
                if (className.isNotBlank()) pm.getActivityIcon(ComponentName(packageName, className)) else null
            }.getOrNull()
            ?: runCatching { pm.getApplicationIcon(packageName) }.getOrNull()
            ?: runCatching { pm.defaultActivityIcon }.getOrNull()

        val customBmp = override?.customPath?.takeIf { it.isNotBlank() }?.let { path ->
            BitmapFactory.decodeFile(path)
        } ?: loadFromIconPackIfSelected(snapshot.selectedIconPack, override?.packEntry ?: "$packageName/$className")

        if (rawDrawable == null && customBmp == null) {
            return GlassIconRenderer.renderMonogramFallback(resolvedLabel, snapshot)
        }

        val safeDrawable = rawDrawable ?: android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)
        val backdrop = backdropCache.analysis.value.lightBlurBitmap
        return GlassIconRenderer.render(
            rawIcon = safeDrawable,
            snapshot = snapshot,
            styleOverride = styleOverride,
            customForeground = customBmp,
            backdropSample = backdrop
        )
    }

    fun invalidatePackage(packageName: String) {
        val prefix = "${packageName}_"
        memoryCache.snapshot().keys.filter { it.startsWith(prefix) }.forEach { memoryCache.remove(it) }
        cacheIoScope.launch {
            diskDir.listFiles { f -> f.name.startsWith(prefix) }?.forEach { it.delete() }
            _cacheVersion.value++
        }
    }

    fun clearCache() {
        memoryCache.evictAll()
        cacheIoScope.launch {
            diskDir.listFiles()?.forEach { it.delete() }
            _cacheVersion.value++
        }
    }

    suspend fun saveCustomAppIcon(
        packageName: String,
        styleOverride: IconStyle?,
        customImageUri: Uri?,
        resetToDefault: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val customDir = File(context.filesDir, "custom_icons").apply { mkdirs() }
            val destFile = File(customDir, "${packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.png")

            if (resetToDefault) {
                if (destFile.exists()) destFile.delete()
                iconOverrideDao.deleteOverride(packageName)
                invalidatePackage(packageName)
                return@withContext Result.success(Unit)
            }

            val existing = iconOverrideDao.getOverridesOnce().find { it.packageName == packageName }
            var customPath = existing?.customPath ?: ""
            if (customImageUri != null) {
                val bytes = context.contentResolver.openInputStream(customImageUri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(IllegalStateException("Unable to read selected icon file"))
                val raw = decodeBoundedBitmap(bytes, 512)
                    ?: return@withContext Result.failure(IllegalArgumentException("Selected file is not a valid image (PNG/JPG/WebP)"))
                customPath = saveScaledIconPng(destFile, raw)
                raw.recycle()
            }

            val styleStr = styleOverride?.name ?: ""
            if (styleStr.isBlank() && customPath.isBlank()) {
                iconOverrideDao.deleteOverride(packageName)
            } else {
                iconOverrideDao.upsertOverride(
                    IconOverrideEntity(
                        packageName = packageName,
                        style = styleStr,
                        customPath = customPath,
                        packEntry = existing?.packEntry ?: ""
                    )
                )
            }
            invalidatePackage(packageName)
            Result.success(Unit)
        } catch (t: Throwable) {
            Logger.e("IconEngine", "Failed saving custom app icon", t)
            Result.failure(t)
        }
    }

    suspend fun importCustomIconPackZip(
        zipUri: Uri,
        installedPackageAndLabels: List<Pair<String, String>>
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(zipUri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("Cannot open icon pack file"))
            val customDir = File(context.filesDir, "custom_icons").apply { mkdirs() }
            val pkgLookup = installedPackageAndLabels.associate { it.first.lowercase(Locale.US) to it.first }
            val labelLookup = installedPackageAndLabels.associate {
                normalizeName(it.second) to it.first
            }

            var appliedCount = 0
            ZipInputStream(BufferedInputStream(bytes.inputStream())).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val fileName = entry.name.substringAfterLast('/')
                        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
                        if (ext in setOf("png", "jpg", "jpeg", "webp")) {
                            val base = fileName.substringBeforeLast('.')
                            val matchedPkg = pkgLookup[base.lowercase(Locale.US)]
                                ?: pkgLookup[base.replace('_', '.').lowercase(Locale.US)]
                                ?: labelLookup[normalizeName(base)]
                            if (matchedPkg != null) {
                                val imgBytes = zis.readBytes()
                                val raw = decodeBoundedBitmap(imgBytes, 512)
                                if (raw != null) {
                                    val dest = File(customDir, "${matchedPkg.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.png")
                                    val path = saveScaledIconPng(dest, raw)
                                    raw.recycle()
                                    val existing = iconOverrideDao.getOverridesOnce().find { it.packageName == matchedPkg }
                                    iconOverrideDao.upsertOverride(
                                        IconOverrideEntity(
                                            packageName = matchedPkg,
                                            style = existing?.style ?: "",
                                            customPath = path,
                                            packEntry = existing?.packEntry ?: ""
                                        )
                                    )
                                    appliedCount++
                                }
                            }
                        }
                    }
                    entry = zis.nextEntry
                }
            }
            if (appliedCount > 0) {
                clearCache()
            }
            Result.success(appliedCount)
        } catch (t: Throwable) {
            Logger.e("IconEngine", "Failed importing icon pack zip", t)
            Result.failure(t)
        }
    }

    private fun normalizeName(raw: String): String =
        raw.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")

    private fun decodeBoundedBitmap(bytes: ByteArray, maxDim: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        var sample = 1
        var w = opts.outWidth
        var h = opts.outHeight
        while (w / (sample * 2) >= maxDim && h / (sample * 2) >= maxDim) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }

    private fun saveScaledIconPng(destFile: File, raw: Bitmap): String {
        val size = 288
        val scaled = Bitmap.createScaledBitmap(raw, size, size, true)
        FileOutputStream(destFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        if (scaled !== raw) scaled.recycle()
        return destFile.absolutePath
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
