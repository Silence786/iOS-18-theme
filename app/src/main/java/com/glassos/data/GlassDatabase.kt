package com.glassos.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "home_items")
data class HomeItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // APP, FOLDER, WIDGET, SHORTCUT
    val packageName: String = "",
    val className: String = "",
    val userSerial: Long = 0L,
    val pageIndex: Int = 0,
    val cellX: Int = 0,
    val cellY: Int = 0,
    val spanX: Int = 1,
    val spanY: Int = 1,
    val freeX: Float = 0f,
    val freeY: Float = 0f,
    val parentFolderId: Long? = null,
    val isDock: Boolean = false,
    val labelOverride: String? = null,
    val widgetKind: String? = null,
    val appWidgetId: Int = -1
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val pageIndex: Int = 0,
    val cellX: Int = 0,
    val cellY: Int = 0,
    val colorHex: Long = 0x44FFFFFF
)

@Entity(tableName = "pages")
data class PageEntity(
    @PrimaryKey val pageIndex: Int,
    val hidden: Boolean = false,
    val sortOrder: Int = pageIndex
)

@Entity(tableName = "widgets")
data class WidgetEntity(
    @PrimaryKey val appWidgetId: Int,
    val providerComponent: String,
    val builtInType: String = "",
    val spanX: Int = 2,
    val spanY: Int = 2
)

@Entity(tableName = "themes")
data class ThemeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val json: String,
    val thumbnailPath: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val builtIn: Boolean = false
)

@Entity(tableName = "wallpapers")
data class WallpaperEntity(
    @PrimaryKey val id: String,
    val source: String,
    val remoteId: String = "",
    val title: String = "",
    val localPath: String = "",
    val thumbUrl: String = "",
    val fullUrl: String = "",
    val author: String = "",
    val favorite: Boolean = false,
    val appliedAt: Long = 0L
)

@Entity(tableName = "icon_overrides")
data class IconOverrideEntity(
    @PrimaryKey val packageName: String,
    val style: String = "",
    val customPath: String = "",
    val packEntry: String = ""
)

@Dao
interface HomeDao {
    @Query("SELECT * FROM home_items ORDER BY pageIndex ASC, cellY ASC, cellX ASC")
    fun observeAllItems(): Flow<List<HomeItemEntity>>

    @Query("SELECT * FROM home_items ORDER BY pageIndex ASC, cellY ASC, cellX ASC")
    suspend fun getAllItemsOnce(): List<HomeItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: HomeItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<HomeItemEntity>)

    @Update
    suspend fun updateItem(item: HomeItemEntity)

    @Update
    suspend fun updateItems(items: List<HomeItemEntity>)

    @Query("DELETE FROM home_items WHERE id = :id")
    suspend fun deleteItemById(id: Long)

    @Query("DELETE FROM home_items WHERE packageName = :pkg")
    suspend fun deleteByPackage(pkg: String)

    @Query("DELETE FROM home_items")
    suspend fun clearAllHomeItems()

    @Query("SELECT * FROM folders ORDER BY id ASC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Update
    suspend fun updateFolder(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteFolder(id: Long)

    @Query("DELETE FROM folders")
    suspend fun clearFolders()

    @Query("SELECT * FROM pages ORDER BY sortOrder ASC")
    fun observePages(): Flow<List<PageEntity>>

    @Query("SELECT * FROM pages ORDER BY sortOrder ASC")
    suspend fun getPagesOnce(): List<PageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPage(page: PageEntity)

    @Query("DELETE FROM pages")
    suspend fun clearPages()
}

@Dao
interface ThemeDao {
    @Query("SELECT * FROM themes ORDER BY builtIn DESC, createdAt DESC")
    fun observeThemes(): Flow<List<ThemeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTheme(theme: ThemeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertThemes(themes: List<ThemeEntity>)

    @Query("DELETE FROM themes WHERE id = :id AND builtIn = 0")
    suspend fun deleteCustomTheme(id: String)

    @Query("SELECT * FROM themes WHERE id = :id LIMIT 1")
    suspend fun getThemeById(id: String): ThemeEntity?
}

@Dao
interface WallpaperDao {
    @Query("SELECT * FROM wallpapers WHERE favorite = 1 ORDER BY appliedAt DESC")
    fun observeFavorites(): Flow<List<WallpaperEntity>>

    @Query("SELECT * FROM wallpapers WHERE appliedAt > 0 ORDER BY appliedAt DESC LIMIT 100")
    fun observeHistory(): Flow<List<WallpaperEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallpaper(wallpaper: WallpaperEntity)

    @Query("UPDATE wallpapers SET favorite = :fav WHERE id = :id")
    suspend fun setFavorite(id: String, fav: Boolean)

    @Query("SELECT * FROM wallpapers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): WallpaperEntity?
}

@Dao
interface IconOverrideDao {
    @Query("SELECT * FROM icon_overrides")
    fun observeOverrides(): Flow<List<IconOverrideEntity>>

    @Query("SELECT * FROM icon_overrides")
    suspend fun getOverridesOnce(): List<IconOverrideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOverride(override: IconOverrideEntity)

    @Query("DELETE FROM icon_overrides WHERE packageName = :pkg")
    suspend fun deleteOverride(pkg: String)

    @Query("DELETE FROM icon_overrides")
    suspend fun clearAll()
}

@Database(
    entities = [
        HomeItemEntity::class,
        FolderEntity::class,
        PageEntity::class,
        WidgetEntity::class,
        ThemeEntity::class,
        WallpaperEntity::class,
        IconOverrideEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GlassDatabase : RoomDatabase() {
    abstract fun homeDao(): HomeDao
    abstract fun themeDao(): ThemeDao
    abstract fun wallpaperDao(): WallpaperDao
    abstract fun iconOverrideDao(): IconOverrideDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Reserved schema migration hook for future versions
            }
        }
    }
}
