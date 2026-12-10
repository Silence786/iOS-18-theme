package com.glassos.launcher

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.glassos.MainActivity
import com.glassos.util.launchGlassActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import com.glassos.glass.BlurredBackdropLayer
import com.glassos.glass.GlassMotion
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass

@Composable
fun SearchOverlay(
    installedApps: List<InstalledApp>,
    hiddenPackages: Set<String> = emptySet(),
    hideSettingsTargets: Boolean = false,
    iconBitmaps: Map<String, Bitmap>,
    recentSearches: List<String>,
    onAddRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onOpenStandBy: () -> Unit = {},
    onLaunchApp: (InstalledApp) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    var query by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val animAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = GlassMotion.snappy(snapshot.reduceMotion),
        label = "search_alpha"
    )
    val animOffset by animateFloatAsState(
        targetValue = if (visible) 0f else -42f,
        animationSpec = GlassMotion.smooth(snapshot.reduceMotion),
        label = "search_y"
    )

    val calcResult = remember(query) { evaluateQuickMathOrUnit(query) }
    val matchedApps = remember(query, installedApps, hiddenPackages) {
        if (query.isBlank()) emptyList()
        else installedApps
            .filter { !hiddenPackages.contains(it.packageName) && it.label.contains(query, ignoreCase = true) }
            .take(8)
    }

    val settingsTargets = remember(query, hideSettingsTargets) {
        if (hideSettingsTargets) return@remember emptyList()
        val all = listOf(
            "Appearance & Liquid Glass" to "appearance",
            "Home Screen & Grid" to "home",
            "Liquid Glass Icons" to "icons",
            "Privacy Vault & App Locker" to "vault",
            "StandBy Nightstand Clock" to "standby",
            "Wallpaper Hub" to "wallpapers",
            "Control Center & Gestures" to "control_center",
            "Accessibility & Contrast" to "accessibility",
            "Permissions & Health" to "permissions",
            "Themes & Export" to "themes"
        )
        if (query.isBlank()) emptyList()
        else all.filter { it.first.contains(query, ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss)
    ) {
        BlurredBackdropLayer(
            heavyBlur = true,
            scrimAlpha = 0.45f,
            extraBlurDp = 26.dp,
            modifier = Modifier.graphicsLayer { alpha = animAlpha }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
                .graphicsLayer {
                    alpha = animAlpha
                    translationY = animOffset
                }
                .clickable(enabled = false) {}
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            stringResource(R.string.search_apps_hint),
                            color = Color.White.copy(alpha = 0.6f),
                            style = textStyles.body
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = textStyles.body.copy(color = Color.White),
                        cursorBrush = SolidColor(snapshot.effectiveAccentColor()),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("spotlight_search_input")
                    )
                }
                IconButton(onClick = { if (query.isNotEmpty()) query = "" else onDismiss() }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close search", tint = Color.White)
                }
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (calcResult != null) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR)
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Calculate, contentDescription = null, tint = snapshot.effectiveAccentColor())
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Instant Result", color = Color.White.copy(alpha = 0.65f), style = textStyles.caption1)
                                Text(calcResult, color = Color.White, style = textStyles.title2)
                            }
                        }
                    }
                }

                if (query.isBlank() && recentSearches.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Recent", color = Color.White.copy(alpha = 0.7f), style = textStyles.subhead)
                            Text(
                                "Clear",
                                color = snapshot.effectiveAccentColor(),
                                style = textStyles.subhead,
                                modifier = Modifier.clickable(onClick = onClearRecentSearches)
                            )
                        }
                    }
                    items(recentSearches) { recent ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(cornerRadius = GlassRadii.medium, tintLevel = GlassTintLevel.THIN)
                                .clickable { query = recent }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = Color.White.copy(alpha = 0.75f))
                            Spacer(Modifier.width(10.dp))
                            Text(recent, color = Color.White, style = textStyles.body)
                        }
                    }
                }

                items(matchedApps, key = { "${it.packageName}/${it.className}" }) { app ->
                    val bmp = iconBitmaps["${app.packageName}/${app.className}"]
                    val imgBmp = remember(bmp) { bmp?.asImageBitmap() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = GlassRadii.medium, tintLevel = GlassTintLevel.THIN)
                            .clickable {
                                onAddRecentSearch(query)
                                onLaunchApp(app)
                                onDismiss()
                            }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (imgBmp != null) {
                            Image(
                                bitmap = imgBmp,
                                contentDescription = app.label,
                                modifier = Modifier.size(40.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1E1F26)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(app.label.take(1).uppercase(), color = Color.White, style = textStyles.subhead)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(app.label, color = Color.White, style = textStyles.body)
                    }
                }

                items(settingsTargets) { (title, route) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = GlassRadii.medium, tintLevel = GlassTintLevel.THIN)
                            .clickable {
                                onAddRecentSearch(query)
                                if (route == "standby") {
                                    onDismiss()
                                    onOpenStandBy()
                                } else {
                                    context.launchGlassActivity(
                                        Intent(context, MainActivity::class.java).apply {
                                            putExtra("route", route)
                                        }
                                    )
                                    onDismiss()
                                }
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = snapshot.effectiveAccentColor())
                        Spacer(Modifier.width(12.dp))
                        Text("Settings › $title", color = Color.White, style = textStyles.body)
                    }
                }

                if (query.isNotBlank()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(cornerRadius = GlassRadii.medium, tintLevel = GlassTintLevel.THIN)
                                .clickable {
                                    onAddRecentSearch(query)
                                    val url = "https://www.google.com/search?q=" + Uri.encode(query)
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                    onDismiss()
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Public, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(12.dp))
                            Text("Search web for \"$query\"", color = Color.White, style = textStyles.body)
                        }
                    }
                }
            }
        }
    }
}

fun evaluateQuickMathOrUnit(raw: String): String? {
    val q = raw.trim().lowercase()
    if (q.isBlank()) return null

    // Unit conversions
    val unitRegex = Regex("""^([+-]?\d+(?:\.\d+)?)\s*(km|mi|m|ft|kg|lb|c|f)\s+(?:to|in)\s+(km|mi|m|ft|kg|lb|c|f)$""")
    unitRegex.matchEntire(q)?.let { m ->
        val value = m.groupValues[1].toDoubleOrNull() ?: return null
        val from = m.groupValues[2]
        val to = m.groupValues[3]
        val out = when (from to to) {
            "km" to "mi" -> value * 0.621371
            "mi" to "km" -> value / 0.621371
            "m" to "ft" -> value * 3.28084
            "ft" to "m" -> value / 3.28084
            "kg" to "lb" -> value * 2.20462
            "lb" to "kg" -> value / 2.20462
            "c" to "f" -> value * 9.0 / 5.0 + 32.0
            "f" to "c" -> (value - 32.0) * 5.0 / 9.0
            else -> return null
        }
        return "${"%.2f".format(out)} $to"
    }

    // Simple arithmetic expression (+, -, *, /)
    if (!q.any { it in "+-*/" }) return null
    return try {
        val res = evalArithmetic(q.replace(" ", ""))
        if (res.isFinite()) {
            if (res % 1.0 == 0.0) res.toLong().toString() else "%.4f".format(res).trimEnd('0').trimEnd('.')
        } else null
    } catch (_: Throwable) {
        null
    }
}

private fun evalArithmetic(expr: String): Double = ArithmeticParser(expr).evaluate()

private class ArithmeticParser(private val expr: String) {
    private var pos = 0

    fun evaluate(): Double {
        val result = parseExpr()
        if (pos != expr.length) error("Unexpected char")
        return result
    }

    private fun parseExpr(): Double {
        var x = parseTerm()
        while (pos < expr.length) {
            when (expr[pos]) {
                '+' -> { pos++; x += parseTerm() }
                '-' -> { pos++; x -= parseTerm() }
                else -> return x
            }
        }
        return x
    }

    private fun parseTerm(): Double {
        var x = parseFactor()
        while (pos < expr.length) {
            when (expr[pos]) {
                '*' -> { pos++; x *= parseFactor() }
                '/' -> { pos++; x /= parseFactor() }
                else -> return x
            }
        }
        return x
    }

    private fun parseFactor(): Double {
        if (pos < expr.length && expr[pos] == '(') {
            pos++
            val v = parseExpr()
            if (pos < expr.length && expr[pos] == ')') pos++
            return v
        }
        val start = pos
        if (pos < expr.length && (expr[pos] == '-' || expr[pos] == '+')) pos++
        while (pos < expr.length && (expr[pos].isDigit() || expr[pos] == '.')) pos++
        return expr.substring(start, pos).toDouble()
    }
}
