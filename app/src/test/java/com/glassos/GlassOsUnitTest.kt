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
            lockClockBold = false,
            backgroundOverlayEnabled = true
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
        assertTrue(decoded.snapshot.backgroundOverlayEnabled)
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

    @Test
    fun themeJsonParserHandlesFlexibleFormatsAndRejectsUnrelatedJson() {
        // 1) BOM + simplified custom JSON with hex color string & partial keys
        val customJson = "\uFEFF" + """
            {
              "name": "Midnight Neon",
              "accentColor": "#FF375F",
              "glassPreset": "FROSTED",
              "blurRadiusDp": 42,
              "gridColumns": 5,
              "gridRows": 7,
              "iconStyle": "LIQUID_GLASS"
            }
        """.trimIndent()
        val parsed = com.glassos.theme.ThemeExporter.parseThemeJson(customJson, fallbackName = "Fallback")
        assertTrue(parsed != null)
        assertEquals("Midnight Neon", parsed!!.name)
        assertEquals(0xFFFF375FL, parsed.snapshot.accentColorHex)
        assertEquals(GlassPreset.FROSTED, parsed.snapshot.glassPreset)
        assertEquals(42f, parsed.snapshot.blurRadiusDp, 0.01f)
        assertEquals(5, parsed.snapshot.gridColumns)
        assertEquals(7, parsed.snapshot.gridRows)
        assertEquals(IconStyle.LIQUID_GLASS, parsed.snapshot.iconStyle)

        // 2) Wrapped {"theme": {...}} without "id" field
        val wrapped = """
            {
              "theme": {
                "title": "Wrapped Slate",
                "snapshot": {
                  "blurRadiusDp": 20.5,
                  "darkMode": true
                }
              }
            }
        """.trimIndent()
        val parsedWrapped = com.glassos.theme.ThemeExporter.parseThemeJson(wrapped)
        assertTrue(parsedWrapped != null)
        assertEquals("Wrapped Slate", parsedWrapped!!.name)
        assertEquals(20.5f, parsedWrapped.snapshot.blurRadiusDp, 0.01f)
        assertTrue(parsedWrapped.id.isNotBlank())

        // 3) Unrelated JSON object returns null instead of crashing or silently applying empty theme
        val unrelated = """{"hello": "world", "count": 3}"""
        assertNull(com.glassos.theme.ThemeExporter.parseThemeJson(unrelated))
    }

    @Test
    fun iosDarkIconPackAssignsDistinctIconsWithoutCollisions() {
        val telegram = com.glassos.icons.Ios18DarkIconPack.resolveIconKindName("org.telegram.messenger", "Telegram")
        val whatsapp = com.glassos.icons.Ios18DarkIconPack.resolveIconKindName("com.whatsapp", "WhatsApp")
        val messenger = com.glassos.icons.Ios18DarkIconPack.resolveIconKindName("com.facebook.orca", "Messenger")
        val sms = com.glassos.icons.Ios18DarkIconPack.resolveIconKindName("com.google.android.apps.messaging", "Messages")
        val drive = com.glassos.icons.Ios18DarkIconPack.resolveIconKindName("com.google.android.apps.docs", "Drive")
        val files = com.glassos.icons.Ios18DarkIconPack.resolveIconKindName("com.google.android.apps.nbu.files", "Files")
        val gmail = com.glassos.icons.Ios18DarkIconPack.resolveIconKindName("com.google.android.gm", "Gmail")
        val chrome = com.glassos.icons.Ios18DarkIconPack.resolveIconKindName("com.android.chrome", "Chrome")
        val youtube = com.glassos.icons.Ios18DarkIconPack.resolveIconKindName("com.google.android.youtube", "YouTube")
        val spotify = com.glassos.icons.Ios18DarkIconPack.resolveIconKindName("com.spotify.music", "Spotify")

        assertEquals("TELEGRAM", telegram)
        assertEquals("WHATSAPP", whatsapp)
        assertEquals("MESSENGER", messenger)
        assertEquals("MESSAGES", sms)
        assertEquals("GOOGLE_DRIVE", drive)
        assertEquals("FILES", files)
        assertEquals("GMAIL", gmail)
        assertEquals("CHROME", chrome)
        assertEquals("YOUTUBE", youtube)
        assertEquals("SPOTIFY", spotify)

        // Ensure all 10 are completely distinct
        val resolvedSet = setOf(telegram, whatsapp, messenger, sms, drive, files, gmail, chrome, youtube, spotify)
        assertEquals(10, resolvedSet.size)

        // Ensure unrelated package containing "gm" or "pay" substring doesn't false-match Mail or Wallet
        assertNull(com.glassos.icons.Ios18DarkIconPack.resolveIconKindName("com.figma.mirror", "Figma"))
        assertNull(com.glassos.icons.Ios18DarkIconPack.resolveIconKindName("com.example.display", "Display"))
        // Google Docs editor shouldn't masquerade as Google Drive
        assertNull(com.glassos.icons.Ios18DarkIconPack.resolveIconKindName("com.google.android.apps.docs.editors.docs", "Docs"))
    }

    @Test
    fun liquidGlassVolumeHudComputesFractionAndEdgeBumps() {
        val mid = com.glassos.overlay.LiquidGlassVolumeHudState.computeStep(
            currentVol = 8,
            maxVol = 15,
            direction = 1,
            nowMs = 1000L,
            channel = com.glassos.overlay.VolumeStreamChannel.MEDIA
        )
        assertTrue(mid.visible)
        assertEquals(0, mid.edgeBump)
        assertEquals(8f / 15f, mid.fraction, 0.001f)
        assertEquals(4, mid.channels.size)

        val ringStep = com.glassos.overlay.LiquidGlassVolumeHudState.computeStep(
            currentVol = 5,
            maxVol = 7,
            direction = 1,
            nowMs = 1500L,
            channel = com.glassos.overlay.VolumeStreamChannel.RING,
            previous = mid
        )
        assertEquals(com.glassos.overlay.VolumeStreamChannel.RING, ringStep.activeChannel)
        assertEquals(5, ringStep.levelOf(com.glassos.overlay.VolumeStreamChannel.RING).volume)
        assertEquals(8, ringStep.levelOf(com.glassos.overlay.VolumeStreamChannel.MEDIA).volume)

        val alarmStep = com.glassos.overlay.LiquidGlassVolumeHudState.computeStep(
            currentVol = 6,
            maxVol = 7,
            direction = 1,
            nowMs = 1750L,
            channel = com.glassos.overlay.VolumeStreamChannel.ALARM,
            previous = ringStep
        )
        assertEquals(6, alarmStep.levelOf(com.glassos.overlay.VolumeStreamChannel.ALARM).volume)

        val notifStep = com.glassos.overlay.LiquidGlassVolumeHudState.computeStep(
            currentVol = 3,
            maxVol = 7,
            direction = -1,
            nowMs = 1900L,
            channel = com.glassos.overlay.VolumeStreamChannel.NOTIFICATION,
            previous = alarmStep
        )
        assertEquals(3, notifStep.levelOf(com.glassos.overlay.VolumeStreamChannel.NOTIFICATION).volume)

        val topBump = com.glassos.overlay.LiquidGlassVolumeHudState.computeStep(
            currentVol = 20,
            maxVol = 15,
            direction = 1,
            nowMs = 2000L
        )
        assertEquals(15, topBump.volume)
        assertEquals(1f, topBump.fraction, 0.001f)
        assertEquals(1, topBump.edgeBump)

        val bottomBump = com.glassos.overlay.LiquidGlassVolumeHudState.computeStep(
            currentVol = -2,
            maxVol = 15,
            direction = -1,
            nowMs = 3000L
        )
        assertEquals(0, bottomBump.volume)
        assertEquals(0f, bottomBump.fraction, 0.001f)
        assertEquals(-1, bottomBump.edgeBump)

        val defaults = ThemeSnapshot()
        assertTrue(defaults.hideStatusBar)
        assertTrue(defaults.liquidVolumeHudEnabled)
        assertFalse(defaults.backgroundOverlayEnabled)
        assertEquals(120, defaults.targetFps)
    }

    @Test
    fun vaultPinHasherValidatesFormatsAndVerifiesSaltedHashes() {
        assertTrue(com.glassos.vault.VaultPinHasher.isValidPinFormat("0451"))
        assertFalse(com.glassos.vault.VaultPinHasher.isValidPinFormat("123"))
        assertFalse(com.glassos.vault.VaultPinHasher.isValidPinFormat("12345"))
        assertFalse(com.glassos.vault.VaultPinHasher.isValidPinFormat("12ab"))

        val salt1 = com.glassos.vault.VaultPinHasher.generateSaltHex()
        val salt2 = com.glassos.vault.VaultPinHasher.generateSaltHex()
        assertEquals(32, salt1.length)
        assertNotEquals(salt1, salt2)

        val hash1 = com.glassos.vault.VaultPinHasher.hashPin("2580", salt1)
        val hash2 = com.glassos.vault.VaultPinHasher.hashPin("2580", salt2)
        assertEquals(64, hash1.length)
        assertNotEquals(hash1, hash2)

        assertTrue(com.glassos.vault.VaultPinHasher.verifyPin("2580", salt1, hash1))
        assertFalse(com.glassos.vault.VaultPinHasher.verifyPin("2581", salt1, hash1))
        assertFalse(com.glassos.vault.VaultPinHasher.verifyPin("2580", "", hash1))
        assertFalse(com.glassos.vault.VaultPinHasher.verifyPin("bad!", salt1, hash1))
    }

    @Test
    fun vaultIndexSerializationPreservesMediaEntries() {
        val index = com.glassos.vault.VaultIndex(
            entries = listOf(
                com.glassos.vault.VaultMediaEntry(
                    id = "p-1",
                    type = com.glassos.vault.VaultMediaType.PHOTO,
                    displayName = "sunset.jpg",
                    mimeType = "image/jpeg",
                    fileName = "p-1.jpg",
                    thumbFileName = "p-1_thumb.jpg",
                    sizeBytes = 204_800L,
                    durationMs = 0L,
                    addedAtMs = 1_700_000_000_000L
                ),
                com.glassos.vault.VaultMediaEntry(
                    id = "v-1",
                    type = com.glassos.vault.VaultMediaType.VIDEO,
                    displayName = "clip.mp4",
                    mimeType = "video/mp4",
                    fileName = "v-1.mp4",
                    thumbFileName = "v-1_thumb.jpg",
                    sizeBytes = 4_200_000L,
                    durationMs = 15_400L,
                    addedAtMs = 1_700_000_010_000L
                ),
                com.glassos.vault.VaultMediaEntry(
                    id = "a-1",
                    type = com.glassos.vault.VaultMediaType.AUDIO,
                    displayName = "voice.mp3",
                    mimeType = "audio/mpeg",
                    fileName = "a-1.mp3",
                    sizeBytes = 980_000L,
                    durationMs = 62_000L,
                    addedAtMs = 1_700_000_020_000L
                )
            )
        )

        val encoded = json.encodeToString(index)
        val decoded = json.decodeFromString<com.glassos.vault.VaultIndex>(encoded)

        assertEquals(3, decoded.entries.size)
        assertEquals(com.glassos.vault.VaultMediaType.PHOTO, decoded.entries[0].type)
        assertEquals("p-1_thumb.jpg", decoded.entries[0].thumbFileName)
        assertEquals(com.glassos.vault.VaultMediaType.VIDEO, decoded.entries[1].type)
        assertEquals(15_400L, decoded.entries[1].durationMs)
        assertEquals(com.glassos.vault.VaultMediaType.AUDIO, decoded.entries[2].type)
        assertEquals(62_000L, decoded.entries[2].durationMs)
    }

    @Test
    fun dynamicIslandFocusTimerTicksAndResetsCleanly() {
        com.glassos.overlay.DynamicIslandLiveState.selectPresetSeconds(60)
        val initial = com.glassos.overlay.DynamicIslandLiveState.timer.value
        assertEquals(60, initial.totalSeconds)
        assertEquals(60, initial.remainingSeconds)
        assertTrue(initial.running)
        assertEquals("01:00", initial.formattedTime)

        com.glassos.overlay.DynamicIslandLiveState.tickOneSecond()
        val afterTick = com.glassos.overlay.DynamicIslandLiveState.timer.value
        assertEquals(59, afterTick.remainingSeconds)
        assertEquals("00:59", afterTick.formattedTime)
        assertTrue(afterTick.progressFraction < 1f && afterTick.progressFraction > 0.9f)

        com.glassos.overlay.DynamicIslandLiveState.toggleRunning()
        assertFalse(com.glassos.overlay.DynamicIslandLiveState.timer.value.running)
        com.glassos.overlay.DynamicIslandLiveState.tickOneSecond()
        assertEquals(59, com.glassos.overlay.DynamicIslandLiveState.timer.value.remainingSeconds)

        com.glassos.overlay.DynamicIslandLiveState.reset()
        val reset = com.glassos.overlay.DynamicIslandLiveState.timer.value
        assertEquals(60, reset.remainingSeconds)
        assertFalse(reset.running)
    }

    @Test
    fun gridLayoutClampedNeverPlacesItemsBelowScreenRows() {
        val cols = 4
        val rows = 6
        val items = mutableListOf<HomeItemEntity>()
        // Two 2x2 widgets fill rows 0..1 (8 slots), leaving 16 slots (4*4) on this page
        items.add(HomeItemEntity(id = 100, type = "WIDGET", pageIndex = 0, cellX = 0, cellY = 0, spanX = 2, spanY = 2))
        items.add(HomeItemEntity(id = 101, type = "WIDGET", pageIndex = 0, cellX = 2, cellY = 0, spanX = 2, spanY = 2))
        // Add 20 apps (some pre-saved below screen at cellY = 6 or 7)
        for (i in 0 until 20) {
            items.add(
                HomeItemEntity(
                    id = 200L + i,
                    type = "APP",
                    packageName = "com.test.app$i",
                    pageIndex = 0,
                    cellX = i % cols,
                    cellY = 2 + (i / cols) // last 4 have cellY = 6 (below screen!)
                )
            )
        }

        val result = GridLayoutEngine.resolvePageLayoutClamped(items, cols = cols, rows = rows)
        assertEquals(18, result.placed.size) // 2 widgets + 16 apps fit inside 4x6
        assertEquals(4, result.overflow.size) // 4 excess apps overflow cleanly to side page
        assertTrue(result.placed.all { it.cellY >= 0 && it.cellY + it.spanY <= rows })

        // Standard resolvePageLayout matches placed list and also respects strict bounds
        val directPlaced = GridLayoutEngine.resolvePageLayout(items, cols = cols, rows = rows)
        assertEquals(result.placed.size, directPlaced.size)
        assertTrue(directPlaced.all { it.cellY + it.spanY <= rows })
    }

    @Test
    fun smartFolderPlannerGroupsTwoOrMoreAppsAndKeepsSinglesStandalone() {
        val apps = listOf(
            HomeItemEntity(id = 1, type = "APP", packageName = "com.whatsapp"),
            HomeItemEntity(id = 2, type = "APP", packageName = "org.telegram.messenger"),
            HomeItemEntity(id = 3, type = "APP", packageName = "com.google.android.youtube"),
            HomeItemEntity(id = 4, type = "APP", packageName = "com.spotify.music"),
            HomeItemEntity(id = 5, type = "APP", packageName = "com.android.calculator2")
        )
        val categories = mapOf(
            "com.whatsapp" to com.glassos.launcher.AppCategory.SOCIAL,
            "org.telegram.messenger" to com.glassos.launcher.AppCategory.SOCIAL,
            "com.google.android.youtube" to com.glassos.launcher.AppCategory.ENTERTAINMENT,
            "com.spotify.music" to com.glassos.launcher.AppCategory.ENTERTAINMENT,
            "com.android.calculator2" to com.glassos.launcher.AppCategory.UTILITIES
        )

        val plan = GridLayoutEngine.planSmartFolderGroups(apps, categories)
        assertEquals(2, plan.groupedByCategory.size)
        assertEquals(2, plan.groupedByCategory[com.glassos.launcher.AppCategory.SOCIAL]?.size)
        assertEquals(2, plan.groupedByCategory[com.glassos.launcher.AppCategory.ENTERTAINMENT]?.size)
        assertEquals(1, plan.ungroupedApps.size)
        assertEquals("com.android.calculator2", plan.ungroupedApps.first().packageName)
    }

    @Test
    fun speedDialContactsRoundTripAndSanitizeDigits() {
        val contacts = listOf(
            com.glassos.vault.SpeedDialContact(
                slotIndex = 0,
                name = "Ali Khan",
                phone = "+92 (300) 123-4567",
                action = com.glassos.vault.SpeedDialAction.WHATSAPP
            ),
            com.glassos.vault.SpeedDialContact(
                slotIndex = 1,
                name = "Home",
                phone = "042-3555-1234",
                action = com.glassos.vault.SpeedDialAction.CALL
            )
        )
        assertEquals("+923001234567", contacts[0].sanitizedDigits)
        assertEquals("AK", contacts[0].initials)
        assertEquals("H", contacts[1].initials)

        val encoded = com.glassos.data.SettingsStore.encodeSpeedDialJson(contacts)
        val decoded = com.glassos.data.SettingsStore.decodeSpeedDialJson(encoded)
        assertEquals(2, decoded.size)
        assertEquals("Ali Khan", decoded[0].name)
        assertEquals(com.glassos.vault.SpeedDialAction.WHATSAPP, decoded[0].action)
        assertEquals("04235551234", decoded[1].sanitizedDigits)
    }

    @Test
    fun priorityItemWinsCornerDropWithoutSnappingBack() {
        val existingFolder = HomeItemEntity(
            id = 5L,
            type = "FOLDER",
            pageIndex = 0,
            cellX = 3,
            cellY = 5,
            spanX = 1,
            spanY = 1,
            parentFolderId = 99L
        )
        val movedApp = HomeItemEntity(
            id = 42L,
            type = "APP",
            packageName = "com.example.corner",
            pageIndex = 0,
            cellX = 3,
            cellY = 5
        )
        val result = GridLayoutEngine.resolvePageLayoutClamped(
            itemsOnPage = listOf(existingFolder, movedApp),
            cols = 4,
            rows = 6,
            priorityItemId = movedApp.id
        )
        val placedMoved = result.placed.first { it.item.id == movedApp.id }
        assertEquals(3, placedMoved.cellX)
        assertEquals(5, placedMoved.cellY)
    }

    @Test
    fun folderSpansSupportHorizontalAndVerticalExpansion() {
        val spans = listOf(
            2 to 1,
            3 to 1,
            4 to 1,
            1 to 2,
            1 to 3,
            1 to 4,
            2 to 2
        )
        spans.forEach { (sx, sy) ->
            val folder = HomeItemEntity(id = 10L, type = "FOLDER", spanX = sx, spanY = sy)
            val resolved = GridLayoutEngine.itemSpan(folder, cols = 4, rows = 6)
            assertEquals(sx to sy, resolved)
        }
    }

    @Test
    fun folderSpawnResolveItemCellHandlesValidAndCollidedCells() {
        val blocker = HomeItemEntity(id = 1L, type = "WIDGET", pageIndex = 0, cellX = 0, cellY = 0, spanX = 2, spanY = 2)
        val unplacedTarget = HomeItemEntity(id = 2L, type = "APP", packageName = "com.example.a", pageIndex = 0, cellX = -1, cellY = -1)
        val cornerTarget = HomeItemEntity(id = 3L, type = "APP", packageName = "com.example.b", pageIndex = 0, cellX = 3, cellY = 5)

        val resolvedUnplaced = GridLayoutEngine.resolveItemCell(
            itemsOnPage = listOf(blocker, unplacedTarget, cornerTarget),
            targetId = unplacedTarget.id,
            cols = 4,
            rows = 6,
            fallbackX = unplacedTarget.cellX,
            fallbackY = unplacedTarget.cellY
        )
        assertEquals(2 to 0, resolvedUnplaced)

        val resolvedCorner = GridLayoutEngine.resolveItemCell(
            itemsOnPage = listOf(blocker, unplacedTarget, cornerTarget),
            targetId = cornerTarget.id,
            cols = 4,
            rows = 6
        )
        assertEquals(3 to 5, resolvedCorner)
    }

    @Test
    fun defaultOriginalMobileIconsAndDarkIconsToggleWorkAsExpected() {
        val defaults = ThemeSnapshot()
        assertEquals(IconStyle.ORIGINAL, defaults.iconStyle)
        assertFalse(defaults.useBuiltInIosDarkPack)
        assertEquals(1.0f, defaults.iconSizeScale, 0.001f)

        val toggle = com.glassos.settings.SettingsSchema.allItems
            .filterIsInstance<com.glassos.settings.SettingItem.Toggle>()
            .first { it.key == "dark_icons_toggle" }

        assertFalse(toggle.getter(defaults))

        val darkState = toggle.setter(defaults, true)
        assertTrue(toggle.getter(darkState))
        assertEquals(IconStyle.IOS_DARK, darkState.iconStyle)
        assertTrue(darkState.useBuiltInIosDarkPack)

        val backToLight = toggle.setter(darkState, false)
        assertFalse(toggle.getter(backToLight))
        assertEquals(IconStyle.ORIGINAL, backToLight.iconStyle)
        assertFalse(backToLight.useBuiltInIosDarkPack)
    }

    @Test
    fun luminousLiquidGlassDefaultsAndCrossPageFolderExtractionWork() {
        val defaults = ThemeSnapshot()
        assertEquals(com.glassos.glass.ThemeMode.LIGHT, defaults.themeMode)
        assertEquals(GlassPreset.LIQUID, defaults.glassPreset)
        assertTrue(defaults.tintOpacity <= 0.20f)
        assertTrue(defaults.specularRimIntensity >= 0.95f)

        val existingOnPage2 = HomeItemEntity(
            id = 50L,
            type = "APP",
            packageName = "com.existing.page2",
            pageIndex = 1,
            cellX = 2,
            cellY = 3
        )
        val extractedFromFolder = HomeItemEntity(
            id = 51L,
            type = "APP",
            packageName = "com.extracted.app",
            pageIndex = 1,
            cellX = 2,
            cellY = 3,
            parentFolderId = null
        )
        val resolved = GridLayoutEngine.resolvePageLayoutClamped(
            itemsOnPage = listOf(extractedFromFolder, existingOnPage2),
            cols = 4,
            rows = 6,
            priorityItemId = extractedFromFolder.id
        )
        val placedExtracted = resolved.placed.first { it.item.id == extractedFromFolder.id }
        val displacedExisting = resolved.placed.first { it.item.id == existingOnPage2.id }
        assertEquals(2, placedExtracted.cellX)
        assertEquals(3, placedExtracted.cellY)
        assertNull(placedExtracted.item.parentFolderId)
        assertNotEquals(2 to 3, displacedExisting.cellX to displacedExisting.cellY)
    }
}
