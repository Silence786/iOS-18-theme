package com.glassos.theme

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.core.content.FileProvider
import com.glassos.data.IconOverrideDao
import com.glassos.data.IconOverrideEntity
import com.glassos.data.SettingsStore
import com.glassos.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ThemeExporter(
    private val context: Context,
    private val settingsStore: SettingsStore,
    private val iconOverrideDao: IconOverrideDao
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    /**
     * Exports current theme as a .glasstheme ZIP archive containing theme.json + overrides.
     * Security guarantee: API keys are NEVER included in exported files.
     */
    suspend fun exportCurrentTheme(
        name: String,
        wallpaperBitmap: Bitmap? = null
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "themes").apply { mkdirs() }
        val safeName = name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "glass_theme" }
        val outFile = File(dir, "$safeName.glasstheme")

        val overrides = iconOverrideDao.getOverridesOnce()
        val overridesJson = overrides.joinToString(prefix = "[", postfix = "]") {
            """{"pkg":"${it.packageName}","style":"${it.style}","pack":"${it.packEntry}"}"""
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
            name = name.ifBlank { "GlassOS Theme" },
            snapshot = settingsStore.snapshot.value,
            wallpaperDataBase64 = wallpaperB64,
            iconOverridesJson = overridesJson
        )

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            zos.putNextEntry(ZipEntry("theme.json"))
            zos.write(json.encodeToString(pkg).toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        outFile
    }

    fun shareThemeFile(file: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun importFromUri(uri: Uri): Result<ThemePackage> = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Cannot open theme file"))
            val rawBytes = stream.use { it.readBytes() }
            var themeJson: String? = null

            // Check ZIP magic header ('PK') for .glasstheme archive, otherwise parse raw JSON directly
            val isZip = rawBytes.size >= 2 && rawBytes[0] == 0x50.toByte() && rawBytes[1] == 0x4B.toByte()
            if (isZip) {
                ZipInputStream(BufferedInputStream(rawBytes.inputStream())).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (entry.name.equals("theme.json", ignoreCase = true) || entry.name.endsWith(".json", ignoreCase = true)) {
                            themeJson = zis.readBytes().toString(Charsets.UTF_8)
                            break
                        }
                        entry = zis.nextEntry
                    }
                }
            } else {
                themeJson = rawBytes.toString(Charsets.UTF_8).trim()
            }

            val parsed = themeJson?.let { raw ->
                runCatching { json.decodeFromString<ThemePackage>(raw) }.getOrNull()
                    ?: runCatching {
                        val snap = json.decodeFromString<com.glassos.glass.ThemeSnapshot>(raw)
                        ThemePackage(
                            id = UUID.randomUUID().toString(),
                            name = "Imported JSON Theme",
                            snapshot = snap
                        )
                    }.getOrNull()
            } ?: return@withContext Result.failure(IllegalArgumentException("Invalid .glasstheme or .json theme file"))

            val cur = settingsStore.snapshot.value
            settingsStore.replaceSnapshot(
                parsed.snapshot.copy(
                    onboardingCompleted = cur.onboardingCompleted,
                    appLanguageTag = cur.appLanguageTag
                )
            )
            parsed.iconOverridesJson?.takeIf { it.isNotBlank() && it.startsWith("[") }?.let { rawOverrides ->
                runCatching {
                    val arr = org.json.JSONArray(rawOverrides)
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val pkg = obj.optString("pkg")
                        if (pkg.isNotBlank()) {
                            iconOverrideDao.upsertOverride(
                                IconOverrideEntity(
                                    packageName = pkg,
                                    style = obj.optString("style"),
                                    packEntry = obj.optString("pack")
                                )
                            )
                        }
                    }
                }
            }
            Result.success(parsed)
        } catch (t: Throwable) {
            Logger.e("ThemeExporter", "Import failed", t)
            Result.failure(t)
        }
    }

    fun encodeCompactShareCode(): String {
        val raw = settingsStore.encodeSnapshotJson(settingsStore.snapshot.value)
        return "glassos://theme?d=" + Base64.encodeToString(
            raw.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP
        )
    }

    /**
     * Generates a deterministic 21x21 visual matrix from the theme share payload for in-app QR preview.
     */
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
}
