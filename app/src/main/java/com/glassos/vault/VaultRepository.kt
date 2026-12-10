package com.glassos.vault

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.glassos.util.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

data class VaultImportResult(
    val importedCount: Int = 0,
    val pendingDeleteSender: IntentSender? = null,
    val autoRemovedCount: Int = 0
)

class VaultRepository(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val rootDir: File by lazy {
        File(context.filesDir, "privacy_vault").apply {
            mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        }
    }
    private val photosDir: File by lazy {
        File(rootDir, "photos").apply {
            mkdirs()
            File(this, ".nomedia").let { if (!it.exists()) runCatching { it.createNewFile() } }
        }
    }
    private val videosDir: File by lazy {
        File(rootDir, "videos").apply {
            mkdirs()
            File(this, ".nomedia").let { if (!it.exists()) runCatching { it.createNewFile() } }
        }
    }
    private val audioDir: File by lazy {
        File(rootDir, "audio").apply {
            mkdirs()
            File(this, ".nomedia").let { if (!it.exists()) runCatching { it.createNewFile() } }
        }
    }
    private val thumbsDir: File by lazy {
        File(rootDir, "thumbs").apply {
            mkdirs()
            File(this, ".nomedia").let { if (!it.exists()) runCatching { it.createNewFile() } }
        }
    }
    private val indexFile: File by lazy { File(rootDir, "vault_index.json") }

    private val _mediaItems = MutableStateFlow<List<VaultMediaEntry>>(emptyList())
    val mediaItems: StateFlow<List<VaultMediaEntry>> = _mediaItems.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        scope.launch { reloadIndex() }
    }

    suspend fun reloadIndex() = withContext(Dispatchers.IO) {
        mutex.withLock {
            _mediaItems.value = readIndexLocked().entries.sortedByDescending { it.addedAtMs }
        }
    }

    private fun readIndexLocked(): VaultIndex {
        if (!indexFile.exists()) return VaultIndex()
        return try {
            val decoded = json.decodeFromString<VaultIndex>(indexFile.readText())
            // Keep only entries whose backing file still exists
            val valid = decoded.entries.filter { entry ->
                dirFor(entry.type).let { File(it, entry.fileName).exists() }
            }
            VaultIndex(valid)
        } catch (t: Throwable) {
            Logger.w("VaultRepo", "Failed reading vault index", t)
            VaultIndex()
        }
    }

    private fun writeIndexLocked(entries: List<VaultMediaEntry>) {
        val sorted = entries.sortedByDescending { it.addedAtMs }
        indexFile.writeText(json.encodeToString(VaultIndex(sorted)))
        _mediaItems.value = sorted
    }

    private fun dirFor(type: VaultMediaType): File = when (type) {
        VaultMediaType.PHOTO -> photosDir
        VaultMediaType.VIDEO -> videosDir
        VaultMediaType.AUDIO -> audioDir
    }

    fun resolveMediaFile(entry: VaultMediaEntry): File = File(dirFor(entry.type), entry.fileName)

    fun resolveThumbFile(entry: VaultMediaEntry): File? {
        if (entry.thumbFileName.isBlank()) return null
        val f = File(thumbsDir, entry.thumbFileName)
        return if (f.exists()) f else null
    }

    suspend fun importMediaBatch(uris: List<Uri>, type: VaultMediaType): Result<VaultImportResult> = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext Result.success(VaultImportResult())
        _isBusy.value = true
        try {
            val newlyAdded = mutableListOf<VaultMediaEntry>()
            val importedSourceUris = mutableListOf<Uri>()
            for (uri in uris) {
                runCatching {
                    val entry = importSingleLocked(uri, type)
                    if (entry != null) {
                        newlyAdded.add(entry)
                        importedSourceUris.add(uri)
                    }
                }.onFailure { t ->
                    Logger.w("VaultRepo", "Failed importing $uri", t)
                }
            }
            if (newlyAdded.isNotEmpty()) {
                mutex.withLock {
                    val current = readIndexLocked().entries
                    writeIndexLocked(newlyAdded + current)
                }
            }
            val (pendingSender, autoRemoved) = if (importedSourceUris.isNotEmpty()) {
                removeOriginalsFromDevice(importedSourceUris)
            } else {
                null to 0
            }
            Result.success(
                VaultImportResult(
                    importedCount = newlyAdded.size,
                    pendingDeleteSender = pendingSender,
                    autoRemovedCount = autoRemoved
                )
            )
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            _isBusy.value = false
        }
    }

    private fun removeOriginalsFromDevice(sourceUris: List<Uri>): Pair<IntentSender?, Int> {
        val resolver = context.contentResolver
        val mediaStoreUris = mutableListOf<Uri>()
        var autoRemoved = 0

        for (uri in sourceUris) {
            val resolvedMediaUri = when {
                uri.scheme == "content" && uri.authority == MediaStore.AUTHORITY -> uri
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    runCatching { MediaStore.getMediaUri(context, uri) }.getOrNull()
                }
                else -> null
            }
            if (resolvedMediaUri != null) {
                mediaStoreUris.add(resolvedMediaUri)
            } else {
                val deletedDoc = runCatching {
                    if (DocumentsContract.isDocumentUri(context, uri)) {
                        DocumentsContract.deleteDocument(resolver, uri)
                    } else false
                }.getOrDefault(false)
                if (deletedDoc) {
                    autoRemoved++
                }
            }
        }

        if (mediaStoreUris.isEmpty()) {
            return null to autoRemoved
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sender = runCatching {
                MediaStore.createDeleteRequest(resolver, mediaStoreUris).intentSender
            }.getOrNull()
            if (sender != null) {
                return sender to autoRemoved
            }
        }

        // Android 10 and older fallback (works cleanly when document/media row is writable)
        for (mUri in mediaStoreUris) {
            val removed = runCatching { resolver.delete(mUri, null, null) > 0 }.getOrDefault(false)
            if (removed) autoRemoved++
        }
        return null to autoRemoved
    }

    private fun importSingleLocked(uri: Uri, type: VaultMediaType): VaultMediaEntry? {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri) ?: when (type) {
            VaultMediaType.PHOTO -> "image/jpeg"
            VaultMediaType.VIDEO -> "video/mp4"
            VaultMediaType.AUDIO -> "audio/mpeg"
        }
        val origName = queryDisplayName(uri) ?: defaultNameFor(type, rawMime)
        val ext = origName.substringAfterLast('.', "").lowercase().takeIf { it.length in 1..6 }
            ?: defaultExtFor(type, rawMime)
        val id = UUID.randomUUID().toString().take(12)
        val targetFileName = "${type.name.lowercase()}_$id.$ext"
        val destFile = File(dirFor(type), targetFileName)

        var copiedOk = false
        val streamCopied = runCatching {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val bytes = input.copyTo(output, bufferSize = 64 * 1024)
                    output.fd.sync()
                    bytes > 0L
                }
            } ?: false
        }.getOrDefault(false)

        if (streamCopied && destFile.exists() && destFile.length() > 0L) {
            copiedOk = true
        } else {
            runCatching { destFile.delete() }
            copiedOk = runCatching {
                resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    FileInputStream(pfd.fileDescriptor).use { input ->
                        FileOutputStream(destFile).use { output ->
                            val bytes = input.copyTo(output, bufferSize = 64 * 1024)
                            output.fd.sync()
                            bytes > 0L
                        }
                    }
                } ?: false
            }.getOrDefault(false) && destFile.exists() && destFile.length() > 0L
        }

        if (!copiedOk) {
            runCatching { destFile.delete() }
            return null
        }

        var thumbName = ""
        var durationMs = 0L

        when (type) {
            VaultMediaType.PHOTO -> {
                thumbName = createPhotoThumb(destFile, id)
            }
            VaultMediaType.VIDEO -> {
                val (thumb, dur) = createVideoThumbAndDuration(destFile, id)
                thumbName = thumb
                durationMs = dur
            }
            VaultMediaType.AUDIO -> {
                durationMs = readDuration(destFile)
            }
        }

        return VaultMediaEntry(
            id = id,
            type = type,
            displayName = origName,
            mimeType = rawMime,
            fileName = targetFileName,
            thumbFileName = thumbName,
            sizeBytes = destFile.length(),
            durationMs = durationMs
        )
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun defaultNameFor(type: VaultMediaType, mime: String): String {
        val ts = System.currentTimeMillis()
        return when (type) {
            VaultMediaType.PHOTO -> "IMG_$ts.${defaultExtFor(type, mime)}"
            VaultMediaType.VIDEO -> "VID_$ts.${defaultExtFor(type, mime)}"
            VaultMediaType.AUDIO -> "AUD_$ts.${defaultExtFor(type, mime)}"
        }
    }

    private fun defaultExtFor(type: VaultMediaType, mime: String): String = when (type) {
        VaultMediaType.PHOTO -> if (mime.contains("png")) "png" else if (mime.contains("webp")) "webp" else "jpg"
        VaultMediaType.VIDEO -> if (mime.contains("webm")) "webm" else "mp4"
        VaultMediaType.AUDIO -> when {
            mime.contains("wav") -> "wav"
            mime.contains("ogg") -> "ogg"
            mime.contains("flac") -> "flac"
            mime.contains("aac") || mime.contains("mp4") || mime.contains("m4a") -> "m4a"
            else -> "mp3"
        }
    }

    private fun createPhotoThumb(src: File, id: String): String {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(src.absolutePath, opts)
            var sample = 1
            while (opts.outWidth / (sample * 2) >= 320 && opts.outHeight / (sample * 2) >= 320) {
                sample *= 2
            }
            val bmp = BitmapFactory.decodeFile(
                src.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return ""
            val name = "thumb_$id.jpg"
            val outFile = File(thumbsDir, name)
            FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            bmp.recycle()
            name
        } catch (_: Throwable) {
            ""
        }
    }

    private fun createVideoThumbAndDuration(src: File, id: String): Pair<String, Long> {
        val retriever = MediaMetadataRetriever()
        return try {
            FileInputStream(src).use { fis ->
                retriever.setDataSource(fis.fd)
            }
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L)
            val name = if (frame != null) {
                val outName = "thumb_$id.jpg"
                val outFile = File(thumbsDir, outName)
                val scaled = Bitmap.createScaledBitmap(
                    frame,
                    360,
                    (360f * frame.height / frame.width.coerceAtLeast(1)).toInt().coerceAtLeast(180),
                    true
                )
                FileOutputStream(outFile).use { scaled.compress(Bitmap.CompressFormat.JPEG, 82, it) }
                if (scaled !== frame) scaled.recycle()
                frame.recycle()
                outName
            } else ""
            name to dur
        } catch (_: Throwable) {
            "" to 0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun readDuration(src: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            FileInputStream(src).use { fis ->
                retriever.setDataSource(fis.fd)
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun exportToDeviceAndOptionallyRemove(
        entry: VaultMediaEntry,
        removeFromVault: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val file = resolveMediaFile(entry)
            if (!file.exists()) return@withContext Result.failure(IllegalStateException("File missing"))
            val resolver = context.contentResolver

            val (collection, values) = when (entry.type) {
                VaultMediaType.PHOTO -> {
                    val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    } else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    val cv = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, entry.displayName)
                        put(MediaStore.Images.Media.MIME_TYPE, entry.mimeType)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SilenceVault")
                            put(MediaStore.Images.Media.IS_PENDING, 1)
                        }
                    }
                    uri to cv
                }
                VaultMediaType.VIDEO -> {
                    val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    } else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    val cv = ContentValues().apply {
                        put(MediaStore.Video.Media.DISPLAY_NAME, entry.displayName)
                        put(MediaStore.Video.Media.MIME_TYPE, entry.mimeType)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/SilenceVault")
                            put(MediaStore.Video.Media.IS_PENDING, 1)
                        }
                    }
                    uri to cv
                }
                VaultMediaType.AUDIO -> {
                    val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    } else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                    val cv = ContentValues().apply {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, entry.displayName)
                        put(MediaStore.Audio.Media.MIME_TYPE, entry.mimeType)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/SilenceVault")
                            put(MediaStore.Audio.Media.IS_PENDING, 1)
                        }
                    }
                    uri to cv
                }
            }

            val inserted = resolver.insert(collection, values)
                ?: return@withContext Result.failure(IllegalStateException("Could not save to device media library"))

            resolver.openOutputStream(inserted)?.use { out ->
                file.inputStream().use { input ->
                    input.copyTo(out, bufferSize = 32 * 1024)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(inserted, done, null, null)
            }

            if (removeFromVault) {
                deleteMediaEntry(entry)
            }
            Result.success(entry.displayName)
        } catch (t: Throwable) {
            Logger.e("VaultRepo", "Export failed", t)
            Result.failure(t)
        }
    }

    fun buildShareIntent(entry: VaultMediaEntry): Intent {
        val file = resolveMediaFile(entry)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = entry.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun deleteMediaEntry(entry: VaultMediaEntry) = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching { resolveMediaFile(entry).delete() }
            runCatching { resolveThumbFile(entry)?.delete() }
            val remaining = readIndexLocked().entries.filterNot { it.id == entry.id }
            writeIndexLocked(remaining)
        }
    }
}
