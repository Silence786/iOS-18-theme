package com.glassos

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.glassos.access.PermissionManager
import com.glassos.data.GlassDatabase
import com.glassos.data.SettingsStore
import com.glassos.glass.GlassEngine
import com.glassos.icons.IconEngine
import com.glassos.icons.ShortcutPinner
import com.glassos.theme.ThemeExporter
import com.glassos.theme.ThemeRepository
import com.glassos.vault.VaultRepository
import com.glassos.wallpaper.WallpaperApplier
import com.glassos.wallpaper.WallpaperNetwork
import com.glassos.wallpaper.WallpaperRepository

class GlassContainer(context: Context) {
    val settingsStore = SettingsStore(context)
    val glassEngine = GlassEngine(context)
    val vaultRepository = VaultRepository(context)

    val database: GlassDatabase = Room.databaseBuilder(
        context,
        GlassDatabase::class.java,
        "glassos.db"
    )
        .addMigrations(GlassDatabase.MIGRATION_1_2)
        .build()

    val iconEngine = IconEngine(
        context = context,
        iconOverrideDao = database.iconOverrideDao(),
        backdropCache = glassEngine.backdropCache
    )

    val shortcutPinner = ShortcutPinner(context, iconEngine)
    val permissionManager = PermissionManager(context)
    val themeRepository = ThemeRepository(database.themeDao(), settingsStore)

    private val okHttpClient = WallpaperNetwork.createOkHttpClient(context)
    val wallpaperRepository = WallpaperRepository(
        context = context,
        okHttpClient = okHttpClient,
        wallpaperDao = database.wallpaperDao(),
        settingsStore = settingsStore
    )
    val wallpaperApplier = WallpaperApplier(
        context = context,
        backdropCache = glassEngine.backdropCache,
        settingsStore = settingsStore
    )
    val themeExporter = ThemeExporter(
        context = context,
        settingsStore = settingsStore,
        iconOverrideDao = database.iconOverrideDao(),
        themeDao = database.themeDao(),
        iconEngine = iconEngine,
        wallpaperApplier = wallpaperApplier
    )
}

class GlassApp : Application() {
    lateinit var container: GlassContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = GlassContainer(applicationContext)
    }
}
