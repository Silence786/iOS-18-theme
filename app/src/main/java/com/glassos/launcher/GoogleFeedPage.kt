package com.glassos.launcher

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass

private const val GOOGLE_HOME_URL = "https://www.google.com"

/**
 * Leftmost (-1) launcher panel showing live Google Search & Discover web view.
 *
 * Strictly zero-background design:
 * - WebView is instantiated lazily only after the user swipes onto this page.
 * - Whenever the user swipes back to Home or backgrounds the activity,
 *   WebView timers and rendering are immediately paused via [WebView.onPause]
 *   and [WebView.pauseTimers].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GoogleFeedPage(
    pagerState: PagerState,
    onReturnHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val accent = snapshot.effectiveAccentColor()

    val isCurrentPage by remember(pagerState) {
        derivedStateOf { pagerState.currentPage == 0 }
    }

    var hasOpenedGoogle by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(isCurrentPage) {
        if (isCurrentPage) hasOpenedGoogle = true
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(GOOGLE_HOME_URL) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var isActivityResumed by remember { mutableStateOf(true) }

    LifecycleResumeEffect(Unit) {
        isActivityResumed = true
        onPauseOrDispose {
            isActivityResumed = false
            webViewRef?.apply {
                onPause()
                pauseTimers()
            }
        }
    }

    LaunchedEffect(isCurrentPage, isActivityResumed, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (isCurrentPage && isActivityResumed) {
            wv.onResume()
            wv.resumeTimers()
        } else {
            wv.onPause()
            wv.pauseTimers()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                onPause()
                pauseTimers()
                destroy()
            }
            webViewRef = null
        }
    }

    BackHandler(enabled = isCurrentPage) {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onReturnHome()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .navigationBarsPadding()
            .testTag("google_feed_page"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Liquid Glass Header Bar (remains outside WebView so swipes & taps here always control navigation)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR, useLiveBlur = false)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "G",
                    color = Color(0xFF4285F4),
                    style = textStyles.subhead,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Google",
                    color = Color.White,
                    style = textStyles.caption1,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                val hostLabel = remember(currentUrl) {
                    runCatching { Uri.parse(currentUrl).host }.getOrNull()?.removePrefix("www.") ?: "google.com"
                }
                Text(
                    text = hostLabel,
                    color = Color.White.copy(alpha = 0.68f),
                    style = textStyles.caption2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (canGoBack) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .glassPressScale(0.92f)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable { webViewRef?.goBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Google Back",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(32.dp)
                    .glassPressScale(0.92f)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable {
                        val wv = webViewRef
                        if (wv != null) {
                            if (isLoading) wv.stopLoading() else wv.reload()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                    contentDescription = if (isLoading) "Stop" else "Reload Google",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(32.dp)
                    .glassPressScale(0.92f)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable {
                        runCatching {
                            val openIntent = Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(openIntent)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInBrowser,
                    contentDescription = "Open in Browser",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }

            Row(
                modifier = Modifier
                    .glassPressScale(0.94f)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.90f))
                    .clickable(onClick = onReturnHome)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("google_return_home_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = "Return to Home",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        // Main Framed Web Container
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(GlassRadii.xlarge))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(GlassRadii.xlarge))
        ) {
            if (!hasOpenedGoogle) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = "Google",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Google",
                        color = Color.White,
                        style = textStyles.title3
                    )
                    Text(
                        text = "Swipe to load Google Search",
                        color = Color.White.copy(alpha = 0.7f),
                        style = textStyles.caption1
                    )
                }
            } else {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            configureGoogleWebSettings(this)
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress.coerceIn(0, 100)
                                    isLoading = newProgress in 1..99
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    isLoading = true
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    canGoBack = view?.canGoBack() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    loadProgress = 100
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    canGoBack = view?.canGoBack() == true
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val uri = request?.url ?: return false
                                    val scheme = uri.scheme?.lowercase() ?: ""
                                    if (scheme == "http" || scheme == "https") {
                                        return false
                                    }
                                    // Handle external schemes (intent://, tel:, mailto:, market:) safely outside WebView
                                    if (scheme != "javascript" && scheme != "file" && scheme != "content") {
                                        runCatching {
                                            val extIntent = if (scheme == "intent") {
                                                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                                            } else {
                                                Intent(Intent.ACTION_VIEW, uri)
                                            }.apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            ctx.startActivity(extIntent)
                                        }
                                    }
                                    return true
                                }
                            }
                            loadUrl(GOOGLE_HOME_URL)
                            webViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (isLoading && loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .align(Alignment.TopCenter),
                        color = accent,
                        trackColor = Color.Transparent
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureGoogleWebSettings(webView: WebView) {
    webView.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        useWideViewPort = true
        loadWithOverviewMode = true
        setSupportZoom(true)
        builtInZoomControls = true
        displayZoomControls = false
        allowFileAccess = false
        allowContentAccess = false
        cacheMode = WebSettings.LOAD_DEFAULT
        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
    }
}
