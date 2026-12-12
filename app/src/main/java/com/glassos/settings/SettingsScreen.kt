package com.glassos.settings

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import com.glassos.launcher.GridLayoutEngine
import com.glassos.launcher.InstalledApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.glassos.access.GlassAccessibilityService
import com.glassos.data.IconOverrideEntity
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassSystemColors
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.IconStyle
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
    initialCategory: SettingsCategory? = null,
    onOpenVault: (() -> Unit)? = null,
    onOpenLockStudio: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val permState by viewModel.permissionState.collectAsStateWithLifecycle()
    val themes by viewModel.themes.collectAsStateWithLifecycle()
    val textStyles = LocalGlassTextStyles.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val iconOverrides by viewModel.iconOverrides.collectAsStateWithLifecycle()
    val appIconPreviews by viewModel.appIconPreviews.collectAsStateWithLifecycle()

    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var searchQuery by remember { mutableStateOf("") }
    var showAltIconDialog by remember { mutableStateOf(false) }
    var showApiKeysDialog by remember { mutableStateOf(false) }
    var showResetAllDialog by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }
    var showPasteJsonDialog by remember { mutableStateOf(false) }
    var editingAppForIcon by remember { mutableStateOf<InstalledApp?>(null) }
    var showOemGuide by remember { mutableStateOf(false) }
    var showDevMenu by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableIntStateOf(0) }
    var newThemeName by remember { mutableStateOf("") }

    var canWriteBrightness by remember { mutableStateOf(Settings.System.canWrite(context)) }

    LifecycleResumeEffect(Unit) {
        viewModel.permissionManager.refresh()
        canWriteBrightness = Settings.System.canWrite(context)
        onPauseOrDispose { }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = viewModel.importThemeUri(uri)
                val msg = if (res.isSuccess) {
                    "Imported & applied: ${res.getOrNull()?.name}"
                } else {
                    "Import failed: ${res.exceptionOrNull()?.message ?: "Invalid file"}"
                }
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    val iconPackZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = viewModel.importIconPackZip(uri)
                val msg = if (res.isSuccess) {
                    val cnt = res.getOrDefault(0)
                    if (cnt > 0) "Applied $cnt custom app icons from pack"
                    else "No matching app names/packages found in ZIP"
                } else {
                    "Icon pack import failed: ${res.exceptionOrNull()?.message ?: "Error"}"
                }
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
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
            // Simple, uncluttered Settings Root
            val accent = snapshot.effectiveAccentColor()
            val isDark = LocalIsDarkTheme.current
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Quick Essentials Card
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR, useLiveBlur = false)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Quick Controls",
                            color = Color.White.copy(alpha = 0.75f),
                            style = textStyles.caption1
                        )

                        // Dark Mode Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text("Dark Mode", color = Color.White, style = textStyles.headline)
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

                        // Dark Icons (iOS 18) vs Original Mobile Icons Row
                        val isDarkIcons = snapshot.iconStyle == IconStyle.IOS_DARK || snapshot.useBuiltInIosDarkPack
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Apps, contentDescription = null, tint = Color(0xFFBF5AF2), modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Dark Icons", color = Color.White, style = textStyles.headline)
                                    Text(
                                        if (isDarkIcons) "On · iOS 18 Dark icons" else "Off · Original mobile icons",
                                        color = Color.White.copy(alpha = 0.62f),
                                        style = textStyles.caption2
                                    )
                                }
                            }
                            Switch(
                                checked = isDarkIcons,
                                onCheckedChange = { enabled ->
                                    Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                    viewModel.applySettingUpdate {
                                        if (enabled) {
                                            it.copy(iconStyle = IconStyle.IOS_DARK, useBuiltInIosDarkPack = true)
                                        } else {
                                            it.copy(iconStyle = IconStyle.ORIGINAL, useBuiltInIosDarkPack = false)
                                        }
                                    }
                                    Toast.makeText(
                                        context,
                                        if (enabled) "Dark Icons enabled" else "Original mobile icons restored",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier.testTag("settings_quick_dark_icons_switch")
                            )
                        }

                        // Background Service Off/On Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    Icons.Rounded.PowerSettingsNew,
                                    contentDescription = null,
                                    tint = if (snapshot.backgroundOverlayEnabled) Color(0xFF30D158) else Color.White.copy(alpha = 0.65f),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Background Edge Service", color = Color.White, style = textStyles.headline)
                                    Text(
                                        if (snapshot.backgroundOverlayEnabled) "Active globally" else "Off · Saves battery",
                                        color = Color.White.copy(alpha = 0.62f),
                                        style = textStyles.caption2
                                    )
                                }
                            }
                            Switch(
                                checked = snapshot.backgroundOverlayEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.applySettingUpdate { it.copy(backgroundOverlayEnabled = enabled) }
                                    Toast.makeText(
                                        context,
                                        if (enabled) "Background edge overlay enabled" else "Stopped running in background",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                        }

                        // Home Grid Quick Presets Row
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Home Grid (${snapshot.gridColumns}×${snapshot.gridRows})", color = Color.White, style = textStyles.subhead)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(4 to 6, 4 to 8, 5 to 6, 5 to 8).forEach { (cols, rows) ->
                                    val active = snapshot.gridColumns == cols && snapshot.gridRows == rows
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .glassPressScale(0.95f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active) accent.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.08f))
                                            .border(
                                                width = if (active) 1.5.dp else 1.dp,
                                                color = if (active) accent else Color.White.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable {
                                                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                                viewModel.applyGridPreset(cols, rows)
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("${cols}×${rows}", color = Color.White, style = textStyles.caption1)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassPressScale(0.96f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.22f))
                                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                    .clickable {
                                        Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                        viewModel.organizeAppsIntoSmartFolders()
                                        Toast.makeText(
                                            context,
                                            "Home apps organized into Smart Folders",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    .testTag("settings_quick_smart_folders_btn")
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Smart Auto-Folders", color = Color.White, style = textStyles.caption1)
                            }
                        }

                        // Action chips if Default Launcher or System Brightness permission is missing
                        if (!permState.isDefaultLauncher || !canWriteBrightness) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!permState.isDefaultLauncher) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .glassPressScale(0.96f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(accent.copy(alpha = 0.25f))
                                            .clickable {
                                                runCatching {
                                                    context.startActivity(viewModel.permissionManager.buildDefaultLauncherIntent())
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Rounded.Home, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Set Default Home", color = Color.White, style = textStyles.caption1, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                if (!canWriteBrightness) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .glassPressScale(0.96f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0x44FFD60A))
                                            .clickable {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(
                                                            Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                                            Uri.parse("package:${context.packageName}")
                                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Rounded.Brightness6, contentDescription = null, tint = Color(0xFFFFD60A), modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Brightness Access", color = Color.White, style = textStyles.caption1, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }

                // Core Feature Shortcuts (Vault, Lock Studio, Custom Icons)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onOpenLockStudio != null) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .glassPressScale(0.96f)
                                    .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR, useLiveBlur = false)
                                    .clickable(onClick = onOpenLockStudio)
                                    .testTag("settings_open_lock_studio_card")
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.LockClock, contentDescription = null, tint = Color(0xFF64D2FF), modifier = Modifier.size(22.dp))
                                Text("Lock Studio", color = Color.White, style = textStyles.headline, maxLines = 1)
                                Text("Clock & style", color = Color.White.copy(alpha = 0.65f), style = textStyles.caption2, maxLines = 1)
                            }
                        }
                        if (onOpenVault != null) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .glassPressScale(0.96f)
                                    .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR, useLiveBlur = false)
                                    .clickable(onClick = onOpenVault)
                                    .testTag("settings_open_vault_card")
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                                Text("Vault", color = Color.White, style = textStyles.headline, maxLines = 1)
                                Text("Locker & Hider", color = Color.White.copy(alpha = 0.65f), style = textStyles.caption2, maxLines = 1)
                            }
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .glassPressScale(0.96f)
                                .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR, useLiveBlur = false)
                                .clickable { selectedCategory = SettingsCategory.ICONS }
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Apps, contentDescription = null, tint = Color(0xFFBF5AF2), modifier = Modifier.size(22.dp))
                            Text("App Icons", color = Color.White, style = textStyles.headline, maxLines = 1)
                            Text("Custom PNG/ZIP", color = Color.White.copy(alpha = 0.65f), style = textStyles.caption2, maxLines = 1)
                        }
                    }
                }

                // Compact 2-column All Categories Grid
                item {
                    Text(
                        "Customize More",
                        color = Color.White.copy(alpha = 0.72f),
                        style = textStyles.caption1,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                val pairs = SettingsCategory.entries.chunked(2)
                items(pairs, key = { pair -> pair.joinToString("_") { it.name } }) { rowCats ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowCats.forEach { cat ->
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .glassPressScale(0.97f)
                                    .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR, useLiveBlur = false)
                                    .clickable { selectedCategory = cat }
                                    .testTag("settings_cat_${cat.name.lowercase()}")
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(cat.iconHex)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(cat.title.take(1), color = Color.White, style = textStyles.subhead)
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (cat == SettingsCategory.PERMISSIONS) "Permissions (${permState.grantedCount}/5)" else cat.title,
                                    color = Color.White,
                                    style = textStyles.subhead,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (rowCats.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                item { Spacer(Modifier.height(92.dp)) }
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
                            },
                            onOrganizeSmartFolders = {
                                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                viewModel.organizeAppsIntoSmartFolders()
                                Toast.makeText(
                                    context,
                                    "Apps organized into Smart Liquid Glass Folders",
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

                if (selectedCategory == SettingsCategory.ICONS) {
                    item {
                        CustomizeAppIconsPanel(
                            apps = installedApps,
                            iconPreviews = appIconPreviews,
                            overrides = iconOverrides,
                            accent = snapshot.effectiveAccentColor(),
                            onSelectApp = { app -> editingAppForIcon = app },
                            onImportIconPackZip = {
                                iconPackZipLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                            }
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
                            onExportJsonTheme = {
                                scope.launch {
                                    val shareIntent = viewModel.exportThemeJsonFile(newThemeName.ifBlank { "glassos_theme" })
                                    context.startActivity(Intent.createChooser(shareIntent, "Export .json theme"))
                                }
                            },
                            onImportTheme = {
                                importLauncher.launch(
                                    arrayOf(
                                        "application/json",
                                        "text/plain",
                                        "application/zip",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
                            },
                            onPasteJsonTheme = { showPasteJsonDialog = true },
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
                                "import_theme" -> importLauncher.launch(
                                    arrayOf(
                                        "application/json",
                                        "text/plain",
                                        "application/zip",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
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

    if (showPasteJsonDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPasteJsonDialog = false },
            title = { Text("Paste Theme JSON") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste any .json theme file contents (ThemePackage, ThemeSnapshot, or partial settings with hex colors).",
                        style = textStyles.caption1
                    )
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        placeholder = { Text("{\"name\": \"My Theme\", \"snapshot\": { ... }}") },
                        minLines = 5,
                        maxLines = 9,
                        modifier = Modifier.fillMaxWidth().testTag("paste_theme_json_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val res = viewModel.importThemeJsonText(jsonInput)
                            if (res.isSuccess) {
                                Toast.makeText(
                                    context,
                                    "Applied JSON theme: ${res.getOrNull()?.name}",
                                    Toast.LENGTH_SHORT
                                ).show()
                                showPasteJsonDialog = false
                            } else {
                                Toast.makeText(
                                    context,
                                    "Invalid JSON: ${res.exceptionOrNull()?.message ?: "Check format"}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                ) { Text("Import & Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showPasteJsonDialog = false }) { Text("Cancel") }
            }
        )
    }

    val activeAppForIcon = editingAppForIcon
    if (activeAppForIcon != null) {
        CustomizeAppIconDialog(
            app = activeAppForIcon,
            currentBitmap = appIconPreviews["${activeAppForIcon.packageName}/${activeAppForIcon.className}"],
            existingOverride = iconOverrides[activeAppForIcon.packageName],
            onSave = { styleOverride, uri, reset ->
                scope.launch {
                    val res = viewModel.saveCustomAppIcon(activeAppForIcon, styleOverride, uri, reset)
                    val msg = when {
                        res.isFailure -> "Failed: ${res.exceptionOrNull()?.message ?: "Invalid image"}"
                        reset -> "Reset ${activeAppForIcon.label} icon"
                        else -> "Updated icon for ${activeAppForIcon.label}"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    if (res.isSuccess) editingAppForIcon = null
                }
            },
            onDismiss = { editingAppForIcon = null }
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
    onReflowPages: () -> Unit,
    onOrganizeSmartFolders: () -> Unit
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .glassPressScale(0.97f)
                .clip(RoundedCornerShape(14.dp))
                .background(accent.copy(alpha = 0.24f))
                .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                .clickable(onClick = onOrganizeSmartFolders)
                .testTag("smart_auto_folders_button")
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Smart Auto-Folders (Group Apps by Category)",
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
    onExportJsonTheme: () -> Unit,
    onImportTheme: () -> Unit,
    onPasteJsonTheme: () -> Unit,
    onShowQr: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    val snapshot = LocalThemeSnapshot.current
    val accent = snapshot.effectiveAccentColor()
    var guideStep by remember { mutableIntStateOf(0) }
    val guideSteps = remember {
        listOf(
            "Step 1 · Required File Format (.json or .glasstheme)" to
                "Custom themes support standalone .json files OR .glasstheme ZIP archives (containing theme.json + optional wallpaper/icons).\n\nBoth full ThemePackage JSON and simplified JSON with accentColor, blurRadiusDp, glassPreset, iconStyle, gridColumns, gridRows apply immediately.",
            "Step 2 · Creating, Exporting, or Pasting JSON" to
                "Tap 'Export .json' or 'Export .glasstheme' above to generate a working template file.\n\nIf your file manager restricts .json selection, tap 'Paste JSON' to paste any theme JSON directly!",
            "Step 3 · Import & Apply Live" to
                "Tap 'Import File' (or 'Import Now' below), pick your .json or .glasstheme file, and Silence iOS 18 applies colors, blur, icons, wallpaper, and adds it to your Saved Themes immediately."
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
            Button(onClick = onImportTheme, modifier = Modifier.weight(1f).testTag("import_theme_button")) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Import File")
            }
            OutlinedButton(onClick = onPasteJsonTheme, modifier = Modifier.weight(1f).testTag("paste_json_theme_button")) {
                Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Paste JSON")
            }
            IconButton(onClick = onShowQr) {
                Icon(Icons.Rounded.QrCode2, contentDescription = "QR Share", tint = Color.White)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onExportTheme, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Export .glasstheme")
            }
            OutlinedButton(onClick = onExportJsonTheme, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Export .json")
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

        Text("Built-In & Imported Themes", color = Color.White, style = textStyles.headline)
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
private fun CustomizeAppIconsPanel(
    apps: List<InstalledApp>,
    iconPreviews: Map<String, Bitmap>,
    overrides: Map<String, IconOverrideEntity>,
    accent: Color,
    onSelectApp: (InstalledApp) -> Unit,
    onImportIconPackZip: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    var appFilter by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(false) }

    val filtered = remember(apps, appFilter) {
        if (appFilter.isBlank()) apps
        else apps.filter {
            it.label.contains(appFilter, ignoreCase = true) ||
                it.packageName.contains(appFilter, ignoreCase = true)
        }
    }
    val visibleApps = remember(filtered, showAll) {
        if (showAll || appFilter.isNotBlank()) filtered else filtered.take(16)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
            .padding(16.dp)
            .testTag("customize_app_icons_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Customize App Icons", color = Color.White, style = textStyles.title3)
                Text(
                    "Tap any app to import an icon file (PNG/JPG/WebP) or change style",
                    color = Color.White.copy(alpha = 0.72f),
                    style = textStyles.caption1
                )
            }
            OutlinedButton(onClick = onImportIconPackZip) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("ZIP Pack")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.10f))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (appFilter.isEmpty()) {
                    Text("Search installed apps…", color = Color.White.copy(alpha = 0.55f), style = textStyles.caption1)
                }
                BasicTextField(
                    value = appFilter,
                    onValueChange = { appFilter = it },
                    singleLine = true,
                    textStyle = textStyles.caption1.copy(color = Color.White),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (visibleApps.isEmpty()) {
            Text("No apps found", color = Color.White.copy(alpha = 0.7f), style = textStyles.caption1)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                visibleApps.chunked(4).forEach { rowApps ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (i in 0 until 4) {
                            val app = rowApps.getOrNull(i)
                            if (app == null) {
                                Spacer(Modifier.weight(1f))
                            } else {
                                val bmp = iconPreviews["${app.packageName}/${app.className}"]
                                val imgBmp = remember(bmp) { bmp?.asImageBitmap() }
                                val hasOverride = overrides.containsKey(app.packageName)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .glassPressScale(0.95f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (hasOverride) accent.copy(alpha = 0.18f)
                                            else Color.White.copy(alpha = 0.06f)
                                        )
                                        .border(
                                            width = if (hasOverride) 1.dp else 0.5.dp,
                                            color = if (hasOverride) accent else Color.White.copy(alpha = 0.12f),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable { onSelectApp(app) }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (imgBmp != null) {
                                        Image(
                                            bitmap = imgBmp,
                                            contentDescription = app.label,
                                            modifier = Modifier.size(46.dp)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0xFF1A1B22)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(app.label.take(1).uppercase(), color = Color.White, style = textStyles.headline)
                                        }
                                    }
                                    Text(
                                        text = app.label,
                                        color = Color.White,
                                        style = textStyles.caption2,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                    if (hasOverride) {
                                        Text(
                                            text = "Custom",
                                            color = accent,
                                            style = textStyles.caption2,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (filtered.size > 16 && appFilter.isBlank()) {
                TextButton(
                    onClick = { showAll = !showAll },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        if (showAll) "Show Fewer Apps" else "Show All ${filtered.size} Apps",
                        color = accent
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomizeAppIconDialog(
    app: InstalledApp,
    currentBitmap: Bitmap?,
    existingOverride: IconOverrideEntity?,
    onSave: (styleOverride: IconStyle?, customUri: Uri?, reset: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    val initialStyle = remember(app.packageName, existingOverride) {
        existingOverride?.style?.takeIf { it.isNotBlank() }?.let { s ->
            runCatching { IconStyle.valueOf(s) }.getOrNull()
        }
    }
    var selectedStyle by remember(app.packageName) { mutableStateOf(initialStyle) }
    var pickedUri by remember(app.packageName) { mutableStateOf<Uri?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pickedUri = uri
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customize Icon · ${app.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val curImg = remember(currentBitmap) { currentBitmap?.asImageBitmap() }
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1A1B22)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (pickedUri != null) {
                            AsyncImage(
                                model = pickedUri,
                                contentDescription = "Selected icon",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (curImg != null) {
                            Image(
                                bitmap = curImg,
                                contentDescription = app.label,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(app.label.take(1).uppercase(), color = Color.White, style = textStyles.title2)
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { filePicker.launch(arrayOf("image/*", "*/*")) },
                            modifier = Modifier.fillMaxWidth().testTag("settings_import_icon_file_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (pickedUri != null) "File Selected" else "Import Icon File")
                        }
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Choose Photo")
                        }
                    }
                }

                Text("Icon Style Override", style = textStyles.caption1)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val choices: List<Pair<IconStyle?, String>> = listOf(
                        null to "Theme Default",
                        IconStyle.ORIGINAL to "Original",
                        IconStyle.IOS_DARK to "iOS Dark",
                        IconStyle.LIQUID_GLASS to "Liquid Glass",
                        IconStyle.FROSTED_TILE to "Frosted",
                        IconStyle.TINTED_MONO to "Mono"
                    )
                    choices.forEach { (st, title) ->
                        val active = selectedStyle == st
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color(0xFF0A84FF) else Color.Black.copy(alpha = 0.14f))
                                .clickable { selectedStyle = st }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(title, color = if (active) Color.White else Color.Unspecified, style = textStyles.caption2)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selectedStyle, pickedUri, false) }) {
                Text("Save & Apply")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onSave(null, null, true) }) {
                    Text("Reset", color = Color(0xFFFF453A))
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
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
