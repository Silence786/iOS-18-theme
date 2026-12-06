package com.glassos.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import com.glassos.data.SettingsStore
import com.glassos.data.WallpaperDao
import com.glassos.data.WallpaperEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin

data class WallpaperItem(
    val id: String,
    val title: String,
    val category: String,
    val source: String,
    val author: String,
    val thumbUrl: String = "",
    val fullUrl: String = "",
    val paletteColors: List<Int> = emptyList(),
    val isProcedural: Boolean = false
)

enum class WallpaperSourceType(val label: String) {
    CURATED("Curated (40 Offline)"),
    WALLHAVEN("Wallhaven (No Key)"),
    UNSPLASH("Unsplash"),
    PEXELS("Pexels"),
    PIXABAY("Pixabay"),
    CUSTOM_FEED("Custom JSON Feed")
}

class WallpaperRepository(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val wallpaperDao: WallpaperDao,
    private val settingsStore: SettingsStore
) {
    private val moshi = WallpaperNetwork.buildMoshi()
    private val unsplashApi = WallpaperNetwork.createUnsplash(okHttpClient, moshi)
    private val pexelsApi = WallpaperNetwork.createPexels(okHttpClient, moshi)
    private val pixabayApi = WallpaperNetwork.createPixabay(okHttpClient, moshi)
    private val wallhavenApi = WallpaperNetwork.createWallhaven(okHttpClient, moshi)
    private val customFeedApi = WallpaperNetwork.createCustomFeed(okHttpClient, moshi)

    val favorites: Flow<List<WallpaperEntity>> = wallpaperDao.observeFavorites()
    val history: Flow<List<WallpaperEntity>> = wallpaperDao.observeHistory()

    /**
     * 40 original offline procedural wallpapers (iOS 18 blobs, aurora, glass bubbles, dark gradients, solids).
     */
    val curatedWallpapers: List<WallpaperItem> by lazy {
        val categories = listOf("Abstract", "Gradients", "Dark", "Minimal", "Space", "Nature")
        val palettes = listOf(
            listOf(0xFF0A1026.toInt(), 0xFF0A84FF.toInt(), 0xFF64D2FF.toInt()),
            listOf(0xFF1D0D2B.toInt(), 0xFFBF5AF2.toInt(), 0xFFFF375F.toInt()),
            listOf(0xFF061E19.toInt(), 0xFF30D158.toInt(), 0xFF64D2FF.toInt()),
            listOf(0xFF28120A.toInt(), 0xFFFF9F0A.toInt(), 0xFFFF453A.toInt()),
            listOf(0xFF090D18.toInt(), 0xFF5E5CE6.toInt(), 0xFF0A84FF.toInt()),
            listOf(0xFF121216.toInt(), 0xFF2C2C2E.toInt(), 0xFF636366.toInt()),
            listOf(0xFFEAF2FF.toInt(), 0xFF64D2FF.toInt(), 0xFF007AFF.toInt()),
            listOf(0xFFFFEFF5.toInt(), 0xFFFF375F.toInt(), 0xFFBF5AF2.toInt())
        )
        (1..40).map { i ->
            val pal = palettes[(i - 1) % palettes.size]
            val cat = categories[(i - 1) % categories.size]
            val styleName = when (i % 4) {
                0 -> "Aurora Flow"
                1 -> "Liquid Blob"
                2 -> "Glass Prism"
                else -> "Deep Silk"
            }
            WallpaperItem(
                id = "curated_$i",
                title = "$styleName #$i",
                category = cat,
                source = "Curated",
                author = "GlassOS Studio",
                paletteColors = pal,
                isProcedural = true
            )
        }
    }

    fun renderProceduralBitmap(item: WallpaperItem, width: Int = 720, height: Int = 1560): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val colors = item.paletteColors.ifEmpty { listOf(0xFF0A1026.toInt(), 0xFF0A84FF.toInt(), 0xFFBF5AF2.toInt()) }
        val seed = item.id.hashCode()

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                colors[0], colors.last(),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        for (b in 0 until 4) {
            val angle = ((seed + b * 73) % 360) * Math.PI / 180.0
            val cx = width * (0.25f + 0.5f * ((cos(angle).toFloat() + 1f) * 0.5f))
            val cy = height * (0.2f + 0.6f * ((sin(angle).toFloat() + 1f) * 0.5f))
            val radius = width * (0.45f + (b % 3) * 0.14f)
            val blobColor = colors[b % colors.size]
            val blobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, radius,
                    android.graphics.Color.argb(190, Color.red(blobColor), Color.green(blobColor), Color.blue(blobColor)),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, radius, blobPaint)
        }
        return bmp
    }

    suspend fun searchOnline(
        source: WallpaperSourceType,
        query: String,
        page: Int = 1
    ): Result<List<WallpaperItem>> = withContext(Dispatchers.IO) {
        val q = query.ifBlank { "abstract minimal glass" }
        try {
            when (source) {
                WallpaperSourceType.CURATED -> {
                    val filtered = curatedWallpapers.filter {
                        query.isBlank() ||
                            it.title.contains(query, ignoreCase = true) ||
                            it.category.contains(query, ignoreCase = true)
                    }
                    Result.success(filtered)
                }

                WallpaperSourceType.WALLHAVEN -> {
                    val purity = if (settingsStore.snapshot.value.sfwFilterEnabled) "100" else "110"
                    val resp = wallhavenApi.search(q, purity, page)
                    if (resp.code() == 429) return@withContext Result.failure(IllegalStateException("Rate limited (429). Try again shortly."))
                    val items = resp.body()?.data?.map {
                        WallpaperItem(
                            id = "wh_${it.id}",
                            title = "Wallhaven #${it.id}",
                            category = it.category.ifBlank { "Wallhaven" },
                            source = "Wallhaven",
                            author = "Wallhaven",
                            thumbUrl = it.thumbs.large.ifBlank { it.thumbs.small },
                            fullUrl = it.path
                        )
                    } ?: emptyList()
                    Result.success(items)
                }

                WallpaperSourceType.UNSPLASH -> {
                    val key = settingsStore.getApiKey("unsplash")
                    if (key.isBlank()) return@withContext Result.failure(IllegalStateException("Missing Unsplash Access Key"))
                    val resp = unsplashApi.search("Client-ID $key", q, page)
                    if (resp.code() == 429) return@withContext Result.failure(IllegalStateException("Unsplash rate limit (429). Try later."))
                    val items = resp.body()?.results?.map {
                        WallpaperItem(
                            id = "un_${it.id}",
                            title = it.altDescription ?: "Unsplash Wallpaper",
                            category = q,
                            source = "Unsplash",
                            author = it.user.name,
                            thumbUrl = it.urls.regular,
                            fullUrl = it.urls.full
                        )
                    } ?: emptyList()
                    Result.success(items)
                }

                WallpaperSourceType.PEXELS -> {
                    val key = settingsStore.getApiKey("pexels")
                    if (key.isBlank()) return@withContext Result.failure(IllegalStateException("Missing Pexels API Key"))
                    val resp = pexelsApi.search(key, q, page)
                    if (resp.code() == 429) return@withContext Result.failure(IllegalStateException("Pexels rate limit (429). Try later."))
                    val items = resp.body()?.photos?.map {
                        WallpaperItem(
                            id = "px_${it.id}",
                            title = it.alt ?: "Pexels #${it.id}",
                            category = q,
                            source = "Pexels",
                            author = it.photographer,
                            thumbUrl = it.src.medium,
                            fullUrl = it.src.large2x.ifBlank { it.src.original }
                        )
                    } ?: emptyList()
                    Result.success(items)
                }

                WallpaperSourceType.PIXABAY -> {
                    val key = settingsStore.getApiKey("pixabay")
                    if (key.isBlank()) return@withContext Result.failure(IllegalStateException("Missing Pixabay API Key"))
                    val resp = pixabayApi.search(key, q, page, safeSearch = settingsStore.snapshot.value.sfwFilterEnabled)
                    if (resp.code() == 429) return@withContext Result.failure(IllegalStateException("Pixabay rate limit (429). Try later."))
                    val items = resp.body()?.hits?.map {
                        WallpaperItem(
                            id = "pb_${it.id}",
                            title = it.tags.ifBlank { "Pixabay #${it.id}" },
                            category = q,
                            source = "Pixabay",
                            author = it.user,
                            thumbUrl = it.webformatURL,
                            fullUrl = it.largeImageURL
                        )
                    } ?: emptyList()
                    Result.success(items)
                }

                WallpaperSourceType.CUSTOM_FEED -> {
                    val url = settingsStore.getApiKey("custom_feed_url")
                    if (!WallpaperNetwork.isValidHttpUrl(url)) {
                        return@withContext Result.failure(IllegalStateException("Enter a valid HTTPS JSON feed URL in Wallpaper settings."))
                    }
                    val resp = customFeedApi.fetchFeed(url)
                    val items = resp.body()?.map {
                        WallpaperItem(
                            id = "cf_${it.id}",
                            title = it.title.ifBlank { "Feed Wallpaper" },
                            category = "Custom Feed",
                            source = "Custom JSON",
                            author = it.author.ifBlank { "Feed" },
                            thumbUrl = it.thumb,
                            fullUrl = it.full.ifBlank { it.thumb }
                        )
                    } ?: emptyList()
                    Result.success(items)
                }
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun downloadImageBitmap(url: String, onProgress: (Int) -> Unit = {}): Result<Bitmap> =
        withContext(Dispatchers.IO) {
            if (!WallpaperNetwork.isValidHttpUrl(url)) {
                return@withContext Result.failure(IllegalArgumentException("Only HTTP/HTTPS URLs are supported"))
            }
            try {
                val request = Request.Builder().url(url).build()
                okHttpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext Result.failure(IllegalStateException("HTTP ${resp.code}"))
                    val body = resp.body ?: return@withContext Result.failure(IllegalStateException("Empty body"))
                    val contentType = body.contentType()?.toString() ?: ""
                    if (contentType.isNotBlank() && !contentType.startsWith("image/")) {
                        return@withContext Result.failure(IllegalStateException("Unsupported Content-Type: $contentType"))
                    }
                    val total = body.contentLength().coerceAtLeast(1L)
                    if (total > 50L * 1024L * 1024L) {
                        return@withContext Result.failure(IllegalStateException("File exceeds 50 MB safety limit"))
                    }
                    val tempFile = File(context.cacheDir, "dl_${System.currentTimeMillis()}.img")
                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { out ->
                            val buf = ByteArray(8192)
                            var downloaded = 0L
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                out.write(buf, 0, read)
                                downloaded += read
                                if (downloaded > 50L * 1024L * 1024L) {
                                    tempFile.delete()
                                    return@withContext Result.failure(IllegalStateException("Download exceeded 50 MB limit"))
                                }
                                onProgress(((downloaded * 100) / total).toInt().coerceIn(0, 100))
                            }
                        }
                    }
                    val bmp = BitmapFactory.decodeFile(tempFile.absolutePath)
                    tempFile.delete()
                    if (bmp != null) Result.success(bmp)
                    else Result.failure(IllegalStateException("Could not decode image"))
                }
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }

    suspend fun recordApplied(item: WallpaperItem) {
        wallpaperDao.upsertWallpaper(
            WallpaperEntity(
                id = item.id,
                source = item.source,
                remoteId = item.id,
                title = item.title,
                thumbUrl = item.thumbUrl,
                fullUrl = item.fullUrl,
                author = item.author,
                favorite = wallpaperDao.getById(item.id)?.favorite ?: false,
                appliedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleFavorite(item: WallpaperItem) {
        val existing = wallpaperDao.getById(item.id)
        if (existing == null) {
            wallpaperDao.upsertWallpaper(
                WallpaperEntity(
                    id = item.id,
                    source = item.source,
                    remoteId = item.id,
                    title = item.title,
                    thumbUrl = item.thumbUrl,
                    fullUrl = item.fullUrl,
                    author = item.author,
                    favorite = true
                )
            )
        } else {
            wallpaperDao.setFavorite(item.id, !existing.favorite)
        }
    }
}
