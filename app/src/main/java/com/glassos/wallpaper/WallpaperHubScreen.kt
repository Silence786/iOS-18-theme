package com.glassos.wallpaper

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.glassos.data.SettingsStore
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WallpaperHubScreen(
    repository: WallpaperRepository,
    applier: WallpaperApplier,
    settingsStore: SettingsStore
) {
    val context = LocalContext.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 Gallery, 1 Web Browser, 2 Favorites
    var selectedSource by remember { mutableStateOf(WallpaperSourceType.CURATED) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var onlineItems by remember { mutableStateOf(repository.curatedWallpapers) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var previewItem by remember { mutableStateOf<WallpaperItem?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var apiKeyInput by remember { mutableStateOf("") }

    val favorites by repository.favorites.collectAsStateWithLifecycle(initialValue = emptyList())
    val favIds = remember(favorites) { favorites.map { it.id }.toSet() }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val stream = context.contentResolver.openInputStream(uri)
                val bmp = stream?.use { android.graphics.BitmapFactory.decodeStream(it) }
                if (bmp != null) {
                    previewBitmap = bmp
                    previewItem = WallpaperItem(
                        id = "local_${System.currentTimeMillis()}",
                        title = "Picked Photo",
                        category = "Local",
                        source = "Photo Picker",
                        author = "Device"
                    )
                }
            }
        }
    }

    LaunchedEffect(selectedSource, searchQuery, selectedCategory) {
        delay(300)
        isLoading = true
        errorMessage = null
        val q = if (selectedCategory != "All" && searchQuery.isBlank()) selectedCategory else searchQuery
        val res = repository.searchOnline(selectedSource, q)
        isLoading = false
        res.onSuccess { list -> onlineItems = list }
            .onFailure { err ->
                errorMessage = err.message
                if (selectedSource == WallpaperSourceType.CURATED) {
                    onlineItems = repository.curatedWallpapers
                } else {
                    onlineItems = emptyList()
                }
            }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Wallpaper Hub", color = Color.White, style = textStyles.largeTitle)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Pick local photo", tint = Color.White)
                    }
                    IconButton(
                        onClick = {
                            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                                putExtra(
                                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                                    ComponentName(context, GlassLiveWallpaperService::class.java)
                                )
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Set Live Wallpaper", tint = snapshot.effectiveAccentColor())
                    }
                }
            }

            // Segmented Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.THIN)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Gallery", "Web Browser", "Favorites").forEachIndexed { idx, label ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                            .background(
                                if (selectedTab == idx) snapshot.effectiveAccentColor().copy(alpha = 0.85f)
                                else Color.Transparent
                            )
                            .clickable { selectedTab = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = Color.White, style = textStyles.footnote)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            when (selectedTab) {
                1 -> {
                    BrowserWallpaperPicker(
                        onPreviewImageUrl = { url ->
                            scope.launch {
                                val bmp = repository.downloadImageBitmap(url).getOrNull()
                                if (bmp != null) {
                                    previewBitmap = bmp
                                    previewItem = WallpaperItem(
                                        id = "web_${url.hashCode()}",
                                        title = "Web Wallpaper",
                                        category = "Web",
                                        source = "WebBrowser",
                                        author = "Website",
                                        fullUrl = url
                                    )
                                }
                            }
                        },
                        onDownloadImageUrl = { url ->
                            scope.launch {
                                val bmp = repository.downloadImageBitmap(url).getOrNull()
                                if (bmp != null) {
                                    applier.saveToGallery(bmp, "web_wall")
                                    Toast.makeText(context, "Saved to Pictures/GlassOS", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onApplyImageUrl = { url ->
                            scope.launch {
                                val bmp = repository.downloadImageBitmap(url).getOrNull()
                                if (bmp != null) {
                                    applier.applyBitmap(bmp, WallpaperTarget.BOTH)
                                    Toast.makeText(context, "Wallpaper applied!", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }

                2 -> {
                    if (favorites.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Tap the heart on any wallpaper to save it here.", color = Color.White.copy(alpha = 0.65f), style = textStyles.body)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 100.dp)
                        ) {
                            items(favorites, key = { it.id }) { entity ->
                                val item = WallpaperItem(
                                    id = entity.id,
                                    title = entity.title,
                                    category = "Favorite",
                                    source = entity.source,
                                    author = entity.author,
                                    thumbUrl = entity.thumbUrl,
                                    fullUrl = entity.fullUrl,
                                    isProcedural = entity.source == "Curated"
                                )
                                WallpaperGridCard(
                                    item = item,
                                    isFavorite = true,
                                    repository = repository,
                                    onClick = { previewItem = item },
                                    onToggleFavorite = { scope.launch { repository.toggleFavorite(item) } }
                                )
                            }
                        }
                    }
                }

                else -> {
                    // Source Chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WallpaperSourceType.entries.forEach { src ->
                            val active = selectedSource == src
                            Box(
                                modifier = Modifier
                                    .liquidGlass(
                                        cornerRadius = GlassRadii.large,
                                        tintLevel = if (active) GlassTintLevel.THICK else GlassTintLevel.ULTRA_THIN,
                                        accentTint = if (active) snapshot.effectiveAccentColor() else null
                                    )
                                    .clickable { selectedSource = src }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(src.label, color = Color.White, style = textStyles.caption1)
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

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
                                Text("Search wallpapers…", color = Color.White.copy(alpha = 0.55f), style = textStyles.subhead)
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = textStyles.subhead.copy(color = Color.White),
                                cursorBrush = SolidColor(Color.White),
                                modifier = Modifier.fillMaxWidth().testTag("wallpaper_search_input")
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Category chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("All", "Abstract", "Nature", "Dark", "Minimal", "Space", "Gradients").forEach { cat ->
                            val active = selectedCategory == cat
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f))
                                    .clickable { selectedCategory = cat }
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(cat, color = Color.White, style = textStyles.caption1)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    if (errorMessage != null) {
                        val keyTarget = when (selectedSource) {
                            WallpaperSourceType.UNSPLASH -> "unsplash"
                            WallpaperSourceType.PEXELS -> "pexels"
                            WallpaperSourceType.PIXABAY -> "pixabay"
                            WallpaperSourceType.CUSTOM_FEED -> "custom_feed_url"
                            else -> null
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(errorMessage ?: "", color = Color.White, style = textStyles.subhead)
                            if (keyTarget != null) {
                                Text(
                                    "Optional: paste your free API key or JSON feed URL below (stored encrypted locally). Or switch back to Curated / Wallhaven.",
                                    color = Color.White.copy(alpha = 0.72f),
                                    style = textStyles.caption1
                                )
                                BasicTextField(
                                    value = apiKeyInput,
                                    onValueChange = { apiKeyInput = it },
                                    singleLine = true,
                                    textStyle = textStyles.footnote.copy(color = Color.White),
                                    cursorBrush = SolidColor(Color.White),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.Black.copy(alpha = 0.35f), androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                                        .padding(10.dp)
                                )
                                Button(onClick = {
                                    settingsStore.setApiKey(keyTarget, apiKeyInput)
                                    errorMessage = null
                                    val reloadQuery = searchQuery
                                    searchQuery = "$reloadQuery "
                                    searchQuery = reloadQuery
                                }) {
                                    Text("Save Key & Retry")
                                }
                            }
                        }
                    } else if (isLoading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = snapshot.effectiveAccentColor())
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 100.dp)
                        ) {
                            items(onlineItems, key = { it.id }) { item ->
                                WallpaperGridCard(
                                    item = item,
                                    isFavorite = favIds.contains(item.id),
                                    repository = repository,
                                    onClick = { previewItem = item },
                                    onToggleFavorite = { scope.launch { repository.toggleFavorite(item) } }
                                )
                            }
                        }
                    }
                }
            }
        }

        val itemToPreview = previewItem
        AnimatedVisibility(
            visible = itemToPreview != null,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.92f, animationSpec = tween(220)),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.94f, animationSpec = tween(150))
        ) {
            if (itemToPreview != null) {
                WallpaperPreviewEditorDialog(
                    item = itemToPreview,
                    preloadedBitmap = previewBitmap,
                    repository = repository,
                    applier = applier,
                    settingsStore = settingsStore,
                    onDismiss = {
                        previewItem = null
                        previewBitmap = null
                    }
                )
            }
        }
    }
}

@Composable
private fun WallpaperGridCard(
    item: WallpaperItem,
    isFavorite: Boolean,
    repository: WallpaperRepository,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.62f)
            .glassPressScale(0.96f)
            .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.THIN, useLiveBlur = false)
            .clickable(onClick = onClick)
    ) {
        when {
            item.drawableResId != 0 -> {
                Image(
                    painter = painterResource(id = item.drawableResId),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            item.isProcedural -> {
                val cols = item.paletteColors.map { Color(it) }.ifEmpty { listOf(Color(0xFF060B1A), Color(0xFF0A84FF)) }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(brush = Brush.linearGradient(cols))
                    val w = size.width
                    val h = size.height
                    for (layer in 0 until 3) {
                        val c1 = cols[layer % cols.size]
                        val c2 = cols[(layer + 1) % cols.size]
                        val yBase = h * (0.28f + layer * 0.22f)
                        val amp = h * 0.10f
                        val p = Path().apply {
                            moveTo(0f, h)
                            lineTo(0f, yBase)
                            cubicTo(w * 0.3f, yBase - amp, w * 0.7f, yBase + amp, w, yBase - amp * 0.3f)
                            lineTo(w, h)
                            close()
                        }
                        drawPath(p, brush = Brush.linearGradient(listOf(c1.copy(alpha = 0.85f), c2.copy(alpha = 0.95f))))
                        val edge = Path().apply {
                            moveTo(0f, yBase)
                            cubicTo(w * 0.3f, yBase - amp, w * 0.7f, yBase + amp, w, yBase - amp * 0.3f)
                        }
                        drawPath(edge, color = Color.White.copy(alpha = 0.45f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f))
                    }
                }
            }
            else -> {
                AsyncImage(
                    model = item.thumbUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (isFavorite) Color(0xFFFF375F) else Color.White
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.42f))
                .padding(8.dp)
        ) {
            Text(item.title, color = Color.White, style = textStyles.caption1, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.author, color = Color.White.copy(alpha = 0.7f), style = textStyles.caption2, maxLines = 1)
        }
    }
}

@Composable
private fun WallpaperPreviewEditorDialog(
    item: WallpaperItem,
    preloadedBitmap: Bitmap?,
    repository: WallpaperRepository,
    applier: WallpaperApplier,
    settingsStore: SettingsStore,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val textStyles = LocalGlassTextStyles.current
    val scope = rememberCoroutineScope()

    var blurVal by remember { mutableFloatStateOf(0f) }
    var dimVal by remember { mutableFloatStateOf(0f) }
    var satVal by remember { mutableFloatStateOf(1f) }
    var workingBmp by remember { mutableStateOf(preloadedBitmap) }
    var compatBlurredPreview by remember { mutableStateOf<Bitmap?>(null) }
    var isApplying by remember { mutableStateOf(false) }

    LaunchedEffect(item.id) {
        if (workingBmp == null) {
            workingBmp = if (item.isProcedural || item.drawableResId != 0) {
                repository.renderProceduralBitmap(item)
            } else {
                repository.downloadImageBitmap(item.fullUrl).getOrNull()
            }
        }
    }

    // Fallback CPU live blur preview for Android 7-11 (API < 31)
    LaunchedEffect(workingBmp, blurVal) {
        val src = workingBmp
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && src != null && blurVal > 0.5f) {
            kotlinx.coroutines.delay(50)
            compatBlurredPreview = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                com.glassos.glass.GlassFallback.fastBlur(src, blurVal.toInt().coerceAtLeast(1), downsample = 3)
            }
        } else {
            compatBlurredPreview = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.88f))
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(item.title, color = Color.White, style = textStyles.headline)
                    Text("${item.source} · ${item.author}", color = Color.White.copy(alpha = 0.7f), style = textStyles.caption1)
                }
                Row {
                    IconButton(onClick = {
                        val bmp = workingBmp ?: return@IconButton
                        scope.launch {
                            applier.saveToGallery(bmp, item.title)
                            Toast.makeText(context, "Saved to Pictures/GlassOS", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Rounded.Download, contentDescription = "Save", tint = Color.White)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = Color.White)
                    }
                }
            }

            // Device Frame Preview with live Blur + Dim + Saturation
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .aspectRatio(0.48f)
                        .fillMaxSize()
                        .liquidGlass(cornerRadius = 32.dp, tintLevel = GlassTintLevel.ULTRA_THIN, useLiveBlur = false)
                ) {
                    val bmp = workingBmp
                    if (bmp != null) {
                        val displayBmp = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && compatBlurredPreview != null && blurVal > 0.5f) {
                            compatBlurredPreview!!
                        } else {
                            bmp
                        }
                        val imgBitmap = remember(displayBmp) { displayBmp.asImageBitmap() }
                        val satFilter = remember(satVal) {
                            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(satVal) })
                        }
                        val previewBlurDp = (blurVal * 0.65f).dp
                        Image(
                            bitmap = imgBitmap,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            colorFilter = satFilter,
                            modifier = Modifier
                                .fillMaxSize()
                                .let { mod ->
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurVal > 0.5f) {
                                        mod.blur(previewBlurDp)
                                    } else mod
                                }
                        )
                    } else {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    if (dimVal > 0.01f) {
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = dimVal * 0.85f)))
                    }
                    // Mock Lock Clock + Dock overlay
                    Column(
                        modifier = Modifier.fillMaxSize().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("09:41", color = Color.White, style = textStyles.largeTitle)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .liquidGlass(cornerRadius = 18.dp, tintLevel = GlassTintLevel.THIN, useLiveBlur = false)
                        )
                    }
                }
            }

            // Editor Sliders
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Blur: ${blurVal.toInt()}  ·  Dim: ${(dimVal * 100).toInt()}%  ·  Sat: ${"%.1f".format(satVal)}", color = Color.White, style = textStyles.caption1)
                Slider(value = blurVal, onValueChange = { blurVal = it }, valueRange = 0f..50f)
                Slider(value = dimVal, onValueChange = { dimVal = it }, valueRange = 0f..0.7f)
                Slider(value = satVal, onValueChange = { satVal = it }, valueRange = 0.5f..1.8f)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Home" to WallpaperTarget.HOME,
                        "Lock" to WallpaperTarget.LOCK,
                        "Both" to WallpaperTarget.BOTH
                    ).forEach { (label, target) ->
                        OutlinedButton(
                            onClick = {
                                val bmp = workingBmp ?: return@OutlinedButton
                                isApplying = true
                                scope.launch {
                                    val res = applier.applyBitmap(
                                        bmp,
                                        target,
                                        WallpaperEditParams(
                                            blurRadius = blurVal.toInt(),
                                            dimAlpha = dimVal,
                                            saturation = satVal
                                        )
                                    )
                                    isApplying = false
                                    if (res.isSuccess) {
                                        settingsStore.update { it.copy(activeWallpaperId = item.id) }
                                        repository.recordApplied(item)
                                        Toast.makeText(context, "Applied to $label", Toast.LENGTH_SHORT).show()
                                        onDismiss()
                                    } else {
                                        Toast.makeText(context, res.exceptionOrNull()?.message ?: "Apply failed", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            enabled = !isApplying && workingBmp != null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(label)
                        }
                    }
                }
            }
        }
    }
}
