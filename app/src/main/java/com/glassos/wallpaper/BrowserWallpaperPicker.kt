package com.glassos.wallpaper

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.liquidGlass

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserWallpaperPicker(
    onPreviewImageUrl: (String) -> Unit,
    onDownloadImageUrl: (String) -> Unit,
    onApplyImageUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val textStyles = LocalGlassTextStyles.current

    var urlInput by remember { mutableStateOf("https://unsplash.com/t/wallpapers") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var hitImageUrl by remember { mutableStateOf<String?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Address bar + Nav
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.THIN)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { webViewRef?.goBack() }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                IconButton(onClick = { webViewRef?.goForward() }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Forward", tint = Color.White)
                }
                BasicTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    singleLine = true,
                    textStyle = textStyles.footnote.copy(color = Color.White),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                )
                IconButton(
                    onClick = {
                        val candidate = if (urlInput.startsWith("http")) urlInput else "https://$urlInput"
                        if (WallpaperNetwork.isValidHttpUrl(candidate)) {
                            webViewRef?.loadUrl(candidate)
                        }
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Rounded.Public, contentDescription = "Go", tint = Color.White)
                }
                IconButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, urlInput)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share URL"))
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share link", tint = Color.White)
                }
            }

            Text(
                text = "Long-press any image on the page to Preview, Download, or Set as Wallpaper. Respect each website's license & terms.",
                color = Color.White.copy(alpha = 0.7f),
                style = textStyles.caption2,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                        settings.apply {
                            javaScriptEnabled = true
                            safeBrowsingEnabled = true
                            allowFileAccess = false
                            allowContentAccess = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            domStorageEnabled = true
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val u = request?.url?.toString() ?: return true
                                return !WallpaperNetwork.isValidHttpUrl(u)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (url != null) urlInput = url
                            }
                        }
                        setOnLongClickListener {
                            val result = hitTestResult
                            if (result.type == WebView.HitTestResult.IMAGE_TYPE ||
                                result.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                            ) {
                                val imgUrl = result.extra
                                if (!imgUrl.isNullOrBlank() && WallpaperNetwork.isValidHttpUrl(imgUrl)) {
                                    hitImageUrl = imgUrl
                                    return@setOnLongClickListener true
                                }
                            }
                            false
                        }
                        loadUrl(urlInput)
                        webViewRef = this
                    }
                }
            )
        }

        val selected = hitImageUrl
        if (selected != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { hitImageUrl = null },
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THICK)
                        .clickable(enabled = false) {}
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Image Action", color = Color.White, style = textStyles.title3)
                    Text(selected, color = Color.White.copy(alpha = 0.65f), style = textStyles.caption2, maxLines = 2)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = GlassRadii.medium, tintLevel = GlassTintLevel.THIN)
                            .clickable {
                                onPreviewImageUrl(selected)
                                hitImageUrl = null
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(10.dp))
                        Text("Preview", color = Color.White, style = textStyles.headline)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = GlassRadii.medium, tintLevel = GlassTintLevel.THIN)
                            .clickable {
                                onDownloadImageUrl(selected)
                                hitImageUrl = null
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(10.dp))
                        Text("Download to Pictures/GlassOS", color = Color.White, style = textStyles.headline)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = GlassRadii.medium, tintLevel = GlassTintLevel.THIN)
                            .clickable {
                                onApplyImageUrl(selected)
                                hitImageUrl = null
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = Color(0xFF0A84FF))
                        Spacer(Modifier.width(10.dp))
                        Text("Set as Wallpaper", color = Color.White, style = textStyles.headline)
                    }
                }
            }
        }
    }
}
