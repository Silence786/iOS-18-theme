package com.glassos.launcher

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import com.glassos.util.Haptics
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppLibraryScreen(
    installedApps: List<InstalledApp>,
    hiddenPackages: Set<String>,
    lockedPackages: Set<String>,
    iconBitmaps: Map<String, Bitmap>,
    onLaunchApp: (InstalledApp) -> Unit,
    onAddToHome: ((InstalledApp) -> Unit)? = null
) {
    val context = LocalContext.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<AppCategory?>(null) }

    val visibleApps = remember(installedApps, hiddenPackages) {
        installedApps.filterNot { hiddenPackages.contains(it.packageName) }
    }

    val categorized = remember(visibleApps) {
        val grouped = visibleApps.groupBy { it.category }.toMutableMap()
        grouped[AppCategory.SUGGESTIONS] = visibleApps.take(4)
        grouped[AppCategory.RECENTS] = visibleApps.takeLast(4).reversed()
        grouped
    }

    val showAlphabeticalList = searchQuery.isNotBlank() || selectedCategory != null
    val listApps = remember(visibleApps, searchQuery, selectedCategory) {
        val base = selectedCategory?.let { categorized[it] ?: emptyList() } ?: visibleApps
        if (searchQuery.isBlank()) base
        else base.filter {
            it.label.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    val listState = rememberLazyListState()
    val alphabet = remember { ('A'..'Z').toList() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))

        // Glass Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.THIN)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectedCategory != null) {
                IconButton(
                    onClick = { selectedCategory = null },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to categories", tint = Color.White)
                }
            } else {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.8f))
            }
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = selectedCategory?.title ?: stringResource(R.string.app_library_title),
                        color = Color.White.copy(alpha = 0.65f),
                        style = textStyles.body
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = textStyles.body.copy(color = Color.White),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_library_search_input")
                )
            }
            if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = Color.White)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (!showAlphabeticalList) {
            val orderedCategories = listOf(
                AppCategory.SUGGESTIONS,
                AppCategory.RECENTS,
                AppCategory.SOCIAL,
                AppCategory.PRODUCTIVITY,
                AppCategory.ENTERTAINMENT,
                AppCategory.GAMES,
                AppCategory.PHOTO_VIDEO,
                AppCategory.FINANCE,
                AppCategory.UTILITIES,
                AppCategory.TRAVEL,
                AppCategory.OTHER
            ).filter { (categorized[it]?.isNotEmpty() == true) }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                items(orderedCategories, key = { it.name }) { cat ->
                    val appsInCat = categorized[cat] ?: emptyList()
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(164.dp)
                                .glassPressScale(0.95f)
                                .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
                                .clickable { selectedCategory = cat }
                                .padding(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                for (row in 0..1) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        for (col in 0..1) {
                                            val idx = row * 2 + col
                                            val app = appsInCat.getOrNull(idx)
                                            if (app != null) {
                                                val bmp = iconBitmaps["${app.packageName}/${app.className}"]
                                                val imgBmp = remember(bmp) { bmp?.asImageBitmap() }
                                                Box(
                                                    modifier = Modifier
                                                        .size(58.dp)
                                                        .glassPressScale()
                                                        .combinedClickable(
                                                            onClick = {
                                                                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                                                onLaunchApp(app)
                                                            },
                                                            onLongClick = {
                                                                if (onAddToHome != null) {
                                                                    Haptics.perform(view, Haptics.Type.LONG_PRESS, snapshot.hapticStrength)
                                                                    onAddToHome(app)
                                                                    Toast.makeText(context, "Added ${app.label} to Home Screen", Toast.LENGTH_SHORT).show()
                                                                }
                                                            }
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (imgBmp != null) {
                                                        Image(
                                                            bitmap = imgBmp,
                                                            contentDescription = app.label,
                                                            modifier = Modifier.size(54.dp)
                                                        )
                                                    } else {
                                                        Text(
                                                            text = app.label.take(1).uppercase(),
                                                            color = Color.White,
                                                            style = textStyles.headline
                                                        )
                                                    }
                                                }
                                            } else {
                                                Spacer(Modifier.size(58.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${cat.title} (${appsInCat.size})",
                            color = Color.White,
                            style = textStyles.footnote,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(listApps, key = { "${it.packageName}/${it.className}" }) { app ->
                        val bmp = iconBitmaps["${app.packageName}/${app.className}"]
                        val imgBmp = remember(bmp) { bmp?.asImageBitmap() }
                        val isLocked = lockedPackages.contains(app.packageName)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glassPressScale(0.96f)
                                .liquidGlass(cornerRadius = GlassRadii.medium, tintLevel = GlassTintLevel.THIN)
                                .combinedClickable(
                                    onClick = {
                                        Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                        onLaunchApp(app)
                                    },
                                    onLongClick = {
                                        if (onAddToHome != null) {
                                            Haptics.perform(view, Haptics.Type.LONG_PRESS, snapshot.hapticStrength)
                                            onAddToHome(app)
                                            Toast.makeText(context, "Added ${app.label} to Home Screen", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (imgBmp != null) {
                                Image(
                                    bitmap = imgBmp,
                                    contentDescription = app.label,
                                    modifier = Modifier.size(44.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1E1F26)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(app.label.take(1).uppercase(), color = Color.White, style = textStyles.headline)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = app.label,
                                color = Color.White,
                                style = textStyles.body,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isLocked) {
                                Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = Color.White.copy(alpha = 0.7f))
                            }
                        }
                    }
                }

                // A-Z Scrubber
                if (selectedCategory == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(start = 6.dp, bottom = 90.dp),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        alphabet.forEach { ch ->
                            Text(
                                text = ch.toString(),
                                color = Color.White.copy(alpha = 0.8f),
                                style = textStyles.caption2,
                                modifier = Modifier
                                    .clickable {
                                        val idx = listApps.indexOfFirst { it.label.startsWith(ch, ignoreCase = true) }
                                        if (idx >= 0) {
                                            Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
                                            scope.launch { listState.animateScrollToItem(idx) }
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
