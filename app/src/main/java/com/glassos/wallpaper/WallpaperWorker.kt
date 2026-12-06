package com.glassos.wallpaper

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.glassos.GlassApp
import com.glassos.util.Logger
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

class WallpaperAutoChangeWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? GlassApp ?: return Result.failure()
        val repo = app.container.wallpaperRepository
        val applier = app.container.wallpaperApplier
        val favorites = repo.favorites.first()

        val candidate = if (favorites.isNotEmpty()) {
            val idx = (System.currentTimeMillis() % favorites.size).toInt()
            val fav = favorites[idx]
            WallpaperItem(
                id = fav.id,
                title = fav.title,
                category = "Favorites",
                source = fav.source,
                author = fav.author,
                thumbUrl = fav.thumbUrl,
                fullUrl = fav.fullUrl,
                isProcedural = fav.source == "Curated"
            )
        } else {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val isDay = hour in 6..17
            val pool = repo.curatedWallpapers.filter {
                if (isDay) it.category != "Dark" else it.category == "Dark" || it.category == "Space"
            }.ifEmpty { repo.curatedWallpapers }
            pool.random()
        }

        val bmp = if (candidate.isProcedural || candidate.fullUrl.isBlank()) {
            repo.renderProceduralBitmap(candidate)
        } else {
            repo.downloadImageBitmap(candidate.fullUrl).getOrNull()
                ?: repo.renderProceduralBitmap(repo.curatedWallpapers.first())
        }

        val res = applier.applyBitmap(bmp, WallpaperTarget.BOTH)
        if (res.isSuccess) {
            repo.recordApplied(candidate)
            Logger.i("WallpaperWorker", "Auto-changed wallpaper to ${candidate.title}")
            return Result.success()
        }
        return Result.retry()
    }

    companion object {
        private const val WORK_NAME = "glassos_wallpaper_autochange"

        fun schedule(context: Context, intervalHours: Int, wifiOnly: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (intervalHours <= 0) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val repeatMinutes = (intervalHours * 60L).coerceAtLeast(15L)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<WallpaperAutoChangeWorker>(repeatMinutes, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
}
