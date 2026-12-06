package com.glassos.settings

import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import com.glassos.launcher.GridLayoutEngine
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.glassos.access.GlassAccessibilityService
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassSystemColors
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalIsDarkTheme
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.ThemeMode
import com.glassos.glass.ThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import com.glassos.util.Haptics
import com.glassos.util.Perf
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    initialCategory: SettingsCategory? = null
) {
    val context = LocalContext.current
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val permState by viewModel.permissionState.collectAsStateWithLifecycle()
    val themes by viewModel.themes.collectAsStateWithLifecycle()
    val textStyles = LocalGlassTextStyles.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var searchQuery by remember { mutableStateOf("") }
    var showAltIconDialog by remember { mutableStateOf(false) }
    var showApiKeysDialog by remember { mutableStateOf(false) }
    var showResetAllDialog by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }
    var showOemGuide by remember { mutableStateOf(false) }
    var showDevMenu by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableIntStateOf(0) }
    var newThemeName by remember { mutableStateOf("") }

    LifecycleResumeEffect(Unit) {
        viewModel.permissionManager.refresh()
        onPauseOrDispose { }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = viewModel.importThemeUri(uri)
                Toast.makeText(
                    context,
                    if (res.isSuccess) "Imported theme: ${res.getOrNull()?.name}" else "Import failed",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val filteredItems = remember(searchQuery, selectedCategory) {
        when {
            searchQuery.isNotBlank() -> SettingsSchema.allItems.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                    it.subtitle.contains(searchQuery, ignoreCase = true) ||
                    it.keywords.contains(searchQuery, ignoreCase = true)
            }
            selectedCategory != null -> SettingsSchema.allItems.filter { it.category == selectedCategory }
            else -> emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectedCategory != null && searchQuery.isBlank()) {
                IconButton(onClick = { selectedCategory = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
            }
            Text(
                text = selectedCategory?.title ?: "Settings",
                color = Color.White,
                style = textStyles.largeTitle,
                modifier = Modifier.weight(1f)
            )
            if (viewModel.glassEngine.isCompatibilityMode()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x55FF9F0A))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Compatibility Mode", color = Color.White, style = textStyles.caption2)
                }
            }
        }

        // Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = GlassRadii.medium, tintLevel = GlassTintLevel.THIN)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text("Search all settings…", color = Color.White.copy(alpha = 0.55f), style = textStyles.subhead)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = textStyles.subhead.copy(color = Color.White),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.fillMaxWidth().testTag("settings_search_input")
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        val showingRoot = selectedCategory == null && searchQuery.isBlank()
        AnimatedContent(
            targetState = showingRoot,
            transitionSpec = {
                val toDetail = !targetState
                (slideInHorizontally(tween(240)) { w -> if (toDetail) w / 4 else -w / 4 } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(180)) { w -> if (toDetail) -w / 5 else w / 5 } + fadeOut(tween(150)))
            },
            label = "settings_nav_transition"
        ) { isRoot ->
        if (isRoot) {
            // Root Settings List with Persistent Permission Health Card
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    PermissionHealthCard(
                        grantedCount = permState.grantedCount,
                        total = 5,
                        onClick = { selectedCategory = SettingsCategory.PERMISSIONS }
                    )
                }

                item {
                    val isDark = LocalIsDarkTheme.current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Color(0xFF1C1C1E)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.DarkMode, contentDescription = "Dark Mode", tint = snapshot.effectiveAccentColor(), modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Dark Mode", color = Color.White, style = textStyles.headline)
                                Text(
                                    if (isDark) "OLED Dark active" else "Light Glass active",
                                    color = Color.White.copy(alpha = 0.65f),
                                    style = textStyles.caption1
                                )
                            }
                        }
                        Switch(
                            checked = isDark,
                            onCheckedChange = { checked ->
                                viewModel.applySettingUpdate {
                                    it.copy(themeMode = if (checked) ThemeMode.DARK else ThemeMode.LIGHT)
                                }
                            }
                        )
                    }
                }

                items(SettingsCategory.entries, key = { it.name }) { cat ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassPressScale(0.98f)
                            .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR)
                            .clickable { selectedCategory = cat }
                            .testTag("settings_cat_${cat.name.lowercase()}")
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color(cat.iconHex)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(cat.title.take(1), color = Color.White, style = textStyles.headline)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.title, color = Color.White, style = textStyles.headline)
                            Text(cat.subtitle, color = Color.White.copy(alpha = 0.65f), style = textStyles.caption1)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = 0.6f))
                    }
                }
                item {
                    Text(
                        text = "Silence iOS 18 · Developed by Silence",
                        color = Color.White.copy(alpha = 0.6f),
                        style = textStyles.caption1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                    )
                }
                item { Spacer(Modifier.height(90.dp)) }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Live Mini Preview Pane for Appearance / Icons
                if (selectedCategory == SettingsCategory.APPEARANCE || selectedCategory == SettingsCategory.ICONS) {
                    item { LiveGlassPreviewPane(snapshot = snapshot) }
                }

                // Special Category Panels
                if (selectedCategory == SettingsCategory.HOME) {
                    item {
                        HomeGridPresetsPanel(
                            currentCols = snapshot.gridColumns,
                            currentRows = snapshot.gridRows,
                            accent = snapshot.effectiveAccentColor(),
                            onSelectPreset = { cols, rows ->
                                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                viewModel.applyGridPreset(cols, rows)
                                Toast.makeText(
                                    context,
                                    "Applied ${cols}×${rows} grid & filled pages",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onReflowPages = {
                                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                viewModel.reflowHomePages()
                                Toast.makeText(
                                    context,
                                    "Pages balanced cleanly (${snapshot.gridColumns}×${snapshot.gridRows})",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }
                }

                if (selectedCategory == SettingsCategory.PERMISSIONS) {
                    item {
                        PermissionsDetailPanel(
                            viewModel = viewModel,
                            onShowOemGuide = { showOemGuide = true }
                        )
                    }
                }

                if (selectedCategory == SettingsCategory.THEMES) {
                    item {
                        ThemesManagementPanel(
                            themes = themes,
                            newThemeName = newThemeName,
                            onNameChange = { newThemeName = it },
                            onSaveTheme = {
                                viewModel.saveCurrentAsTheme(newThemeName)
                                newThemeName = ""
                            },
                            onApplyTheme = viewModel::applyTheme,
                            onDeleteTheme = viewModel::deleteCustomTheme,
                            onExportTheme = {
                                scope.launch {
                                    val shareIntent = viewModel.exportThemeFile(newThemeName.ifBlank { "glassos_theme" })
                                    context.startActivity(Intent.createChooser(shareIntent, "Export .glasstheme"))
                                }
                            },
                            onImportTheme = { importLauncher.launch(arrayOf("*/*")) },
                            onShowQr = { showQrDialog = true }
                        )
                    }
                }

                if (selectedCategory == SettingsCategory.ABOUT) {
                    item {
                        AboutAndPrivacyPanel(
                            onVersionTap = {
                                versionTapCount++
                                if (versionTapCount >= 7) {
                                    showDevMenu = true
                                    versionTapCount = 0
                                }
                            }
                        )
                    }
                }

                items(filteredItems, key = { it.key }) { item ->
                    SettingRowRenderer(
                        item = item,
                        snapshot = snapshot,
                        onUpdate = { transform ->
                            Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
                            viewModel.applySettingUpdate(transform)
                        },
                        onAction = { actionId ->
                            when (actionId) {
                                "switch_alt_icon" -> showAltIconDialog = true
                                "manage_api_keys" -> showApiKeysDialog = true
                                "clear_icon_cache" -> {
                                    viewModel.clearIconCache()
                                    Toast.makeText(context, "Icon cache regenerated", Toast.LENGTH_SHORT).show()
                                }
                                "pin_shortcuts" -> {
                                    viewModel.shortcutPinner.pinGlassSettingsShortcut()
                                    viewModel.shortcutPinner.pinWallpaperHubShortcut()
                                    Toast.makeText(context, "Shortcut pin requested", Toast.LENGTH_SHORT).show()
                                }
                                "export_theme" -> {
                                    scope.launch {
                                        val intent = viewModel.exportThemeFile("my_glassos_theme")
                                        context.startActivity(Intent.createChooser(intent, "Export .glasstheme"))
                                    }
                                }
                                "import_theme" -> importLauncher.launch(arrayOf("*/*"))
                                "reset_theme" -> {
                                    viewModel.resetTheme()
                                    Toast.makeText(context, "Appearance reset", Toast.LENGTH_SHORT).show()
                                }
                                "reset_all" -> showResetAllDialog = true
                            }
                        }
                    )
                }

                item { Spacer(Modifier.height(90.dp)) }
            }
        }
        }
    }

    if (showAltIconDialog) {
        AlternateAppIconDialog(
            currentAlias = snapshot.activeAppIconAlias,
            onSelect = { alias ->
                val ok = viewModel.switchAlternateIcon(alias)
                Toast.makeText(
                    context,
                    if (ok) "App icon updated to $alias" else "Wait 2s before switching again",
                    Toast.LENGTH_SHORT
                ).show()
                showAltIconDialog = false
            },
            onDismiss = { showAltIconDialog = false }
        )
    }

    if (showApiKeysDialog) {
        ApiKeysDialog(
            viewModel = viewModel,
            onDismiss = { showApiKeysDialog = false }
        )
    }

    if (showResetAllDialog) {
        var typed by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showResetAllDialog = false },
            title = { Text("Reset Everything") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Type RESET to clear all home pages, folders, widgets, and appearance settings.")
                    OutlinedTextField(value = typed, onValueChange = { typed = it }, label = { Text("Type RESET") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (typed.trim().equals("RESET", ignoreCase = true)) {
                            viewModel.resetEverything()
                            showResetAllDialog = false
                            Toast.makeText(context, "All settings reset", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("Confirm Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetAllDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showQrDialog) {
        val code = remember { viewModel.themeExporter.encodeCompactShareCode() }
        val matrix = remember(code) { viewModel.themeExporter.buildShareMatrix(code) }
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = { Text("Share Theme Matrix") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Canvas(modifier = Modifier.size(180.dp).background(Color.White).padding(8.dp)) {
                        val cell = size.width / matrix.size
                        for (y in matrix.indices) {
                            for (x in matrix[y].indices) {
                                if (matrix[y][x]) {
                                    drawRect(Color.Black, topLeft = Offset(x * cell, y * cell), size = Size(cell, cell))
                                }
                            }
                        }
                    }
                    Text(code.take(44) + "…", style = textStyles.caption2)
                }
            },
            confirmButton = {
                TextButton(onClick = { showQrDialog = false }) { Text("Done") }
            }
        )
    }

    if (showOemGuide) {
        AlertDialog(
            onDismissRequest = { showOemGuide = false },
            title = { Text("OEM Battery & Autostart Guide") },
            text = {
                Text(
                    "On Xiaomi, Oppo, Vivo, Realme, and Samsung devices:\n" +
                        "1. Open App Info > Battery > Set to Unrestricted.\n" +
                        "2. Enable Autostart / Background Activity.\n" +
                        "3. Lock GlassOS 18 in the Recents switcher so the Accessibility Service stays active."
                )
            },
            confirmButton = {
                TextButton(onClick = { showOemGuide = false }) { Text("Got it") }
            }
        )
    }

    if (showDevMenu) {
        val fps by Perf.fps.collectAsStateWithLifecycle()
        val avgMs by Perf.avgFrameMs.collectAsStateWithLifecycle()
        AlertDialog(
            onDismissRequest = { showDevMenu = false },
            title = { Text("Developer Menu") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current FPS: $fps · Avg Frame: ${"%.2f".format(avgMs)} ms")
                    Text("AGSL RuntimeShader Supported: ${viewModel.glassEngine.supportsAgsl()}")
                    Text("Compatibility Mode (< API 31): ${viewModel.glassEngine.isCompatibilityMode()}")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Show FPS Overlay", modifier = Modifier.weight(1f))
                        Switch(
                            checked = snapshot.showFpsOverlay,
                            onCheckedChange = { checked ->
                                viewModel.applySettingUpdate { s -> s.copy(showFpsOverlay = checked) }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDevMenu = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun LiveGlassPreviewPane(snapshot: ThemeSnapshot) {
    val textStyles = LocalGlassTextStyles.current
    val previewBlurDp = (snapshot.blurRadiusDp * 0.45f).coerceIn(0f, 32f).dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF0A0B0E))
    ) {
        // Blurred backdrop layer inside preview so blur slider updates visibly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .let { mod ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !snapshot.reduceTransparency && previewBlurDp > 0.dp) {
                        mod.blur(previewBlurDp)
                    } else mod
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF090A0D), Color(0xFF1A1C24), Color(0xFF282B36))
                    )
                )
                drawCircle(
                    color = snapshot.effectiveAccentColor().copy(alpha = 0.72f),
                    radius = size.minDimension * 0.48f,
                    center = Offset(size.width * 0.25f, size.height * 0.38f)
                )
                drawCircle(
                    color = Color(0xFF636366).copy(alpha = 0.65f),
                    radius = size.minDimension * 0.36f,
                    center = Offset(size.width * 0.78f, size.height * 0.68f)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Live Liquid Glass Preview", color = Color.White, style = textStyles.headline)
                    Text(
                        "Preset: ${snapshot.glassPreset.label} · Blur ${snapshot.blurRadiusDp.toInt()}dp",
                        color = Color.White.copy(alpha = 0.80f),
                        style = textStyles.caption1
                    )
                }
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .liquidGlass(
                            cornerRadius = 14.dp,
                            tintLevel = GlassTintLevel.THICK,
                            accentTint = snapshot.effectiveAccentColor()
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("18", color = Color.White, style = textStyles.title3)
                }
            }
        }
    }
}

@Composable
private fun HomeGridPresetsPanel(
    currentCols: Int,
    currentRows: Int,
    accent: Color,
    onSelectPreset: (Int, Int) -> Unit,
    onReflowPages: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
            .padding(16.dp)
            .testTag("home_grid_presets_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.GridView, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Column {
                    Text("Home Grid Layout", color = Color.White, style = textStyles.headline)
                    Text("Choose columns × rows (reflows pages cleanly)", color = Color.White.copy(alpha = 0.68f), style = textStyles.caption1)
                }
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.25f))
                    .border(1.dp, accent, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text("${currentCols} × ${currentRows}", color = Color.White, style = textStyles.caption1)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GridLayoutEngine.presets.chunked(2).forEach { rowPresets ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowPresets.forEach { preset ->
                        val selected = currentCols == preset.cols && currentRows == preset.rows
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .glassPressScale(0.96f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (selected) accent.copy(alpha = 0.28f)
                                    else Color.White.copy(alpha = 0.08f)
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent else Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { onSelectPreset(preset.cols, preset.rows) }
                                .testTag("grid_preset_${preset.cols}x${preset.rows}")
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(preset.title, color = Color.White, style = textStyles.headline)
                            Text(preset.subtitle, color = Color.White.copy(alpha = 0.72f), style = textStyles.caption2)
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .glassPressScale(0.97f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.12f))
                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                .clickable(onClick = onReflowPages)
                .testTag("reflow_home_pages_button")
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Fill Empty Spaces & Balance Pages (${currentCols}×${currentRows})",
                color = Color.White,
                style = textStyles.caption1
            )
        }
    }
}

@Composable
private fun PermissionHealthCard(grantedCount: Int, total: Int, onClick: () -> Unit) {
    val textStyles = LocalGlassTextStyles.current
    val (color, statusIcon) = when {
        grantedCount == total -> Color(0xFF30D158) to Icons.Rounded.CheckCircle
        grantedCount >= 2 -> Color(0xFFFF9F0A) to Icons.Rounded.Warning
        else -> Color(0xFFFF453A) to Icons.Rounded.Error
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(statusIcon, contentDescription = null, tint = color, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Permission Health ($grantedCount/$total)", color = Color.White, style = textStyles.headline)
            Text("Tap to grant Default Launcher, Overlay & Accessibility", color = Color.White.copy(alpha = 0.7f), style = textStyles.caption1)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White)
    }
}

@Composable
private fun PermissionsDetailPanel(
    viewModel: SettingsViewModel,
    onShowOemGuide: () -> Unit
) {
    val context = LocalContext.current
    val perm by viewModel.permissionState.collectAsStateWithLifecycle()
    val textStyles = LocalGlassTextStyles.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("System Permissions", color = Color.White, style = textStyles.title3)
        PermItemRow("Default Home Launcher", perm.isDefaultLauncher) {
            runCatching { context.startActivity(viewModel.permissionManager.buildDefaultLauncherIntent()) }
        }
        PermItemRow("Overlay (Control Center)", perm.hasOverlayPermission) {
            context.startActivity(viewModel.permissionManager.buildOverlayPermissionIntent())
        }
        PermItemRow("Accessibility Service", perm.isAccessibilityEnabled) {
            context.startActivity(viewModel.permissionManager.buildAccessibilityIntent())
        }
        PermItemRow("Notification Listener Mirror", perm.hasNotificationListener) {
            context.startActivity(viewModel.permissionManager.buildNotificationListenerIntent())
        }

        Button(onClick = onShowOemGuide, modifier = Modifier.fillMaxWidth()) {
            Text("OEM Battery / Autostart Guide")
        }

        Text("Test Accessibility Global Actions", color = Color.White, style = textStyles.headline)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { GlassAccessibilityService.triggerRecents() }, modifier = Modifier.weight(1f)) {
                Text("Recents")
            }
            Button(onClick = { GlassAccessibilityService.triggerScreenshot() }, modifier = Modifier.weight(1f)) {
                Text("Screenshot")
            }
            Button(onClick = { GlassAccessibilityService.triggerLockScreen() }, modifier = Modifier.weight(1f)) {
                Text("Lock")
            }
        }
    }
}

@Composable
private fun PermItemRow(title: String, granted: Boolean, onFix: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Color.White)
        if (granted) {
            Text("Active", color = Color(0xFF30D158))
        } else {
            TextButton(onClick = onFix) { Text("Fix") }
        }
    }
}

@Composable
private fun ThemesManagementPanel(
    themes: List<com.glassos.theme.GlassThemeItem>,
    newThemeName: String,
    onNameChange: (String) -> Unit,
    onSaveTheme: () -> Unit,
    onApplyTheme: (com.glassos.theme.GlassThemeItem) -> Unit,
    onDeleteTheme: (String) -> Unit,
    onExportTheme: () -> Unit,
    onImportTheme: () -> Unit,
    onShowQr: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    val snapshot = LocalThemeSnapshot.current
    val accent = snapshot.effectiveAccentColor()
    var guideStep by remember { mutableIntStateOf(0) }
    val guideSteps = remember {
        listOf(
            "Step 1 · Required File Format (.glasstheme or .json)" to
                "Custom themes use a .glasstheme ZIP archive containing 'theme.json' inside (or a standalone .json ThemePackage file).\n\nInside theme.json:\n• snapshot: glass blur, tint, fonts, dock & grid settings\n• iconOverridesJson: custom icon styles per package\n• wallpaperDataBase64: optional embedded wallpaper",
            "Step 2 · Creating or Preparing Your File" to
                "Tap 'Export' above to create a working MyTheme.glasstheme template file with theme.json already packaged inside.\n\nIf importing a theme downloaded from a friend or website, keep it as .glasstheme (ZIP with theme.json inside) or .json in your Downloads folder.",
            "Step 3 · Import & Apply Live" to
                "Tap 'Import Now' below to open the file picker, select your .glasstheme or .json file, and Silence iOS 18 will apply colors, blur, glass material, and icon overrides immediately with zero restart."
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Save & Share Themes", color = Color.White, style = textStyles.title3)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = newThemeName,
                onValueChange = onNameChange,
                placeholder = { Text("Theme name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = onSaveTheme) { Text("Save") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = onExportTheme, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Export")
            }
            Button(onClick = onImportTheme, modifier = Modifier.weight(1f).testTag("import_theme_button")) {
                Text("Import")
            }
            IconButton(onClick = onShowQr) {
                Icon(Icons.Rounded.QrCode2, contentDescription = "QR Share", tint = Color.White)
            }
        }

        // Interactive Custom Theme Import Step-by-Step Guide with Next button
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                .padding(14.dp)
                .testTag("theme_import_guide_card"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Custom Theme Import Guide", color = Color.White, style = textStyles.headline)
                Text("${guideStep + 1} / ${guideSteps.size}", color = Color.White.copy(alpha = 0.72f), style = textStyles.caption1)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                guideSteps.indices.forEach { idx ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (idx <= guideStep) accent else Color.White.copy(alpha = 0.22f))
                    )
                }
            }

            AnimatedContent(
                targetState = guideStep,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "theme_import_guide_step"
            ) { stepIdx ->
                val (stepTitle, stepBody) = guideSteps[stepIdx]
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stepTitle, color = Color.White, style = textStyles.subhead)
                    Text(stepBody, color = Color.White.copy(alpha = 0.84f), style = textStyles.caption1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (guideStep > 0) {
                    TextButton(
                        onClick = { guideStep-- },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Back", color = Color.White)
                    }
                }
                Button(
                    onClick = {
                        if (guideStep < guideSteps.lastIndex) {
                            guideStep++
                        } else {
                            onImportTheme()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_guide_next_button")
                ) {
                    Text(if (guideStep < guideSteps.lastIndex) "Next" else "Import Now")
                }
            }
        }

        Text("12 Built-In & Custom Presets", color = Color.White, style = textStyles.headline)
        themes.forEach { t ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(cornerRadius = GlassRadii.medium, tintLevel = GlassTintLevel.THIN)
                    .clickable { onApplyTheme(t) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    t.previewColors.take(3).forEach { hex ->
                        Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(Color(hex)))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(t.name, color = Color.White, style = textStyles.body, modifier = Modifier.weight(1f))
                if (!t.builtIn) {
                    IconButton(onClick = { onDeleteTheme(t.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete theme", tint = Color(0xFFFF453A))
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutAndPrivacyPanel(onVersionTap: () -> Unit) {
    val textStyles = LocalGlassTextStyles.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "Silence iOS 18 · Version 1.0.0",
            color = Color.White,
            style = textStyles.title3,
            modifier = Modifier.clickable(onClick = onVersionTap)
        )
        Text(
            "Developed by Silence",
            color = LocalThemeSnapshot.current.effectiveAccentColor(),
            style = textStyles.headline
        )
        Text("Tap version 7 times to open the hidden Developer FPS menu.", color = Color.White.copy(alpha = 0.6f), style = textStyles.caption1)
        Text(
            "Privacy Guarantee:\n• Zero analytics, zero ads, zero tracking.\n• All launcher layouts, themes, and API keys stay 100% on-device.\n• The Accessibility Service never reads passwords, text, or screen content.",
            color = Color.White.copy(alpha = 0.85f),
            style = textStyles.footnote
        )
    }
}

@Composable
private fun SettingRowRenderer(
    item: SettingItem,
    snapshot: ThemeSnapshot,
    onUpdate: ((ThemeSnapshot) -> ThemeSnapshot) -> Unit,
    onAction: (String) -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR)
            .padding(14.dp)
    ) {
        when (item) {
            is SettingItem.Toggle -> {
                val checked = item.getter(snapshot)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, color = Color.White, style = textStyles.headline)
                        if (item.subtitle.isNotBlank()) {
                            Text(item.subtitle, color = Color.White.copy(alpha = 0.65f), style = textStyles.caption1)
                        }
                    }
                    Switch(
                        checked = checked,
                        onCheckedChange = { v -> onUpdate { item.setter(it, v) } }
                    )
                }
            }

            is SettingItem.Slider -> {
                val cur = item.getter(snapshot)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(item.title, color = Color.White, style = textStyles.headline)
                    Text("${"%.2f".format(cur).trimEnd('0').trimEnd('.')}${item.unit}", color = snapshot.effectiveAccentColor(), style = textStyles.subhead)
                }
                if (item.subtitle.isNotBlank()) {
                    Text(item.subtitle, color = Color.White.copy(alpha = 0.65f), style = textStyles.caption1)
                }
                Slider(
                    value = cur.coerceIn(item.min, item.max),
                    onValueChange = { v ->
                        val snapped = if (item.step > 0f) {
                            kotlin.math.round(v / item.step) * item.step
                        } else v
                        onUpdate { item.setter(it, snapped) }
                    },
                    valueRange = item.min..item.max
                )
            }

            is SettingItem.Choice -> {
                val cur = item.getter(snapshot)
                Text(item.title, color = Color.White, style = textStyles.headline)
                if (item.subtitle.isNotBlank()) {
                    Text(item.subtitle, color = Color.White.copy(alpha = 0.65f), style = textStyles.caption1)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item.options.forEach { (value, label) ->
                        val active = cur == value
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) snapshot.effectiveAccentColor()
                                    else Color.White.copy(alpha = 0.14f)
                                )
                                .clickable { onUpdate { item.setter(it, value) } }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(label, color = Color.White, style = textStyles.caption1)
                        }
                    }
                }
            }

            is SettingItem.ColorPicker -> {
                val cur = item.getter(snapshot)
                Text(item.title, color = Color.White, style = textStyles.headline)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassSystemColors.AccentPresets.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable { onUpdate { item.setter(it, hex) } },
                            contentAlignment = Alignment.Center
                        ) {
                            if (cur == hex) {
                                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color.Black))
                            }
                        }
                    }
                }
            }

            is SettingItem.Action -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onAction(item.actionId) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, color = Color.White, style = textStyles.headline)
                        if (item.subtitle.isNotBlank()) {
                            Text(item.subtitle, color = Color.White.copy(alpha = 0.65f), style = textStyles.caption1)
                        }
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun AlternateAppIconDialog(
    currentAlias: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        "default" to "Liquid Orb (Default)",
        "clear" to "Clear Glass",
        "dark" to "Dark Glass",
        "tinted" to "Tinted Glass",
        "rainbow" to "Rainbow Glass",
        "mono" to "Monochrome"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Switch GlassOS App Icon") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Android may take a second to refresh the icon on your launcher.")
                options.forEach { (key, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(key) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(label)
                        if (currentAlias == key) Text("Active", color = Color(0xFF30D158))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ApiKeysDialog(
    viewModel: SettingsViewModel,
    onDismiss: () -> Unit
) {
    var unsplash by remember { mutableStateOf(viewModel.settingsStore.getApiKey("unsplash")) }
    var pexels by remember { mutableStateOf(viewModel.settingsStore.getApiKey("pexels")) }
    var pixabay by remember { mutableStateOf(viewModel.settingsStore.getApiKey("pixabay")) }
    var customUrl by remember { mutableStateOf(viewModel.settingsStore.getApiKey("custom_feed_url")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Optional Wallpaper API Keys") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Stored locally using EncryptedSharedPreferences. Never exported.")
                OutlinedTextField(value = unsplash, onValueChange = { unsplash = it }, label = { Text("Unsplash Access Key") }, singleLine = true)
                OutlinedTextField(value = pexels, onValueChange = { pexels = it }, label = { Text("Pexels API Key") }, singleLine = true)
                OutlinedTextField(value = pixabay, onValueChange = { pixabay = it }, label = { Text("Pixabay API Key") }, singleLine = true)
                OutlinedTextField(value = customUrl, onValueChange = { customUrl = it }, label = { Text("Custom JSON Feed URL") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                viewModel.settingsStore.setApiKey("unsplash", unsplash)
                viewModel.settingsStore.setApiKey("pexels", pexels)
                viewModel.settingsStore.setApiKey("pixabay", pixabay)
                viewModel.settingsStore.setApiKey("custom_feed_url", customUrl)
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
