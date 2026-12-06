package com.glassos.wallpaper

import android.content.Context
import com.glassos.util.Logger
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query
import retrofit2.http.Url
import java.io.File
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class UnsplashResponse(
    val results: List<UnsplashPhoto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class UnsplashPhoto(
    val id: String = "",
    @Json(name = "alt_description") val altDescription: String? = null,
    val urls: UnsplashUrls = UnsplashUrls(),
    val user: UnsplashUser = UnsplashUser()
)

@JsonClass(generateAdapter = true)
data class UnsplashUrls(
    val regular: String = "",
    val full: String = "",
    val thumb: String = ""
)

@JsonClass(generateAdapter = true)
data class UnsplashUser(val name: String = "Unsplash")

@JsonClass(generateAdapter = true)
data class PexelsResponse(val photos: List<PexelsPhoto> = emptyList())

@JsonClass(generateAdapter = true)
data class PexelsPhoto(
    val id: Long = 0,
    val alt: String? = null,
    val photographer: String = "Pexels",
    val src: PexelsSrc = PexelsSrc()
)

@JsonClass(generateAdapter = true)
data class PexelsSrc(
    val medium: String = "",
    val large2x: String = "",
    val original: String = ""
)

@JsonClass(generateAdapter = true)
data class PixabayResponse(val hits: List<PixabayHit> = emptyList())

@JsonClass(generateAdapter = true)
data class PixabayHit(
    val id: Long = 0,
    val tags: String = "",
    val user: String = "Pixabay",
    val webformatURL: String = "",
    val largeImageURL: String = ""
)

@JsonClass(generateAdapter = true)
data class WallhavenResponse(val data: List<WallhavenItem> = emptyList())

@JsonClass(generateAdapter = true)
data class WallhavenItem(
    val id: String = "",
    val path: String = "",
    val category: String = "",
    val thumbs: WallhavenThumbs = WallhavenThumbs()
)

@JsonClass(generateAdapter = true)
data class WallhavenThumbs(val large: String = "", val small: String = "")

@JsonClass(generateAdapter = true)
data class CustomFeedItem(
    val id: String = "",
    val title: String = "",
    val thumb: String = "",
    val full: String = "",
    val author: String = ""
)

interface UnsplashApi {
    @GET("search/photos")
    suspend fun search(
        @Header("Authorization") authHeader: String,
        @Query("query") query: String,
        @Query("page") page: Int,
        @Query("per_page") perPage: Int = 24
    ): Response<UnsplashResponse>
}

interface PexelsApi {
    @GET("v1/search")
    suspend fun search(
        @Header("Authorization") apiKey: String,
        @Query("query") query: String,
        @Query("page") page: Int,
        @Query("per_page") perPage: Int = 24
    ): Response<PexelsResponse>
}

interface PixabayApi {
    @GET("api/")
    suspend fun search(
        @Query("key") apiKey: String,
        @Query("q") query: String,
        @Query("page") page: Int,
        @Query("safesearch") safeSearch: Boolean = true,
        @Query("image_type") imageType: String = "photo"
    ): Response<PixabayResponse>
}

interface WallhavenApi {
    @GET("api/v1/search")
    suspend fun search(
        @Query("q") query: String,
        @Query("purity") purity: String = "100",
        @Query("page") page: Int = 1
    ): Response<WallhavenResponse>
}

interface CustomFeedApi {
    @GET
    suspend fun fetchFeed(@Url url: String): Response<List<CustomFeedItem>>
}

object WallpaperNetwork {

    fun isValidHttpUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        return trimmed.startsWith("https://") || trimmed.startsWith("http://")
    }

    fun createOkHttpClient(context: Context): OkHttpClient {
        val cacheDir = File(context.cacheDir, "http_wallpaper_cache").apply { mkdirs() }
        val logging = HttpLoggingInterceptor { message ->
            Logger.d("HTTP", message)
        }.apply {
            level = HttpLoggingInterceptor.Level.BASIC
            redactHeader("Authorization")
        }

        val retryInterceptor = Interceptor { chain ->
            val request = chain.request()
            var response = chain.proceed(request)
            var attempt = 0
            while (!response.isSuccessful && response.code in listOf(500, 502, 503, 504) && attempt < 2) {
                attempt++
                response.close()
                Thread.sleep(350L * attempt)
                response = chain.proceed(request)
            }
            response
        }

        return OkHttpClient.Builder()
            .cache(Cache(cacheDir, 50L * 1024L * 1024L))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(retryInterceptor)
            .addInterceptor(logging)
            .build()
    }

    fun buildMoshi(): Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun createUnsplash(client: OkHttpClient, moshi: Moshi): UnsplashApi =
        Retrofit.Builder()
            .baseUrl("https://api.unsplash.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(UnsplashApi::class.java)

    fun createPexels(client: OkHttpClient, moshi: Moshi): PexelsApi =
        Retrofit.Builder()
            .baseUrl("https://api.pexels.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PexelsApi::class.java)

    fun createPixabay(client: OkHttpClient, moshi: Moshi): PixabayApi =
        Retrofit.Builder()
            .baseUrl("https://pixabay.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PixabayApi::class.java)

    fun createWallhaven(client: OkHttpClient, moshi: Moshi): WallhavenApi =
        Retrofit.Builder()
            .baseUrl("https://wallhaven.cc/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(WallhavenApi::class.java)

    fun createCustomFeed(client: OkHttpClient, moshi: Moshi): CustomFeedApi =
        Retrofit.Builder()
            .baseUrl("https://example.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(CustomFeedApi::class.java)
}
