package com.glassos.icons

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.glassos.GlassApp
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.FileOutputStream

/**
 * Icon-pack-compatible ContentProvider allowing third-party launchers to query
 * rendered GlassOS icons by package name: content://<applicationId>.iconpack/icon/<package>
 */
class IconPackProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val cursor = MatrixCursor(arrayOf("package", "style"))
        val app = context?.applicationContext as? GlassApp ?: return cursor
        val styleName = app.container.settingsStore.snapshot.value.iconStyle.name
        cursor.addRow(arrayOf(context?.packageName ?: "com.glassos", styleName))
        return cursor
    }

    override fun getType(uri: Uri): String = "image/png"

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val pkg = uri.lastPathSegment ?: return null
        val ctx = context ?: return null
        val app = ctx.applicationContext as? GlassApp ?: return null
        val snapshot = app.container.settingsStore.snapshot.value
        val bmp = runBlocking {
            app.container.iconEngine.getRenderedIcon(pkg, "", snapshot = snapshot)
        } ?: return null
        val dir = File(ctx.cacheDir, "icons").apply { mkdirs() }
        val file = File(dir, "$pkg.png")
        FileOutputStream(file).use { out ->
            bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
