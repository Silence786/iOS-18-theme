package com.glassos.vault

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.net.Uri
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.glassos.data.SettingsStore
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import com.glassos.launcher.InstalledApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private enum class VaultTab(val title: String) {
    APP_LOCKER("App Locker"),
    HIDDEN_APPS("App Vault"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    MUSIC("Music"),
    GUEST_MODE("Guest Mode")
}

@Composable
fun VaultScreen(
    settingsStore: SettingsStore,
    vaultRepository: VaultRepository,
    installedApps: List<InstalledApp>,
    iconPreviews: Map<String, Bitmap>,
    onLaunchHiddenApp: (InstalledApp) -> Unit
) {
    val context = LocalContext.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val accent = snapshot.effectiveAccentColor()
    val scope = rememberCoroutineScope()

    val hasPin by settingsStore.hasVaultPin.collectAsStateWithLifecycle()
    val lockVaultItself by settingsStore.lockVaultItself.collectAsStateWithLifecycle()
    val lockedApps by settingsStore.lockedApps.collectAsStateWithLifecycle()
    val hiddenApps by settingsStore.hiddenApps.collectAsStateWithLifecycle()
    val guestModeEnabled by settingsStore.guestModeEnabled.collectAsStateWithLifecycle()
    val guestAllowedApps by settingsStore.guestAllowedApps.collectAsStateWithLifecycle()
    val mediaItems by vaultRepository.mediaItems.collectAsStateWithLifecycle()
    val isBusy by vaultRepository.isBusy.collectAsStateWithLifecycle()

    var isUnlocked by remember(hasPin, lockVaultItself, guestModeEnabled) {
        mutableStateOf(!hasPin || (!lockVaultItself && !guestModeEnabled))
    }
    var showChangePinGate by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(VaultTab.APP_LOCKER) }
    var searchQuery by remember { mutableStateOf("") }

    var previewPhotoEntry by remember { mutableStateOf<VaultMediaEntry?>(null) }
    var previewVideoEntry by remember { mutableStateOf<VaultMediaEntry?>(null) }
    var activeAudioEntry by remember { mutableStateOf<VaultMediaEntry?>(null) }
    var isAudioPlaying by remember { mutableStateOf(false) }
    var audioProgress by remember { mutableIntStateOf(0) }
    var audioDuration by remember { mutableIntStateOf(1) }

    val mediaPlayer = remember { MediaPlayer() }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaPlayer.release() }
        }
    }

    LaunchedEffect(activeAudioEntry?.id) {
        val entry = activeAudioEntry
        if (entry == null) {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.reset()
            }
            isAudioPlaying = false
            audioProgress = 0
            return@LaunchedEffect
        }
        runCatching {
            mediaPlayer.reset()
            mediaPlayer.setDataSource(vaultRepository.resolveMediaFile(entry).absolutePath)
            mediaPlayer.prepare()
            audioDuration = mediaPlayer.duration.coerceAtLeast(1)
            mediaPlayer.start()
            isAudioPlaying = true
            mediaPlayer.setOnCompletionListener {
                isAudioPlaying = false
                audioProgress = 0
            }
        }.onFailure {
            Toast.makeText(context, "Unable to play audio file", Toast.LENGTH_SHORT).show()
            isAudioPlaying = false
        }
    }

    LaunchedEffect(isAudioPlaying, activeAudioEntry?.id) {
        while (isAudioPlaying && activeAudioEntry != null) {
            runCatching {
                if (mediaPlayer.isPlaying) {
                    audioProgress = mediaPlayer.currentPosition
                }
            }
            delay(250L)
        }
    }

    val deleteOriginalsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        val msg = if (res.resultCode == Activity.RESULT_OK) {
            "Moved original media out of Gallery into Vault"
        } else {
            "Saved copy in Vault (original kept in Gallery)"
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    fun handleMediaImport(uris: List<Uri>, type: VaultMediaType, labelPlural: String) {
        if (uris.isEmpty()) return
        scope.launch {
            val res = vaultRepository.importMediaBatch(uris, type)
            val result = res.getOrNull()
            if (res.isFailure || result == null || result.importedCount == 0) {
                Toast.makeText(
                    context,
                    "Could not hide selected $labelPlural. Try choosing from Files or Gallery.",
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }
            val sender = result.pendingDeleteSender
            if (sender != null) {
                Toast.makeText(
                    context,
                    "Saved ${result.importedCount} $labelPlural — tap Allow to remove from Gallery",
                    Toast.LENGTH_SHORT
                ).show()
                runCatching {
                    deleteOriginalsLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }.onFailure {
                    Toast.makeText(
                        context,
                        "Saved ${result.importedCount} $labelPlural to Vault",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } else if (result.autoRemovedCount > 0) {
                Toast.makeText(
                    context,
                    "Hid ${result.importedCount} $labelPlural & removed from Gallery",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    context,
                    "Saved ${result.importedCount} $labelPlural safely inside Vault",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val photoDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> handleMediaImport(uris, VaultMediaType.PHOTO, "photo(s)") }

    val photoVisualPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris -> handleMediaImport(uris, VaultMediaType.PHOTO, "photo(s)") }

    val videoDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> handleMediaImport(uris, VaultMediaType.VIDEO, "video(s)") }

    val videoVisualPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris -> handleMediaImport(uris, VaultMediaType.VIDEO, "video(s)") }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> handleMediaImport(uris, VaultMediaType.AUDIO, "audio track(s)") }

    Box(modifier = Modifier.fillMaxSize().testTag("privacy_vault_screen")) {
        if (!isUnlocked) {
            LiquidGlassPinGate(
                title = "Unlock Privacy Vault",
                subtitle = "Enter your 4-digit PIN to access locked apps & hidden media",
                isCreateMode = !hasPin,
                verifyPin = settingsStore::verifyVaultPin,
                onCreatePin = settingsStore::setVaultPin,
                onUnlocked = { isUnlocked = true }
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Privacy Vault", color = Color.White, style = textStyles.largeTitle)
                        Text(
                            text = "${lockedApps.size} Locked · ${hiddenApps.size} Hidden · ${mediaItems.size} Media",
                            color = Color.White.copy(alpha = 0.68f),
                            style = textStyles.caption1
                        )
                    }

                    Row(
                        modifier = Modifier
                            .glassPressScale(0.95f)
                            .liquidGlass(
                                cornerRadius = GlassRadii.xlarge,
                                tintLevel = GlassTintLevel.THIN,
                                accentTint = accent,
                                useLiveBlur = false
                            )
                            .clickable { showChangePinGate = true }
                            .testTag("vault_pin_button")
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = "Set PIN", tint = Color.White, modifier = Modifier.size(16.dp))
                        Text(if (hasPin) "Change PIN" else "Set PIN", color = Color.White, style = textStyles.caption1)
                    }
                }

                // Segmented Liquid Glass Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VaultTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Box(
                            modifier = Modifier
                                .glassPressScale(0.95f)
                                .liquidGlass(
                                    cornerRadius = GlassRadii.xlarge,
                                    tintLevel = if (selected) GlassTintLevel.THICK else GlassTintLevel.THIN,
                                    accentTint = if (selected) accent else null,
                                    useLiveBlur = false
                                )
                                .clickable { activeTab = tab }
                                .testTag("vault_tab_${tab.name.lowercase()}")
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = tab.title,
                                color = Color.White,
                                style = textStyles.caption1,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }

                if (isBusy) {
                    LinearProgressIndicator(
                        color = accent,
                        trackColor = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth().clip(CircleShape)
                    )
                }

                when (activeTab) {
                    VaultTab.APP_LOCKER -> {
                        if (!hasPin) {
                            VaultPinPromptCard(accent = accent, onSetPin = { showChangePinGate = true })
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.THIN, useLiveBlur = false)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Lock Privacy Vault", color = Color.White, style = textStyles.subhead)
                                    Text("Require 4-digit PIN when opening Vault", color = Color.White.copy(alpha = 0.65f), style = textStyles.caption2)
                                }
                                Switch(
                                    checked = lockVaultItself,
                                    onCheckedChange = { settingsStore.setLockVaultItself(it) }
                                )
                            }
                        }

                        VaultSearchBar(
                            query = searchQuery,
                            placeholder = "Search apps to lock…",
                            onQueryChange = { searchQuery = it }
                        )

                        val filtered = remember(installedApps, searchQuery, lockedApps) {
                            installedApps
                                .filter { it.packageName != context.packageName }
                                .filter { searchQuery.isBlank() || it.label.contains(searchQuery, ignoreCase = true) }
                                .sortedByDescending { lockedApps.contains(it.packageName) }
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filtered, key = { "lock_${it.packageName}/${it.className}" }) { app ->
                                val isLocked = lockedApps.contains(app.packageName)
                                VaultAppRow(
                                    app = app,
                                    bitmap = iconPreviews["${app.packageName}/${app.className}"],
                                    statusText = if (isLocked) "PIN Protected" else "Unlocked",
                                    actionLabel = if (isLocked) "Locked" else "Lock",
                                    active = isLocked,
                                    accent = accent,
                                    activeIcon = Icons.Rounded.Lock,
                                    inactiveIcon = Icons.Rounded.LockOpen,
                                    onToggle = {
                                        if (!hasPin) {
                                            showChangePinGate = true
                                            Toast.makeText(context, "Set a 4-digit PIN first", Toast.LENGTH_SHORT).show()
                                        } else {
                                            settingsStore.toggleLockedApp(app.packageName)
                                        }
                                    }
                                )
                            }
                            item { Spacer(Modifier.height(92.dp)) }
                        }
                    }

                    VaultTab.HIDDEN_APPS -> {
                        VaultSearchBar(
                            query = searchQuery,
                            placeholder = "Search apps to hide…",
                            onQueryChange = { searchQuery = it }
                        )

                        val filtered = remember(installedApps, searchQuery, hiddenApps) {
                            installedApps
                                .filter { it.packageName != context.packageName }
                                .filter { searchQuery.isBlank() || it.label.contains(searchQuery, ignoreCase = true) }
                                .sortedByDescending { hiddenApps.contains(it.packageName) }
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filtered, key = { "hide_${it.packageName}/${it.className}" }) { app ->
                                val isHidden = hiddenApps.contains(app.packageName)
                                VaultAppRow(
                                    app = app,
                                    bitmap = iconPreviews["${app.packageName}/${app.className}"],
                                    statusText = if (isHidden) "Hidden from Home, Search & Library" else "Visible on Launcher",
                                    actionLabel = if (isHidden) "Unhide" else "Hide",
                                    active = isHidden,
                                    accent = Color(0xFFBF5AF2),
                                    activeIcon = Icons.Rounded.VisibilityOff,
                                    inactiveIcon = Icons.Rounded.Visibility,
                                    onLaunchIfHidden = if (isHidden) { { onLaunchHiddenApp(app) } } else null,
                                    onToggle = { settingsStore.toggleHiddenApp(app.packageName) }
                                )
                            }
                            item { Spacer(Modifier.height(92.dp)) }
                        }
                    }

                    VaultTab.PHOTOS -> {
                        val photos = remember(mediaItems) { mediaItems.filter { it.type == VaultMediaType.PHOTO } }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                VaultActionHeaderButton(
                                    label = "Hide Photos from Gallery",
                                    icon = Icons.Rounded.Add,
                                    accent = accent,
                                    testTag = "vault_add_photos_btn",
                                    onClick = { photoDocPicker.launch(arrayOf("image/*")) }
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .glassPressScale(0.95f)
                                    .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.THIN, useLiveBlur = false)
                                    .clickable {
                                        photoVisualPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                    .padding(horizontal = 12.dp, vertical = 13.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Photo Picker", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }

                        if (photos.isEmpty()) {
                            VaultEmptyState(
                                icon = Icons.Rounded.PhotoLibrary,
                                title = "No Hidden Photos",
                                subtitle = "Tap Hide Photos to move private pictures out of Gallery into Vault."
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(photos, key = { it.id }) { entry ->
                                    val thumb = vaultRepository.resolveThumbFile(entry) ?: vaultRepository.resolveMediaFile(entry)
                                    Box(
                                        modifier = Modifier
                                            .aspectRatio(1f)
                                            .glassPressScale(0.95f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .border(0.8.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                                            .clickable { previewPhotoEntry = entry }
                                    ) {
                                        AsyncImage(
                                            model = thumb,
                                            contentDescription = entry.displayName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                item { Spacer(Modifier.height(92.dp)) }
                            }
                        }
                    }

                    VaultTab.VIDEOS -> {
                        val videos = remember(mediaItems) { mediaItems.filter { it.type == VaultMediaType.VIDEO } }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                VaultActionHeaderButton(
                                    label = "Hide Videos from Gallery",
                                    icon = Icons.Rounded.Add,
                                    accent = accent,
                                    testTag = "vault_add_videos_btn",
                                    onClick = { videoDocPicker.launch(arrayOf("video/*")) }
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .glassPressScale(0.95f)
                                    .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.THIN, useLiveBlur = false)
                                    .clickable {
                                        videoVisualPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    }
                                    .padding(horizontal = 12.dp, vertical = 13.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.VideoLibrary, contentDescription = "Video Picker", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }

                        if (videos.isEmpty()) {
                            VaultEmptyState(
                                icon = Icons.Rounded.VideoLibrary,
                                title = "No Hidden Videos",
                                subtitle = "Tap Hide Videos to store & play private videos directly inside Vault."
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(videos, key = { it.id }) { entry ->
                                    val thumb = vaultRepository.resolveThumbFile(entry)
                                    Box(
                                        modifier = Modifier
                                            .aspectRatio(1.3f)
                                            .glassPressScale(0.96f)
                                            .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.THIN, useLiveBlur = false)
                                            .clickable { previewVideoEntry = entry }
                                    ) {
                                        if (thumb != null) {
                                            AsyncImage(
                                                model = thumb,
                                                contentDescription = entry.displayName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.28f))
                                        )
                                        Icon(
                                            Icons.Rounded.PlayArrow,
                                            contentDescription = "Play video",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.48f))
                                                .padding(6.dp)
                                        )
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .fillMaxWidth()
                                                .background(Color.Black.copy(alpha = 0.45f))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                entry.displayName,
                                                color = Color.White,
                                                style = textStyles.caption2,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (entry.durationMs > 0L) {
                                                Spacer(Modifier.width(4.dp))
                                                Text(formatDuration(entry.durationMs), color = Color.White.copy(alpha = 0.85f), style = textStyles.caption2)
                                            }
                                        }
                                    }
                                }
                                item { Spacer(Modifier.height(92.dp)) }
                            }
                        }
                    }

                    VaultTab.MUSIC -> {
                        val tracks = remember(mediaItems) { mediaItems.filter { it.type == VaultMediaType.AUDIO } }
                        VaultActionHeaderButton(
                            label = "Hide Music & Audio Files",
                            icon = Icons.Rounded.Add,
                            accent = accent,
                            testTag = "vault_add_music_btn",
                            onClick = { audioPicker.launch(arrayOf("audio/*")) }
                        )

                        if (activeAudioEntry != null) {
                            val currentTrack = activeAudioEntry!!
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR, accentTint = accent, useLiveBlur = false)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        currentTrack.displayName,
                                        color = Color.White,
                                        style = textStyles.subhead,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = {
                                        runCatching {
                                            if (mediaPlayer.isPlaying) {
                                                mediaPlayer.pause()
                                                isAudioPlaying = false
                                            } else {
                                                mediaPlayer.start()
                                                isAudioPlaying = true
                                            }
                                        }
                                    }) {
                                        Icon(
                                            if (isAudioPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = "Play/Pause",
                                            tint = Color.White
                                        )
                                    }
                                    IconButton(onClick = { activeAudioEntry = null }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Close player", tint = Color.White.copy(alpha = 0.7f))
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { (audioProgress / audioDuration.toFloat()).coerceIn(0f, 1f) },
                                    color = accent,
                                    trackColor = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier.fillMaxWidth().clip(CircleShape)
                                )
                            }
                        }

                        if (tracks.isEmpty()) {
                            VaultEmptyState(
                                icon = Icons.Rounded.MusicNote,
                                title = "No Hidden Music",
                                subtitle = "Tap Hide Music & Audio Files to securely hide & play audio tracks."
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(tracks, key = { it.id }) { track ->
                                    val playingThis = activeAudioEntry?.id == track.id
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .glassPressScale(0.98f)
                                            .liquidGlass(
                                                cornerRadius = GlassRadii.large,
                                                tintLevel = GlassTintLevel.REGULAR,
                                                accentTint = if (playingThis) accent else null,
                                                useLiveBlur = false
                                            )
                                            .clickable { activeAudioEntry = track }
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (playingThis) accent else Color.White.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                if (playingThis && isAudioPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = "Play",
                                                tint = Color.White
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(track.displayName, color = Color.White, style = textStyles.subhead, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${formatDuration(track.durationMs)} · ${formatSize(track.sizeBytes)}",
                                                color = Color.White.copy(alpha = 0.65f),
                                                style = textStyles.caption2
                                            )
                                        }
                                        IconButton(onClick = {
                                            scope.launch {
                                                val res = vaultRepository.exportToDeviceAndOptionallyRemove(track, removeFromVault = true)
                                                Toast.makeText(
                                                    context,
                                                    if (res.isSuccess) "Restored to Music" else "Restore failed",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                                if (activeAudioEntry?.id == track.id) activeAudioEntry = null
                                            }
                                        }) {
                                            Icon(Icons.Rounded.Download, contentDescription = "Restore to Music", tint = Color.White)
                                        }
                                        IconButton(onClick = {
                                            scope.launch {
                                                if (activeAudioEntry?.id == track.id) activeAudioEntry = null
                                                vaultRepository.deleteMediaEntry(track)
                                            }
                                        }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color(0xFFFF453A))
                                        }
                                    }
                                }
                                item { Spacer(Modifier.height(92.dp)) }
                            }
                        }
                    }

                    VaultTab.GUEST_MODE -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(
                                    cornerRadius = GlassRadii.large,
                                    tintLevel = GlassTintLevel.REGULAR,
                                    accentTint = if (guestModeEnabled) Color(0xFF30D158) else null,
                                    useLiveBlur = false
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Guest / Kids Mode", color = Color.White, style = textStyles.headline)
                                    Text(
                                        if (guestModeEnabled)
                                            "Active · Only ${guestAllowedApps.size} allowed app(s) visible"
                                        else
                                            "Show only selected apps & lock editing with PIN",
                                        color = Color.White.copy(alpha = 0.68f),
                                        style = textStyles.caption2
                                    )
                                }
                                Switch(
                                    checked = guestModeEnabled,
                                    onCheckedChange = { enable ->
                                        if (enable && !hasPin) {
                                            showChangePinGate = true
                                            Toast.makeText(context, "Set a 4-digit PIN first to exit Guest Mode safely", Toast.LENGTH_SHORT).show()
                                        } else if (enable && guestAllowedApps.isEmpty()) {
                                            Toast.makeText(context, "Allow at least 1 app below first", Toast.LENGTH_SHORT).show()
                                        } else {
                                            settingsStore.setGuestModeEnabled(enable)
                                        }
                                    }
                                )
                            }
                        }

                        VaultSearchBar(
                            query = searchQuery,
                            placeholder = "Search apps for Guest Mode…",
                            onQueryChange = { searchQuery = it }
                        )

                        val filteredGuest = remember(installedApps, searchQuery, guestAllowedApps) {
                            installedApps
                                .filter { it.packageName != context.packageName }
                                .filter { searchQuery.isBlank() || it.label.contains(searchQuery, ignoreCase = true) }
                                .sortedByDescending { guestAllowedApps.contains(it.packageName) }
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredGuest, key = { "guest_${it.packageName}/${it.className}" }) { app ->
                                val allowed = guestAllowedApps.contains(app.packageName)
                                VaultAppRow(
                                    app = app,
                                    bitmap = iconPreviews["${app.packageName}/${app.className}"],
                                    statusText = if (allowed) "Visible in Guest Mode" else "Hidden during Guest Mode",
                                    actionLabel = if (allowed) "Allowed" else "Allow",
                                    active = allowed,
                                    accent = Color(0xFF30D158),
                                    activeIcon = Icons.Rounded.Visibility,
                                    inactiveIcon = Icons.Rounded.VisibilityOff,
                                    onToggle = { settingsStore.toggleGuestAllowedApp(app.packageName) }
                                )
                            }
                            item { Spacer(Modifier.height(92.dp)) }
                        }
                    }
                }
            }
        }

        // Photo Lightbox Modal
        val activePhoto = previewPhotoEntry
        if (activePhoto != null) {
            VaultMediaLightboxDialog(
                title = activePhoto.displayName,
                onExport = {
                    scope.launch {
                        val res = vaultRepository.exportToDeviceAndOptionallyRemove(activePhoto, removeFromVault = true)
                        Toast.makeText(
                            context,
                            if (res.isSuccess) "Restored to Gallery" else "Restore failed",
                            Toast.LENGTH_SHORT
                        ).show()
                        previewPhotoEntry = null
                    }
                },
                onShare = {
                    runCatching {
                        context.startActivity(Intent.createChooser(vaultRepository.buildShareIntent(activePhoto), "Share Photo"))
                    }
                },
                onDelete = {
                    scope.launch {
                        vaultRepository.deleteMediaEntry(activePhoto)
                        previewPhotoEntry = null
                    }
                },
                onDismiss = { previewPhotoEntry = null }
            ) {
                AsyncImage(
                    model = vaultRepository.resolveMediaFile(activePhoto),
                    contentDescription = activePhoto.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(360.dp).clip(RoundedCornerShape(18.dp))
                )
            }
        }

        // Video Player Modal
        val activeVideo = previewVideoEntry
        if (activeVideo != null) {
            VaultMediaLightboxDialog(
                title = activeVideo.displayName,
                onExport = {
                    scope.launch {
                        val res = vaultRepository.exportToDeviceAndOptionallyRemove(activeVideo, removeFromVault = true)
                        Toast.makeText(
                            context,
                            if (res.isSuccess) "Restored to Movies" else "Restore failed",
                            Toast.LENGTH_SHORT
                        ).show()
                        previewVideoEntry = null
                    }
                },
                onShare = {
                    runCatching {
                        context.startActivity(Intent.createChooser(vaultRepository.buildShareIntent(activeVideo), "Share Video"))
                    }
                },
                onDelete = {
                    scope.launch {
                        vaultRepository.deleteMediaEntry(activeVideo)
                        previewVideoEntry = null
                    }
                },
                onDismiss = { previewVideoEntry = null }
            ) {
                val videoFile = vaultRepository.resolveMediaFile(activeVideo)
                val videoContentUri = remember(videoFile.absolutePath) {
                    runCatching {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", videoFile)
                    }.getOrElse { Uri.fromFile(videoFile) }
                }
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setVideoURI(videoContentUri)
                            setOnErrorListener { _, _, _ ->
                                runCatching { setVideoPath(videoFile.absolutePath) }
                                true
                            }
                            setOnPreparedListener { mp ->
                                mp.isLooping = false
                                start()
                            }
                        }
                    },
                    onRelease = { view ->
                        runCatching { view.stopPlayback() }
                    },
                    modifier = Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(18.dp))
                )
            }
        }

        // Change / Create PIN Modal
        if (showChangePinGate) {
            LiquidGlassPinGate(
                title = "Create Vault PIN",
                subtitle = "Choose a new 4-digit PIN",
                isCreateMode = true,
                verifyPin = settingsStore::verifyVaultPin,
                onCreatePin = { pin ->
                    settingsStore.setVaultPin(pin)
                    Toast.makeText(context, "Vault PIN saved", Toast.LENGTH_SHORT).show()
                },
                onUnlocked = { showChangePinGate = false },
                onCancel = { showChangePinGate = false }
            )
        }
    }
}

@Composable
private fun VaultPinPromptCard(
    accent: Color,
    onSetPin: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR, accentTint = accent, useLiveBlur = false)
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Set 4-Digit Vault PIN", color = Color.White, style = textStyles.headline)
            Text("Create a PIN to lock apps and protect your hidden files", color = Color.White.copy(alpha = 0.72f), style = textStyles.caption1)
        }
        Button(onClick = onSetPin) { Text("Set PIN") }
    }
}

@Composable
private fun VaultSearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = GlassRadii.medium, tintLevel = GlassTintLevel.THIN, useLiveBlur = false)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(placeholder, color = Color.White.copy(alpha = 0.55f), style = textStyles.subhead)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = textStyles.subhead.copy(color = Color.White),
                cursorBrush = SolidColor(Color.White),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun VaultActionHeaderButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassPressScale(0.97f)
            .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.THICK, accentTint = accent, useLiveBlur = false)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White, style = textStyles.headline)
    }
}

@Composable
private fun VaultEmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    val textStyles = LocalGlassTextStyles.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(48.dp))
            Text(title, color = Color.White, style = textStyles.headline)
            Text(subtitle, color = Color.White.copy(alpha = 0.65f), style = textStyles.caption1)
        }
    }
}

@Composable
private fun VaultAppRow(
    app: InstalledApp,
    bitmap: Bitmap?,
    statusText: String,
    actionLabel: String,
    active: Boolean,
    accent: Color,
    activeIcon: androidx.compose.ui.graphics.vector.ImageVector,
    inactiveIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onLaunchIfHidden: (() -> Unit)? = null,
    onToggle: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    val img = remember(bitmap) { bitmap?.asImageBitmap() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                cornerRadius = GlassRadii.large,
                tintLevel = GlassTintLevel.REGULAR,
                accentTint = if (active) accent.copy(alpha = 0.25f) else null,
                useLiveBlur = false
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (img != null) {
            Image(bitmap = img, contentDescription = app.label, modifier = Modifier.size(40.dp))
        } else {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF1A1B22)),
                contentAlignment = Alignment.Center
            ) {
                Text(app.label.take(1).uppercase(), color = Color.White, style = textStyles.subhead)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(app.label, color = Color.White, style = textStyles.headline, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(statusText, color = Color.White.copy(alpha = 0.65f), style = textStyles.caption2, maxLines = 1)
        }
        if (onLaunchIfHidden != null) {
            IconButton(onClick = onLaunchIfHidden) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open hidden app", tint = Color.White)
            }
        }
        Row(
            modifier = Modifier
                .glassPressScale(0.95f)
                .clip(CircleShape)
                .background(if (active) accent else Color.White.copy(alpha = 0.14f))
                .clickable(onClick = onToggle)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(if (active) activeIcon else inactiveIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
            Text(actionLabel, color = Color.White, style = textStyles.caption1)
        }
    }
}

@Composable
private fun VaultMediaLightboxDialog(
    title: String,
    onExport: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(onClick = onDismiss)
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THICK, useLiveBlur = false)
                .clickable(enabled = false) {}
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, color = Color.White, style = textStyles.headline, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }
            content()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onExport, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Unhide")
                }
                OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share")
                }
                TextButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color(0xFFFF453A))
                }
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = (ms / 1000L).toInt()
    val mins = totalSec / 60
    val secs = totalSec % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    return if (kb >= 1024.0) String.format(Locale.US, "%.1f MB", kb / 1024.0)
    else String.format(Locale.US, "%.0f KB", kb)
}
