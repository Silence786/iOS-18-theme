package com.glassos.theme

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import com.glassos.data.IconOverrideDao
import com.glassos.data.IconOverrideEntity
import com.glassos.data.SettingsStore
import com.glassos.data.ThemeDao
import com.glassos.data.ThemeEntity
import com.glassos.glass.FontChoice
import com.glassos.glass.GlassPreset
import com.glassos.glass.IconShape
import com.glassos.glass.IconStyle
import com.glassos.glass.ThemeMode
import com.glassos.glass.ThemeSnapshot
import com.glassos.icons.IconEngine
import com.glassos.util.Logger
import com.glassos.wallpaper.WallpaperApplier
import com.glassos.wallpaper.WallpaperTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ThemeExporter(
    private val context: Context,
    private val settingsStore: SettingsStore,
    private val iconOverrideDao: IconOverrideDao,
    private val themeDao: ThemeDao? = null,
    private val iconEngine: IconEngine? = null,
    private val wallpaperApplier: WallpaperApplier? = null
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
        prettyPrint = true
    }

    private suspend fun buildCurrentPackage(
        name: String,
        wallpaperBitmap: Bitmap? = null
    ): Pair<ThemePackage, List<IconOverrideEntity>> {
        val overrides = iconOverrideDao.getOverridesOnce()
        val overridesArr = buildJsonArray {
            overrides.forEach { ov ->
                add(
                    buildJsonObject {
                        put("pkg", ov.packageName)
                        put("style", ov.style)
                        put("pack", ov.packEntry)
                    }
                )
            }
        }
        val wallpaperB64 = wallpaperBitmap?.let { bmp ->
            val baos = ByteArrayOutputStream()
            val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            bmp.compress(fmt, 82, baos)
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        }
        val pkg = ThemePackage(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank { "Silence iOS 18 Theme" },
            snapshot = settingsStore.snapshot.value,
            wallpaperDataBase64 = wallpaperB64,
            iconOverridesJson = overridesArr.toString()
        )
        return pkg to overrides
    }

    /**
     * Exports current theme as a .glasstheme ZIP archive containing theme.json + custom icon PNGs.
     * Security guarantee: API keys are NEVER included in exported files.
     */
    suspend fun exportCurrentTheme(
        name: String,
        wallpaperBitmap: Bitmap? = null
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "themes").apply { mkdirs() }
        val safeName = name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "glass_theme" }
        val outFile = File(dir, "$safeName.glasstheme")
        val (pkg, overrides) = buildCurrentPackage(name, wallpaperBitmap)

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            zos.putNextEntry(ZipEntry("theme.json"))
            zos.write(json.encodeToString(pkg).toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            overrides.forEach { ov ->
                if (ov.customPath.isNotBlank()) {
                    val f = File(ov.customPath)
                    if (f.exists() && f.isFile) {
                        zos.putNextEntry(ZipEntry("icons/${ov.packageName}.png"))
                        zos.write(f.readBytes())
                        zos.closeEntry()
                    }
                }
            }
        }
        outFile
    }

    /**
     * Exports current theme as a standalone, human-readable .json file.
     * Security guarantee: API keys are NEVER included.
     */
    suspend fun exportCurrentThemeJson(
        name: String,
        wallpaperBitmap: Bitmap? = null
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "themes").apply { mkdirs() }
        val safeName = name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "glass_theme" }
        val outFile = File(dir, "$safeName.json")
        val (pkg, _) = buildCurrentPackage(name, wallpaperBitmap)
        outFile.writeText(json.encodeToString(pkg), Charsets.UTF_8)
        outFile
    }

    fun shareThemeFile(file: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val mime = if (file.extension.equals("json", ignoreCase = true)) {
            "application/json"
        } else {
            "application/octet-stream"
        }
        return Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun importFromUri(uri: Uri): Result<ThemePackage> = withContext(Dispatchers.IO) {
        try {
            val displayName = resolveDisplayName(uri)
            val fallbackName = displayName
                ?.substringBeforeLast('.')
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: "Imported Theme"

            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Cannot open selected file"))
            val rawBytes = stream.use { it.readBytes() }
            if (rawBytes.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Selected file is empty"))
            }

            var themeJson: String? = null
            var extraWallpaperBytes: ByteArray? = null
            val extraIconBytes = LinkedHashMap<String, ByteArray>()

            val isZip = rawBytes.size >= 2 && rawBytes[0] == 0x50.toByte() && rawBytes[1] == 0x4B.toByte()
            if (isZip) {
                ZipInputStream(BufferedInputStream(rawBytes.inputStream())).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val name = entry.name
                            when {
                                name.equals("theme.json", ignoreCase = true) -> {
                                    themeJson = zis.readBytes().toString(Charsets.UTF_8)
                                }
                                name.endsWith(".json", ignoreCase = true) && themeJson == null -> {
                                    themeJson = zis.readBytes().toString(Charsets.UTF_8)
                                }
                                name.substringAfterLast('/').startsWith("wallpaper", ignoreCase = true) -> {
                                    extraWallpaperBytes = zis.readBytes()
                                }
                                name.startsWith("icons/", ignoreCase = true) -> {
                                    val filePart = name.substringAfter("icons/").substringBeforeLast('.')
                                    if (filePart.isNotBlank()) {
                                        extraIconBytes[filePart] = zis.readBytes()
                                    }
                                }
                            }
                        }
                        entry = zis.nextEntry
                    }
                }
            } else {
                themeJson = decodeTextBytes(rawBytes)
            }

            val parsed = themeJson?.let { raw ->
                parseThemeJson(raw, fallbackName = fallbackName, baseSnapshot = settingsStore.snapshot.value)
            } ?: return@withContext Result.failure(
                IllegalArgumentException("Invalid theme JSON or .glasstheme archive")
            )

            applyImportedPackage(parsed, extraIconBytes, extraWallpaperBytes)
            Result.success(parsed)
        } catch (t: Throwable) {
            Logger.e("ThemeExporter", "Import failed", t)
            Result.failure(t)
        }
    }

    suspend fun importFromJsonText(
        rawText: String,
        sourceName: String = "Imported JSON Theme"
    ): Result<ThemePackage> = withContext(Dispatchers.IO) {
        try {
            val parsed = parseThemeJson(
                rawInput = rawText,
                fallbackName = sourceName,
                baseSnapshot = settingsStore.snapshot.value
            ) ?: return@withContext Result.failure(
                IllegalArgumentException("Unrecognized theme JSON structure")
            )
            applyImportedPackage(parsed, emptyMap(), null)
            Result.success(parsed)
        } catch (t: Throwable) {
            Logger.e("ThemeExporter", "JSON import failed", t)
            Result.failure(t)
        }
    }

    private suspend fun applyImportedPackage(
        parsed: ThemePackage,
        extraIconBytes: Map<String, ByteArray>,
        extraWallpaperBytes: ByteArray?
    ) {
        val cur = settingsStore.snapshot.value
        val appliedSnapshot = parsed.snapshot.copy(
            onboardingCompleted = cur.onboardingCompleted,
            appLanguageTag = cur.appLanguageTag
        )
        settingsStore.replaceSnapshot(appliedSnapshot)

        val wallpaperRawBytes = extraWallpaperBytes ?: parsed.wallpaperDataBase64
            ?.takeIf { it.isNotBlank() }
            ?.let { b64 ->
                val clean = b64.substringAfter("base64,", b64)
                runCatching { Base64.decode(clean, Base64.DEFAULT) }.getOrNull()
            }
        if (wallpaperRawBytes != null && wallpaperRawBytes.isNotEmpty()) {
            runCatching {
                val bmp = BitmapFactory.decodeByteArray(wallpaperRawBytes, 0, wallpaperRawBytes.size)
                if (bmp != null) {
                    val wpDir = File(context.filesDir, "custom_theme_wallpapers").apply { mkdirs() }
                    val wpFile = File(wpDir, "imported_${System.currentTimeMillis()}.jpg")
                    FileOutputStream(wpFile).use { out ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    }
                    wallpaperApplier?.applyBitmap(bmp, WallpaperTarget.BOTH)
                    bmp.recycle()
                }
            }
        }

        val customIconsDir = File(context.filesDir, "custom_icons").apply { mkdirs() }
        val savedIconFiles = HashMap<String, String>()
        extraIconBytes.forEach { (pkgName, bytes) ->
            runCatching {
                val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (raw != null) {
                    val dest = File(customIconsDir, "${pkgName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.png")
                    val scaled = Bitmap.createScaledBitmap(raw, 288, 288, true)
                    FileOutputStream(dest).use { out ->
                        scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    if (scaled !== raw) scaled.recycle()
                    raw.recycle()
                    savedIconFiles[pkgName] = dest.absolutePath
                }
            }
        }

        val handledPkgs = HashSet<String>()
        parsed.iconOverridesJson?.takeIf { it.isNotBlank() }?.let { rawOverrides ->
            runCatching {
                when (val elem = lenientJson.parseToJsonElement(rawOverrides.trim())) {
                    is JsonArray -> {
                        elem.forEach { entry ->
                            val obj = entry as? JsonObject ?: return@forEach
                            val pkg = (obj["pkg"] as? JsonPrimitive)?.contentOrNull
                                ?: (obj["packageName"] as? JsonPrimitive)?.contentOrNull
                                ?: ""
                            if (pkg.isNotBlank()) {
                                handledPkgs.add(pkg)
                                iconOverrideDao.upsertOverride(
                                    IconOverrideEntity(
                                        packageName = pkg,
                                        style = (obj["style"] as? JsonPrimitive)?.contentOrNull ?: "",
                                        customPath = savedIconFiles[pkg] ?: "",
                                        packEntry = (obj["pack"] as? JsonPrimitive)?.contentOrNull ?: ""
                                    )
                                )
                            }
                        }
                    }
                    is JsonObject -> {
                        elem.forEach { (pkg, value) ->
                            val style = when (value) {
                                is JsonObject -> (value["style"] as? JsonPrimitive)?.contentOrNull ?: ""
                                is JsonPrimitive -> value.contentOrNull ?: ""
                                else -> ""
                            }
                            val pack = (value as? JsonObject)?.let { (it["pack"] as? JsonPrimitive)?.contentOrNull } ?: ""
                            if (pkg.isNotBlank()) {
                                handledPkgs.add(pkg)
                                iconOverrideDao.upsertOverride(
                                    IconOverrideEntity(
                                        packageName = pkg,
                                        style = style,
                                        customPath = savedIconFiles[pkg] ?: "",
                                        packEntry = pack
                                    )
                                )
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }
        savedIconFiles.forEach { (pkg, path) ->
            if (!handledPkgs.contains(pkg)) {
                iconOverrideDao.upsertOverride(
                    IconOverrideEntity(
                        packageName = pkg,
                        customPath = path
                    )
                )
            }
        }

        themeDao?.let { dao ->
            val entityId = parsed.id.ifBlank { "imported_${UUID.randomUUID().toString().take(8)}" }
            dao.insertTheme(
                ThemeEntity(
                    id = entityId,
                    name = parsed.name.ifBlank { "Imported Theme" },
                    json = settingsStore.encodeSnapshotJson(appliedSnapshot),
                    builtIn = false
                )
            )
        }

        iconEngine?.clearCache()
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
        }.getOrNull() ?: uri.lastPathSegment
    }

    private fun decodeTextBytes(bytes: ByteArray): String {
        val text = when {
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, Charsets.UTF_16LE)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, Charsets.UTF_16BE)
            else -> String(bytes, Charsets.UTF_8)
        }
        return text.trimStart('\uFEFF').trim()
    }

    fun encodeCompactShareCode(): String {
        val raw = settingsStore.encodeSnapshotJson(settingsStore.snapshot.value)
        return "glassos://theme?d=" + Base64.encodeToString(
            raw.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP
        )
    }

    fun buildShareMatrix(payload: String, size: Int = 21): Array<BooleanArray> {
        val grid = Array(size) { BooleanArray(size) }
        fun drawFinder(ox: Int, oy: Int) {
            for (y in 0 until 7) for (x in 0 until 7) {
                val border = x == 0 || x == 6 || y == 0 || y == 6
                val center = x in 2..4 && y in 2..4
                grid[oy + y][ox + x] = border || center
            }
        }
        drawFinder(0, 0)
        drawFinder(size - 7, 0)
        drawFinder(0, size - 7)
        val bytes = payload.toByteArray(Charsets.UTF_8)
        var idx = 0
        for (y in 0 until size) {
            for (x in 0 until size) {
                val inFinder = (x < 8 && y < 8) || (x >= size - 8 && y < 8) || (x < 8 && y >= size - 8)
                if (!inFinder) {
                    val b = bytes[idx % bytes.size].toInt()
                    grid[y][x] = ((b shr (idx % 8)) and 1) == 1
                    idx++
                }
            }
        }
        return grid
    }

    companion object {
        private val lenientJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            isLenient = true
            coerceInputValues = true
        }

        private val recognizedKeys = setOf(
            "snapshot", "settings", "themeMode", "theme_mode", "darkMode", "dark_mode",
            "accentColorHex", "accentColor", "accent_color", "accent",
            "glassPreset", "glass_preset", "preset", "blurRadiusDp", "blurRadius", "blur",
            "tintOpacity", "tint_opacity", "opacity", "saturationBoost", "brightnessShift",
            "refractionStrength", "chromaticAberration", "specularRimIntensity", "cornerScale",
            "fontChoice", "fontScale", "boldText", "appAnimStyle",
            "gridColumns", "grid_columns", "columns", "gridRows", "grid_rows", "rows",
            "iconSizeScale", "showIconLabels", "iconStyle", "icon_style", "iconShape", "icon_shape",
            "squircleExponent", "iconGloss", "iconRimLight", "useBuiltInIosDarkPack",
            "dynamicIslandEnabled", "lockScreenOverlayEnabled", "lockClockColorHex",
            "wallpaperDataBase64", "wallpaperBase64", "wallpaper", "iconOverridesJson", "iconOverrides"
        )

        /**
         * Pure-Kotlin JSON parser accepting:
         * 1) Full/partial ThemePackage JSON (with or without id/name/defaults)
         * 2) Wrapper JSON like {"theme": {...}} or {"data": {...}}
         * 3) Standalone ThemeSnapshot JSON (full or partial keys, hex string colors like "#0A84FF")
         */
        fun parseThemeJson(
            rawInput: String,
            fallbackName: String = "Imported JSON Theme",
            baseSnapshot: ThemeSnapshot = ThemeSnapshot()
        ): ThemePackage? {
            val cleaned = rawInput.trimStart('\uFEFF').trim()
            if (!cleaned.startsWith("{")) return null

            val root = runCatching { lenientJson.parseToJsonElement(cleaned) as? JsonObject }.getOrNull() ?: return null
            val unwrapped: JsonObject = when {
                root["theme"] is JsonObject -> root["theme"] as JsonObject
                root["data"] is JsonObject -> root["data"] as JsonObject
                else -> root
            }

            val hasAnyThemeField = recognizedKeys.any { key -> unwrapped.containsKey(key) } ||
                (unwrapped["snapshot"] is JsonObject)
            if (!hasAnyThemeField) return null

            val resolvedName = optStr(unwrapped, "name", "themeName", "title") ?: fallbackName
            val resolvedId = optStr(unwrapped, "id") ?: "imported_${UUID.randomUUID().toString().take(8)}"

            val snapObj: JsonObject = when {
                unwrapped["snapshot"] is JsonObject -> unwrapped["snapshot"] as JsonObject
                unwrapped["settings"] is JsonObject -> unwrapped["settings"] as JsonObject
                else -> unwrapped
            }

            if (unwrapped["snapshot"] is JsonObject) {
                val pkgAttempt = runCatching {
                    lenientJson.decodeFromString<ThemePackage>(unwrapped.toString())
                }.getOrNull()
                if (pkgAttempt != null) {
                    val hasExplicitName = optStr(unwrapped, "name") != null
                    return pkgAttempt.copy(
                        id = pkgAttempt.id.ifBlank { resolvedId },
                        name = if (hasExplicitName) pkgAttempt.name.ifBlank { resolvedName } else resolvedName,
                        snapshot = parseFlexibleSnapshot(snapObj, pkgAttempt.snapshot)
                    )
                }
            }

            val parsedSnap = parseFlexibleSnapshot(snapObj, baseSnapshot)

            val wallpaperB64 = optStr(unwrapped, "wallpaperDataBase64", "wallpaperBase64", "wallpaper")
            val ovElem = unwrapped["iconOverridesJson"] ?: unwrapped["iconOverrides"]
            val iconOverridesRaw = when (ovElem) {
                is JsonArray -> ovElem.toString()
                is JsonObject -> ovElem.toString()
                is JsonPrimitive -> ovElem.contentOrNull?.takeIf { it.isNotBlank() }
                else -> null
            }

            return ThemePackage(
                formatVersion = optInt(unwrapped, "formatVersion") ?: 1,
                id = resolvedId,
                name = resolvedName,
                author = optStr(unwrapped, "author") ?: "GlassOS User",
                createdAt = optLong(unwrapped, "createdAt") ?: System.currentTimeMillis(),
                snapshot = parsedSnap,
                wallpaperDataBase64 = wallpaperB64,
                iconOverridesJson = iconOverridesRaw
            )
        }

        private fun parseFlexibleSnapshot(obj: JsonObject, base: ThemeSnapshot): ThemeSnapshot {
            var s = runCatching {
                lenientJson.decodeFromString<ThemeSnapshot>(obj.toString())
            }.getOrElse { base }

            optStr(obj, "themeMode", "theme_mode")?.let { raw ->
                matchEnum<ThemeMode>(raw)?.let { s = s.copy(themeMode = it) }
            }
            optBool(obj, "darkMode", "dark_mode")?.let { dark ->
                s = s.copy(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT)
            }

            parseColorHex(obj, "accentColorHex", "accentColor", "accent_color", "accent")?.let { hex ->
                s = s.copy(accentColorHex = hex, autoAccentFromWallpaper = false)
            }
            parseColorHex(obj, "lockClockColorHex", "lock_clock_color")?.let { hex ->
                s = s.copy(lockClockColorHex = hex)
            }

            optBool(obj, "autoAccentFromWallpaper", "auto_accent")?.let { s = s.copy(autoAccentFromWallpaper = it) }
            optStr(obj, "glassPreset", "glass_preset", "preset")?.let { raw ->
                matchEnum<GlassPreset>(raw)?.let { s = s.copy(glassPreset = it) }
            }
            optFloat(obj, "blurRadiusDp", "blurRadius", "blur_radius", "blur")?.let {
                s = s.copy(blurRadiusDp = it.coerceIn(0f, 80f))
            }
            optFloat(obj, "tintOpacity", "tint_opacity", "opacity")?.let {
                s = s.copy(tintOpacity = it.coerceIn(0f, 1f))
            }
            optFloat(obj, "saturationBoost", "saturation")?.let { s = s.copy(saturationBoost = it.coerceIn(0.4f, 2.5f)) }
            optFloat(obj, "brightnessShift", "brightness")?.let { s = s.copy(brightnessShift = it.coerceIn(-0.4f, 0.4f)) }
            optFloat(obj, "refractionStrength", "refraction")?.let { s = s.copy(refractionStrength = it.coerceIn(0f, 1f)) }
            optFloat(obj, "chromaticAberration")?.let { s = s.copy(chromaticAberration = it.coerceIn(0f, 0.03f)) }
            optFloat(obj, "specularRimIntensity", "specularRim")?.let { s = s.copy(specularRimIntensity = it.coerceIn(0f, 1f)) }
            optFloat(obj, "cornerScale")?.let { s = s.copy(cornerScale = it.coerceIn(0.7f, 1.3f)) }
            optStr(obj, "fontChoice", "font_choice", "font")?.let { raw ->
                matchEnum<FontChoice>(raw)?.let { s = s.copy(fontChoice = it) }
            }
            optFloat(obj, "fontScale", "font_scale")?.let { s = s.copy(fontScale = it.coerceIn(0.8f, 2.0f)) }
            optBool(obj, "boldText", "bold_text")?.let { s = s.copy(boldText = it) }

            optInt(obj, "gridColumns", "grid_columns", "columns")?.let { s = s.copy(gridColumns = it.coerceIn(3, 6)) }
            optInt(obj, "gridRows", "grid_rows", "rows")?.let { s = s.copy(gridRows = it.coerceIn(4, 8)) }
            optFloat(obj, "iconSizeScale", "icon_size_scale")?.let { s = s.copy(iconSizeScale = it.coerceIn(0.75f, 1.35f)) }
            optBool(obj, "showIconLabels", "show_labels")?.let { s = s.copy(showIconLabels = it) }
            optInt(obj, "dockIconCount", "dock_count")?.let { s = s.copy(dockIconCount = it.coerceIn(3, 6)) }
            optFloat(obj, "dockHeightDp", "dock_height")?.let { s = s.copy(dockHeightDp = it.coerceIn(68f, 110f)) }

            optStr(obj, "iconStyle", "icon_style")?.let { raw ->
                matchEnum<IconStyle>(raw)?.let { s = s.copy(iconStyle = it) }
            }
            optStr(obj, "iconShape", "icon_shape")?.let { raw ->
                matchEnum<IconShape>(raw)?.let { s = s.copy(iconShape = it) }
            }
            optFloat(obj, "squircleExponent")?.let { s = s.copy(squircleExponent = it.coerceIn(2.2f, 6.5f)) }
            optFloat(obj, "iconGloss")?.let { s = s.copy(iconGloss = it.coerceIn(0f, 1f)) }
            optFloat(obj, "iconRimLight")?.let { s = s.copy(iconRimLight = it.coerceIn(0f, 1f)) }
            optBool(obj, "useBuiltInIosDarkPack")?.let { s = s.copy(useBuiltInIosDarkPack = it) }

            optBool(obj, "dynamicIslandEnabled", "dynamic_island")?.let { s = s.copy(dynamicIslandEnabled = it) }
            optBool(obj, "lockScreenOverlayEnabled")?.let { s = s.copy(lockScreenOverlayEnabled = it) }
            optBool(obj, "reduceTransparency")?.let { s = s.copy(reduceTransparency = it) }
            optBool(obj, "reduceMotion")?.let { s = s.copy(reduceMotion = it) }
            optBool(obj, "increaseContrast")?.let { s = s.copy(increaseContrast = it) }
            return s
        }

        private fun optStr(obj: JsonObject, vararg keys: String): String? =
            keys.firstNotNullOfOrNull { k ->
                (obj[k] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }
            }

        private fun optFloat(obj: JsonObject, vararg keys: String): Float? =
            keys.firstNotNullOfOrNull { k ->
                (obj[k] as? JsonPrimitive)?.doubleOrNull?.toFloat()
            }

        private fun optInt(obj: JsonObject, vararg keys: String): Int? =
            keys.firstNotNullOfOrNull { k ->
                (obj[k] as? JsonPrimitive)?.intOrNull
            }

        private fun optLong(obj: JsonObject, vararg keys: String): Long? =
            keys.firstNotNullOfOrNull { k ->
                (obj[k] as? JsonPrimitive)?.longOrNull
            }

        private fun optBool(obj: JsonObject, vararg keys: String): Boolean? =
            keys.firstNotNullOfOrNull { k ->
                val prim = obj[k] as? JsonPrimitive ?: return@firstNotNullOfOrNull null
                prim.booleanOrNull ?: prim.contentOrNull?.let {
                    if (it.equals("true", ignoreCase = true)) true
                    else if (it.equals("false", ignoreCase = true)) false
                    else null
                }
            }

        private fun parseColorHex(obj: JsonObject, vararg keys: String): Long? {
            for (k in keys) {
                val prim = obj[k] as? JsonPrimitive ?: continue
                if (!prim.isString) {
                    prim.longOrNull?.let { return it }
                } else {
                    val cleaned = prim.content
                        .trim()
                        .removePrefix("#")
                        .removePrefix("0x")
                        .removePrefix("0X")
                    val parsed = cleaned.toLongOrNull(16) ?: continue
                    return if (cleaned.length <= 6) (0xFF000000L or parsed) else parsed
                }
            }
            return null
        }

        private inline fun <reified E : Enum<E>> matchEnum(raw: String): E? {
            val norm = raw.trim().replace(" ", "_").replace("-", "_").uppercase(Locale.US)
            return enumValues<E>().firstOrNull {
                it.name.equals(norm, ignoreCase = true) ||
                    it.name.replace("_", "").equals(norm.replace("_", ""), ignoreCase = true)
            }
        }
    }
}
