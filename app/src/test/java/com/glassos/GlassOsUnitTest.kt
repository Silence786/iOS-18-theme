package com.glassos

import androidx.compose.ui.graphics.Color
import com.glassos.data.HomeItemEntity
import com.glassos.glass.GlassFallback
import com.glassos.glass.GlassPreset
import com.glassos.glass.IconShape
import com.glassos.glass.IconStyle
import com.glassos.glass.ThemeSnapshot
import com.glassos.launcher.GridLayoutEngine
import com.glassos.launcher.evaluateQuickMathOrUnit
import com.glassos.theme.ThemePackage
import com.glassos.wallpaper.WallpaperNetwork
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassOsUnitTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun themeSnapshotSerializationRoundTripPreservesAllCoreFields() {
        val original = ThemeSnapshot(
            glassPreset = GlassPreset.FROSTED,
            blurRadiusDp = 36f,
            tintOpacity = 0.41f,
            gridColumns = 5,
            gridRows = 7,
            iconStyle = IconStyle.IOS_DARK,
            iconShape = IconShape.CUSTOM_SUPERELLIPSE,
            squircleExponent = 4.6f,
            dynamicIslandEnabled = true,
            reduceTransparency = true,
            lockClockColorHex = 0xFF64D2FF,
            lockClockBold = false
        )
        val pkg = ThemePackage(
            id = "test-id-1",
            name = "Arctic Frosted",
            author = "QA",
            createdAt = 123456789L,
            snapshot = original
        )

        val encoded = json.encodeToString(pkg)
        val decoded = json.decodeFromString<ThemePackage>(encoded)

        assertEquals(pkg.id, decoded.id)
        assertEquals(pkg.name, decoded.name)
        assertEquals(original.glassPreset, decoded.snapshot.glassPreset)
        assertEquals(original.blurRadiusDp, decoded.snapshot.blurRadiusDp, 0.001f)
        assertEquals(original.gridColumns, decoded.snapshot.gridColumns)
        assertEquals(original.iconStyle, decoded.snapshot.iconStyle)
        assertEquals(original.squircleExponent, decoded.snapshot.squircleExponent, 0.001f)
        assertEquals(original.reduceTransparency, decoded.snapshot.reduceTransparency)
        assertEquals(original.lockClockColorHex, decoded.snapshot.lockClockColorHex)
        assertEquals(original.lockClockBold, decoded.snapshot.lockClockBold)
    }

    @Test
    fun contrastRatioAndAccessibleTextColorMeetWcagMinimum() {
        val darkRatio = GlassFallback.contrastRatio(Color.White, Color.Black)
        assertTrue("Expected contrast >= 20, got $darkRatio", darkRatio >= 20f)

        val darkBackdropText = GlassFallback.accessibleTextColor(0.12f)
        assertEquals(Color.White, darkBackdropText)

        val lightBackdropText = GlassFallback.accessibleTextColor(0.92f)
        assertEquals(Color(0xFF111113), lightBackdropText)

        val lightRatio = GlassFallback.contrastRatio(lightBackdropText, Color(0.92f, 0.92f, 0.92f, 1f))
        assertTrue("Expected WCAG AA >= 4.5:1 on bright backdrop, got $lightRatio", lightRatio >= 4.5f)
    }

    @Test
    fun spotlightQuickMathAndUnitConversionsWorkAccurately() {
        assertEquals("42", evaluateQuickMathOrUnit("6 * 7"))
        assertEquals("14", evaluateQuickMathOrUnit("2 + 3 * 4"))
        assertEquals("20", evaluateQuickMathOrUnit("(2 + 3) * 4"))
        assertEquals("2.5", evaluateQuickMathOrUnit("5 / 2"))
        assertEquals("6.21 mi", evaluateQuickMathOrUnit("10 km to mi"))
        assertEquals("212.00 f", evaluateQuickMathOrUnit("100 c in f"))
        assertNull(evaluateQuickMathOrUnit("settings"))
        assertNull(evaluateQuickMathOrUnit("   "))
    }

    @Test
    fun wallpaperUrlValidationAllowsOnlyHttpAndHttps() {
        assertTrue(WallpaperNetwork.isValidHttpUrl("https://images.unsplash.com/photo-1"))
        assertTrue(WallpaperNetwork.isValidHttpUrl("http://wallhaven.cc/api/v1/search"))
        assertFalse(WallpaperNetwork.isValidHttpUrl("javascript:alert(1)"))
        assertFalse(WallpaperNetwork.isValidHttpUrl("file:///etc/passwd"))
        assertFalse(WallpaperNetwork.isValidHttpUrl("ftp://example.com/wall.jpg"))
        assertFalse(WallpaperNetwork.isValidHttpUrl(""))
    }

    @Test
    fun superellipseCurvePointsFitWithinRequestedBounds() {
        val width = 100f
        val height = 100f
        val a = width / 2f
        val b = height / 2f
        val p = 2f / 4.2f
        val steps = 72
        var minX = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var minY = Float.MAX_VALUE
        var maxY = Float.MIN_VALUE
        for (i in 0..steps) {
            val theta = (2.0 * Math.PI * i) / steps
            val cosT = kotlin.math.cos(theta).toFloat()
            val sinT = kotlin.math.sin(theta).toFloat()
            val x = a + a * kotlin.math.sign(cosT) * Math.pow(kotlin.math.abs(cosT).toDouble(), p.toDouble()).toFloat()
            val y = b + b * kotlin.math.sign(sinT) * Math.pow(kotlin.math.abs(sinT).toDouble(), p.toDouble()).toFloat()
            minX = minOf(minX, x)
            maxX = maxOf(maxX, x)
            minY = minOf(minY, y)
            maxY = maxOf(maxY, y)
        }
        assertTrue(minX >= -0.01f && maxX <= 100.01f)
        assertTrue(minY >= -0.01f && maxY <= 100.01f)
    }

    @Test
    fun iconCacheKeyChangesWhenIconStyleOrAccentChanges() {
        val base = ThemeSnapshot(iconStyle = IconStyle.LIQUID_GLASS, autoAccentFromWallpaper = false, accentColorHex = 0xFF0A84FF)
        val tinted = base.copy(iconStyle = IconStyle.TINTED_MONO)
        val otherAccent = base.copy(accentColorHex = 0xFF30D158)

        val keyBase = listOf(base.iconStyle.name, base.iconShape.name, base.effectiveAccentColor().value.toString()).joinToString("_").hashCode()
        val keyTinted = listOf(tinted.iconStyle.name, tinted.iconShape.name, tinted.effectiveAccentColor().value.toString()).joinToString("_").hashCode()
        val keyOtherAccent = listOf(otherAccent.iconStyle.name, otherAccent.iconShape.name, otherAccent.effectiveAccentColor().value.toString()).joinToString("_").hashCode()

        assertNotEquals(keyBase, keyTinted)
        assertNotEquals(keyBase, keyOtherAccent)
    }

    @Test
    fun gridLayoutPreservesBottomRowPlacementWhenMiddleRowsEmpty() {
        val items = listOf(
            HomeItemEntity(id = 1, type = "WIDGET", pageIndex = 0, cellX = 0, cellY = 0, spanX = 2, spanY = 2),
            HomeItemEntity(id = 2, type = "WIDGET", pageIndex = 0, cellX = 2, cellY = 0, spanX = 2, spanY = 2),
            HomeItemEntity(id = 3, type = "APP", packageName = "com.test.top", pageIndex = 0, cellX = 0, cellY = 2),
            HomeItemEntity(id = 4, type = "APP", packageName = "com.test.bottom", pageIndex = 0, cellX = 3, cellY = 7)
        )

        val placed = GridLayoutEngine.resolvePageLayout(items, cols = 4, rows = 8)
        val bottomPlaced = placed.first { it.item.id == 4L }
        assertEquals(3, bottomPlaced.cellX)
        assertEquals(7, bottomPlaced.cellY)

        val nextFree = GridLayoutEngine.findFirstFreeSlot(items, cols = 4, rows = 8)
        assertEquals(1 to 2, nextFree)
    }

    @Test
    fun gridLayoutResolvesFolderExpansionWithoutOverlap() {
        val items = listOf(
            HomeItemEntity(id = 10, type = "FOLDER", pageIndex = 0, cellX = 0, cellY = 2, spanX = 2, spanY = 2),
            HomeItemEntity(id = 11, type = "APP", packageName = "com.test.a", pageIndex = 0, cellX = 1, cellY = 2),
            HomeItemEntity(id = 12, type = "APP", packageName = "com.test.b", pageIndex = 0, cellX = 0, cellY = 3)
        )

        val placed = GridLayoutEngine.resolvePageLayout(items, cols = 4, rows = 6)
        val folder = placed.first { it.item.id == 10L }
        assertEquals(0, folder.cellX)
        assertEquals(2, folder.cellY)
        assertEquals(2, folder.spanX)
        assertEquals(2, folder.spanY)

        val appA = placed.first { it.item.id == 11L }
        val appB = placed.first { it.item.id == 12L }
        // Neither app overlaps the 2x2 folder at (0..1, 2..3)
        assertFalse(appA.cellX in 0..1 && appA.cellY in 2..3)
        assertFalse(appB.cellX in 0..1 && appB.cellY in 2..3)
        assertNotEquals(appA.cellX to appA.cellY, appB.cellX to appB.cellY)
    }
}
