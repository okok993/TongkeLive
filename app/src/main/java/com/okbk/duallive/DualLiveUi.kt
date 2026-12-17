package com.okbk.duallive

import android.app.Activity
import android.graphics.Color as AndroidColor
import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// Midnight Aurora tokens: deep ink surfaces, restrained indigo/cyan accents, warm/cool slot identities.
private val Ink = Color(0xFF080A10)
private val Panel = Color(0xFF111621)
private val PanelRaised = Color(0xFF182131)
private val Smoke = Color(0xCC0F141E)
private val SmokeDeep = Color(0xF00B1019)
private val Chalk = Color(0xFFF4F6FB)
private val Ash = Color(0xFF9AA6B8)
private val Ash2 = Color(0xFF5E6A7C)
private val Hairline = Color(0x14FFFFFF)
private val HairlineStrong = Color(0x26FFFFFF)
private val QuietFill = Color(0x14FFFFFF)
private val Recessed = Color(0xFF090D14)
private val GreenLock = Color(0xFF4ADE80)
private val AmberDrift = Color(0xFFFFC857)
private val RedTally = Color(0xFFFF7A7A)
private val RedSoft = Color(0xFFFF9A9A)
private val AccentIndigo = Color(0xFF6D8BFF)
private val AccentCyan = Color(0xFF3EE0D0)
private val PictureWarm = Color(0xFFFFB86B)
private val CommentaryCool = Color(0xFF3EE0D0)
private val AccentInk = Color(0xFF061018)

private fun slotTheme(slot: Slot): Color = if (slot == Slot.PICTURE) PictureWarm else CommentaryCool
private fun accentGradient(): Brush = Brush.horizontalGradient(listOf(AccentIndigo, AccentCyan))

private enum class SourcePlatform(
    val label: String,
    val accent: Color,
    val hint: String,
    val numeric: Boolean
) {
    BILIBILI("B站", Color(0xFFFB7299), "输入 B 站房间号，或粘贴直播间链接", true),
    DOUYU("斗鱼", Color(0xFFFF9142), "输入斗鱼房间号，或粘贴直播间链接", true),
    HUYA("虎牙", Color(0xFFFFC857), "输入虎牙房间号，或粘贴直播间链接", true),
    DOUYIN("抖音", Color(0xFF36E0D0), "输入抖音房间号，或粘贴直播间链接", true),
    DIRECT("直链", Color(0xFFA78BFA), "粘贴 m3u8 / flv 直播流地址", false)
}

private fun detectPlatform(raw: String): SourcePlatform? {
    val s = raw.trim().lowercase()
    return when {
        s.startsWith("douyu:") || s.contains("douyu.com") || s.contains("douyu.tv") -> SourcePlatform.DOUYU
        s.startsWith("huya:") || s.contains("huya.com") -> SourcePlatform.HUYA
        s.startsWith("douyin:") || s.contains("douyin.com") || s.contains("iesdouyin.com") -> SourcePlatform.DOUYIN
        s.startsWith("bilibili:") || s.contains("live.bilibili.com") || s.contains("b23.tv") || s.contains("bili2233.cn") -> SourcePlatform.BILIBILI
        s.startsWith("http://") || s.startsWith("https://") -> SourcePlatform.DIRECT
        else -> null
    }
}

private fun parseSourceInput(raw: String): Pair<SourcePlatform, String> {
    val s = raw.trim()
    if (s.isEmpty()) return SourcePlatform.BILIBILI to ""
    val lower = s.lowercase()
    return when {
        lower.startsWith("douyu:") -> SourcePlatform.DOUYU to s.substringAfter(":")
        lower.startsWith("huya:") -> SourcePlatform.HUYA to s.substringAfter(":")
        lower.startsWith("douyin:") -> SourcePlatform.DOUYIN to s.substringAfter(":")
        lower.startsWith("bilibili:") -> SourcePlatform.BILIBILI to s.substringAfter(":")
        lower.contains("douyu.com") || lower.contains("douyu.tv") -> SourcePlatform.DOUYU to s
        lower.contains("huya.com") -> SourcePlatform.HUYA to s
        lower.contains("douyin.com") || lower.contains("iesdouyin.com") -> SourcePlatform.DOUYIN to s
        lower.contains("live.bilibili.com") || lower.contains("b23.tv") || lower.contains("bili2233.cn") -> SourcePlatform.BILIBILI to s
        lower.startsWith("http://") || lower.startsWith("https://") -> SourcePlatform.DIRECT to s
        s.all { it.isDigit() } -> SourcePlatform.BILIBILI to s
        else -> SourcePlatform.DIRECT to s
    }
}

private fun composeSourceInput(platform: SourcePlatform, text: String): String {
    val t = text.trim()
    if (t.isEmpty()) return ""
    if (t.startsWith("http://", true) || t.startsWith("https://", true)) return t
    if (Regex("^[a-zA-Z]+:").containsMatchIn(t)) return t
    return when (platform) {
        SourcePlatform.DOUYU -> "douyu:$t"
        SourcePlatform.HUYA -> "huya:$t"
        SourcePlatform.DOUYIN -> "douyin:$t"
        else -> t
    }
}

private fun platformFromKey(key: String): SourcePlatform = SourcePlatform.entries.firstOrNull { it.name == key } ?: SourcePlatform.BILIBILI

private fun platformColor(key: String): Color = when (key) {
    "BILIBILI" -> Color(0xFFFB7299)
    "DOUYU" -> Color(0xFFFF9142)
    "HUYA" -> Color(0xFFFFC857)
    "DOUYIN" -> Color(0xFF36E0D0)
    else -> Color(0xFFA78BFA)
}

private fun platformShort(key: String): String = when (key) {
    "BILIBILI" -> "B站"
    "DOUYU" -> "斗鱼"
    "HUYA" -> "虎牙"
    "DOUYIN" -> "抖音"
    else -> "直链"
}

/** Compact one-line summary shown inside a collapsed source capsule, e.g. 斗鱼 · 9999. */
private fun sourceSummary(pane: PaneState): String {
    if (pane.input.isBlank()) return "未设置"
    val parsed = parseSourceInput(pane.input)
    val detail = parsed.second.ifBlank { pane.input.trim() }
    val short = if (detail.length > 26) detail.take(26) + "…" else detail
    return parsed.first.label + " · " + short
}

private val StudioScheme = darkColorScheme(
    primary = AccentIndigo,
    onPrimary = AccentInk,
    secondary = AccentCyan,
    onSecondary = AccentInk,
    background = Ink,
    onBackground = Chalk,
    surface = Panel,
    onSurface = Chalk,
    surfaceVariant = PanelRaised,
    onSurfaceVariant = Ash,
    outline = HairlineStrong,
    error = RedTally,
    onError = Ink
)

@Composable
fun DualLiveTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = StudioScheme, content = content)
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun DualLiveApp(vm: LiveViewModel, onEnterPip: () -> Unit = {}) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    PureModeSystemBars(ui.screen == Screen.PLAYER && ui.overlaysHidden && !ui.pipMode)
    if (ui.pipMode) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            PipPane(ui.pipSlot, vm, Modifier.fillMaxSize())
        }
        return
    }
    BackHandler(enabled = ui.accountLogin != null) { vm.closeAccountLogin() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .windowInsetsPadding(if (ui.screen == Screen.PLAYER && ui.accountLogin == null)
                WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout) else WindowInsets.safeDrawing)
    ) {
        when (ui.screen) {
            Screen.HOME -> {
                AuroraBackdrop()
                HomeScreen(ui, vm)
            }
            Screen.PLAYER -> PlayerScreen(ui, vm, onEnterPip)
            Screen.SETTINGS -> {
                AuroraBackdrop()
                SettingsScreen(ui, vm)
            }
        }
        ui.accountLogin?.let { login ->
            AccountLoginOverlay(login, vm)
        }
    }
}

/** Pure-video mode also tucks the system status/navigation bars away; leaving the mode (or the player) restores them. */
@Composable
private fun PureModeSystemBars(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowInsetsControllerCompat(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

/** Minimal full-bleed video surface used inside the system Picture-in-Picture window. */
@Composable
private fun PipPane(slot: Slot, vm: LiveViewModel, modifier: Modifier = Modifier) {
    Box(modifier.background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(AndroidColor.BLACK)
                    setKeepContentOnPlayerReset(true)
                }.also { vm.attachPlayerView(slot, it) }
            },
            update = { view ->
                view.player = vm.playerFor(slot)
                vm.attachPlayerView(slot, view)
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

/** Soft aurora glows and a barely-visible dot grid behind the home screen. */
@Composable
private fun AuroraBackdrop() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x526D8BFF), Color(0x146D8BFF), Color.Transparent),
                center = Offset(size.width * 0.10f, size.height * 0.02f),
                radius = size.width * 0.62f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x3D3EE0D0), Color(0x103EE0D0), Color.Transparent),
                center = Offset(size.width * 0.96f, size.height * 0.98f),
                radius = size.width * 0.58f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x1FFFB86B), Color.Transparent),
                center = Offset(size.width * 0.58f, size.height * 0.96f),
                radius = size.width * 0.36f
            )
        )
        val step = 46.dp.toPx()
        val dot = Color(0x0AFFFFFF)
        var x = step
        while (x < size.width) {
            var y = step
            while (y < size.height) {
                drawCircle(dot, radius = 1.1.dp.toPx(), center = Offset(x, y))
                y += step
            }
            x += step
        }
    }
}

// ---------------------------------------------------------------- Home

@Composable
private fun HomeScreen(ui: AppUiState, vm: LiveViewModel) {
    val scroll = rememberScrollState()
    var pictureExpanded by rememberSaveable { mutableStateOf(ui.picture.input.isBlank()) }
    val pictureFav = vm.favoriteIdFor(Slot.PICTURE)?.let { id -> ui.favorites.any { it.id == id } } == true

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF0B1115))) {
        val wide = maxWidth >= 800.dp
        val minHeight = maxHeight
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(scroll)
                .heightIn(min = minHeight)
                .padding(horizontal = if (wide) 36.dp else 18.dp, vertical = if (wide) 26.dp else 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.widthIn(max = 1120.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BrandLogo(40)
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text("同刻直播", color = Chalk, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("TONGKE LIVE", color = Ash2, fontSize = 9.sp, letterSpacing = 2.sp, maxLines = 1)
                }
                VersionPill("v${BuildConfig.VERSION_NAME}")
                Spacer(Modifier.width(10.dp))
                Row(
                    Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF152026))
                        .border(1.dp, Color(0xFF2A383E), RoundedCornerShape(12.dp)).clickable { vm.goSettings() }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = Chalk, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("设置", color = Chalk, fontSize = 12.sp, maxLines = 1)
                }
            }
            Spacer(Modifier.height(if (wide) 24.dp else 16.dp))
            if (wide) {
                Row(
                    Modifier.widthIn(max = 1120.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    TongkeHero(true, Modifier.weight(1f))
                    HomeMainCard(
                        ui = ui, vm = vm,
                        pictureExpanded = pictureExpanded,
                        pictureFav = pictureFav,
                        onPickFavorite = { fav ->
                            vm.applyFavorite(fav, Slot.PICTURE)
                            pictureExpanded = true
                        },
                        onRemoveFavorite = { id -> vm.removeFavorite(id) },
                        onTogglePicture = { pictureExpanded = !pictureExpanded },
                        onClear = { vm.clearInputs(); pictureExpanded = true },
                        modifier = Modifier.weight(1.12f)
                    )
                }
            } else {
                Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                    TongkeHero(false, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    HomeMainCard(
                        ui = ui, vm = vm,
                        pictureExpanded = pictureExpanded,
                        pictureFav = pictureFav,
                        onPickFavorite = { fav ->
                            vm.applyFavorite(fav, Slot.PICTURE)
                            pictureExpanded = true
                        },
                        onRemoveFavorite = { id -> vm.removeFavorite(id) },
                        onTogglePicture = { pictureExpanded = !pictureExpanded },
                        onClear = { vm.clearInputs(); pictureExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("仅供个人学习与观看", color = Ash2, fontSize = 11.sp, letterSpacing = 0.3.sp)
        }
    }
}

@Composable
private fun TongkeHero(wide: Boolean, modifier: Modifier = Modifier) {
    val mint = Color(0xFFA6F8DA)
    val shape = RoundedCornerShape(if (wide) 26.dp else 20.dp)
    Box(modifier.clip(shape).background(Color(0xFF11231F)).border(1.dp, Color(0xFF345047), shape)) {
        Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.linearGradient(listOf(Color(0xFF142621), Color(0xFF0D171C), Color(0xFF14292A)), end = Offset(size.width, size.height)))
            val grid = 28.dp.toPx()
            for (x in 0..(size.width / grid).toInt()) drawLine(Color(0x0EABF4DF), Offset(x * grid, 0f), Offset(x * grid, size.height))
            for (y in 0..(size.height / grid).toInt()) drawLine(Color(0x0EABF4DF), Offset(0f, y * grid), Offset(size.width, y * grid))
            val glow = Offset(size.width * .83f, size.height * .36f)
            drawRect(Brush.radialGradient(listOf(Color(0x263EF7B8), Color.Transparent), glow, size.width.coerceAtLeast(1f) * .64f))
        }
        Column(Modifier.fillMaxWidth().padding(if (wide) 28.dp else 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(mint))
                Spacer(Modifier.width(8.dp))
                Text("画面 × 解说", color = mint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.3.sp)
            }
            Spacer(Modifier.height(if (wide) 18.dp else 8.dp))
            Text(if (wide) "同一刻，\n两种视角。" else "同一刻，两种视角。", color = Color(0xFFF1FBF7),
                fontSize = if (wide) 42.sp else 24.sp, lineHeight = if (wide) 50.sp else 30.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            Text("先看主画面，想听解说时再加一路。", color = Color(0xFFAEC3BB), fontSize = 13.sp, lineHeight = 18.sp)
            if (wide) {
                Spacer(Modifier.height(26.dp))
                TongkeVisual(Modifier.fillMaxWidth().height(166.dp))
                Spacer(Modifier.height(19.dp))
                Text("B 站   /   斗鱼   /   虎牙   /   抖音", color = Color(0xFFAEC3BB), fontSize = 11.sp, letterSpacing = .6.sp)
            }
        }
    }
}

@Composable
private fun TongkeVisual(modifier: Modifier) {
    val mint = Color(0xFFA6F8DA)
    val sand = Color(0xFFFFCA89)
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width; val h = size.height
            val r = CornerRadius(15.dp.toPx())
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx())
            val main = Size(w * .72f, h * .74f)
            drawRoundRect(Brush.linearGradient(listOf(Color(0xFF25473E), Color(0xFF152723))), Offset(0f, h * .08f), main, r)
            drawRoundRect(mint.copy(alpha = .4f), Offset(0f, h * .08f), main, r, style = stroke)
            val c = Offset(w * .33f, h * .44f)
            listOf(.12f, .19f, .26f).forEach { drawCircle(mint.copy(alpha = .16f), radius = h * it, center = c, style = stroke) }
            drawPath(androidx.compose.ui.graphics.Path().apply {
                moveTo(c.x - h * .04f, c.y - h * .055f)
                lineTo(c.x + h * .065f, c.y)
                lineTo(c.x - h * .04f, c.y + h * .055f)
                close()
            }, mint)
            val overlay = Offset(w * .51f, h * .44f)
            val panel = Size(w * .48f, h * .52f)
            drawRoundRect(Brush.linearGradient(listOf(Color(0xFF3A3029), Color(0xFF211F20))), overlay, panel, r)
            drawRoundRect(sand.copy(alpha = .44f), overlay, panel, r, style = stroke)
            val values = listOf(.14f, .30f, .46f, .25f, .54f, .38f, .21f, .34f, .16f)
            values.forEachIndexed { i, v ->
                val x = overlay.x + panel.width * (.20f + i * .075f)
                val y = overlay.y + panel.height * .64f
                drawLine(sand.copy(alpha = .55f + v * .6f), Offset(x, y - panel.height * v * .5f), Offset(x, y + panel.height * v * .5f), strokeWidth = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
        }
        Text("01  /  主画面", Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 23.dp), color = mint, fontSize = 9.sp, maxLines = 1)
        Text("02  /  解说", Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 12.dp), color = sand, fontSize = 9.sp, maxLines = 1)
    }
}

@Composable
private fun BrandPanel(modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandLogo(62)
            Spacer(Modifier.width(14.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("双路直播", color = Chalk, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp, maxLines = 1)
                    Spacer(Modifier.width(8.dp))
                    VersionPill("v${BuildConfig.VERSION_NAME}")
                }
                Spacer(Modifier.height(4.dp))
                Text("单路开看，解说按需添加", color = Ash, fontSize = 13.sp, letterSpacing = 0.3.sp, maxLines = 1)
            }
        }
        Spacer(Modifier.height(28.dp))
        FeatureRow(Icons.Rounded.LiveTv, PictureWarm, "四平台直播", "B站 · 斗鱼 · 虎牙 · 抖音")
        Spacer(Modifier.height(14.dp))
        FeatureRow(Icons.Rounded.Chat, AccentCyan, "实时弹幕", "四平台弹幕，可选画面或解说间")
        Spacer(Modifier.height(14.dp))
        FeatureRow(Icons.Rounded.AutoAwesome, AccentIndigo, "智能自动对齐", "比对画面，自动延后较快一路")
        Spacer(Modifier.height(26.dp))
        MiniPreview(Modifier.fillMaxWidth())
    }
}

@Composable
private fun NarrowBrandHeader() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BrandLogo(46)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("双路直播", color = Chalk, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp, maxLines = 1)
                Spacer(Modifier.width(8.dp))
                VersionPill("v${BuildConfig.VERSION_NAME}")
            }
            Spacer(Modifier.height(2.dp))
            Text("单路开看，解说按需添加", color = Ash, fontSize = 12.sp, maxLines = 1)
        }
    }
}

@Composable
private fun BrandLogo(sizeDp: Int) {
    val shape = RoundedCornerShape((sizeDp * 0.30f).dp)
    Box(
        Modifier
            .size(sizeDp.dp)
            .shadow(14.dp, shape, clip = false)
            .clip(shape)
            .background(Brush.linearGradient(listOf(AccentIndigo, Color(0xFF7C8CFF), AccentCyan))),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size((sizeDp * 0.54f).dp)) {
            val gap = 3.dp.toPx()
            val paneW = (size.width - gap) / 2f
            val radius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx())
            drawRoundRect(color = Color(0xFF08111E), topLeft = Offset(0f, 0f), size = Size(paneW, size.height), cornerRadius = radius)
            drawRoundRect(color = Color(0xFF08111E).copy(alpha = 0.78f), topLeft = Offset(paneW + gap, 0f), size = Size(paneW, size.height), cornerRadius = radius)
            val tri = 3.2.dp.toPx()
            val cx = paneW / 2f
            val cy = size.height / 2f
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx - tri * 0.55f, cy - tri)
                lineTo(cx + tri * 0.85f, cy)
                lineTo(cx - tri * 0.55f, cy + tri)
                close()
            }
            drawPath(path, color = AccentCyan)
            val bx = paneW + gap + paneW / 2f
            drawRoundRect(color = AccentCyan.copy(alpha = 0.85f), topLeft = Offset(bx - 3.dp.toPx(), cy - 1.2.dp.toPx()), size = Size(6.dp.toPx(), 2.4.dp.toPx()), cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx()))
        }
    }
}

@Composable
private fun VersionPill(text: String) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(Color(0x1F6D8BFF))
            .border(1.dp, Color(0x336D8BFF), CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text, color = Color(0xFFAFC4FF), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp, maxLines = 1)
    }
}

@Composable
private fun FeatureRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, desc: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(tint.copy(alpha = 0.15f))
                .border(1.dp, tint.copy(alpha = 0.28f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column {
            Text(title, color = Chalk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(desc, color = Ash2, fontSize = 11.sp, maxLines = 1)
        }
    }
}

@Composable
private fun MiniPreview(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier
            .height(112.dp)
            .shadow(16.dp, shape, clip = false)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xE6141B29), Color(0xE60B1019))))
            .border(1.dp, Brush.linearGradient(listOf(Color(0x40FFFFFF), Color(0x14FFFFFF), Color(0x226D8BFF))), shape)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MiniScreen(PictureWarm, true, Modifier.weight(1f).fillMaxHeight())
        MiniScreen(CommentaryCool, false, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun MiniScreen(tint: Color, left: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.20f), Color(0xCC070B12))))
            .border(1.dp, tint.copy(alpha = 0.34f), shape)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            if (left) {
                val r = 12.dp.toPx()
                drawCircle(Color.Black.copy(alpha = 0.35f), radius = r, center = Offset(cx, cy))
                drawCircle(tint.copy(alpha = 0.9f), radius = r, center = Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx()))
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx - 3.dp.toPx(), cy - 5.dp.toPx())
                    lineTo(cx + 5.5.dp.toPx(), cy)
                    lineTo(cx - 3.dp.toPx(), cy + 5.dp.toPx())
                    close()
                }
                drawPath(p, color = tint)
            } else {
                val heights = listOf(0.28f, 0.5f, 0.78f, 0.46f, 0.66f, 0.34f)
                val barW = 3.dp.toPx()
                val gap = 3.5.dp.toPx()
                val total = heights.size * barW + (heights.size - 1) * gap
                val startX = cx - total / 2f
                heights.forEachIndexed { index, fraction ->
                    val h = size.height * 0.5f * fraction
                    drawRoundRect(
                        color = tint.copy(alpha = 0.45f + fraction * 0.45f),
                        topLeft = Offset(startX + index * (barW + gap), cy - h / 2f),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }
            // subtle bottom timeline
            drawRoundRect(
                color = Color(0x33FFFFFF),
                topLeft = Offset(10.dp.toPx(), size.height - 9.dp.toPx()),
                size = Size(size.width - 20.dp.toPx(), 2.dp.toPx()),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            )
            drawRoundRect(
                color = tint.copy(alpha = 0.8f),
                topLeft = Offset(10.dp.toPx(), size.height - 9.dp.toPx()),
                size = Size((size.width - 20.dp.toPx()) * if (left) 0.62f else 0.46f, 2.dp.toPx()),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            )
        }
    }
}

@Composable
private fun HomeMainCard(
    ui: AppUiState,
    vm: LiveViewModel,
    pictureExpanded: Boolean,
    pictureFav: Boolean,
    onPickFavorite: (FavoriteRoom) -> Unit,
    onRemoveFavorite: (String) -> Unit,
    onTogglePicture: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mint = Color(0xFFA6F8DA)
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier
            .shadow(26.dp, shape, clip = false)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF1B272B), Color(0xFF111A1F))))
            .border(1.dp, Color(0xFF34434A), shape)
            .padding(horizontal = 20.dp, vertical = 20.dp)
    ) {
        Text("开始观看", color = Chalk, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(4.dp))
        Text("输入房间号、直播链接，或选一个收藏。", color = Ash, fontSize = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(14.dp))
        SourceCapsule(Slot.PICTURE, ui.picture, pictureExpanded, onTogglePicture, Modifier.fillMaxWidth())
        AnimatedVisibility(
            visible = pictureExpanded,
            enter = expandVertically(animationSpec = tween(durationMillis = 220)) + fadeIn(animationSpec = tween(durationMillis = 180)),
            exit = shrinkVertically(animationSpec = tween(durationMillis = 200)) + fadeOut(animationSpec = tween(durationMillis = 120))
        ) {
            key(Slot.PICTURE) {
                SourceEditor(
                    slot = Slot.PICTURE,
                    pane = ui.picture,
                    kind = ui.pictureKind,
                    vm = vm,
                    isFavorite = pictureFav,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        }
        val error = ui.homeError
        if (error != null) {
            Spacer(Modifier.height(12.dp))
            HomeError(error)
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val btnShape = RoundedCornerShape(16.dp)
            Row(
                Modifier
                    .weight(1f)
                    .height(54.dp)
                    .shadow(12.dp, btnShape, clip = false)
                    .clip(btnShape)
                    .background(mint)
                    .clickable {
                        if (ui.picture.input.isBlank() && !pictureExpanded) onTogglePicture()
                        vm.startWatching()
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = AccentInk, modifier = Modifier.size(23.dp))
                Spacer(Modifier.width(7.dp))
                Text("进入直播间", color = AccentInk, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.3.sp, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .height(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onClear() }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("清空地址", color = Ash, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF34434A)))
        Spacer(Modifier.height(10.dp))
        FavoritesBar(ui.favorites, onPickFavorite, onRemoveFavorite)
    }
}

@Composable
private fun HomeError(message: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(RedTally.copy(alpha = 0.10f))
            .border(1.dp, RedTally.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = RedTally, modifier = Modifier.padding(top = 1.dp).size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(message, color = RedSoft, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

// ---------------------------------------------------------------- Favorites toolbar

@Composable
private fun FavoritesBar(
    favorites: List<FavoriteRoom>,
    onPick: (FavoriteRoom) -> Unit,
    onRemove: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(AmberDrift.copy(alpha = 0.16f))
                    .border(1.dp, AmberDrift.copy(alpha = 0.30f), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Star, contentDescription = null, tint = AmberDrift, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text("收藏栏", color = Chalk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp, maxLines = 1)
            Spacer(Modifier.width(8.dp))
            Text(
                if (favorites.isEmpty()) "还没有收藏" else favorites.size.toString() + " 个",
                color = Ash2,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text("点收藏即可填入", color = Ash2, fontSize = 11.sp, maxLines = 1)
        }
        if (favorites.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                favorites.forEach { fav ->
                    FavoriteChip(fav = fav, onClick = { onPick(fav) }, onRemove = { onRemove(fav.id) })
                }
            }
        }
    }
}

@Composable
private fun FavoriteChip(fav: FavoriteRoom, onClick: () -> Unit, onRemove: () -> Unit) {
    val color = platformColor(fav.platform)
    Row(
        Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xD90D121B))
            .border(1.dp, color.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(start = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(platformShort(fav.platform), color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Spacer(Modifier.width(6.dp))
        Text(
            fav.streamerName ?: fav.label,
            color = Chalk,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 170.dp)
        )
        Spacer(Modifier.width(2.dp))
        Box(
            Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "移除收藏", tint = Ash, modifier = Modifier.size(13.dp))
        }
    }
}

// ---------------------------------------------------------------- Source capsules + editor

@Composable
private fun SourceCapsule(
    slot: Slot,
    pane: PaneState,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasSource = pane.input.isNotBlank()
    val summary = sourceSummary(pane)
    val toggleLabel = (if (expanded) "收起" else "展开") + slot.title
    val theme = slotTheme(slot)
    val shape = RoundedCornerShape(17.dp)
    val fill = if (expanded) {
        Brush.linearGradient(listOf(theme.copy(alpha = 0.22f), Color(0xF2141B29)))
    } else {
        Brush.linearGradient(listOf(Color(0xF2141B29), Color(0xF20C111B)))
    }
    val borderColor = when {
        expanded -> theme.copy(alpha = 0.60f)
        hasSource -> theme.copy(alpha = 0.30f)
        else -> Hairline
    }
    Row(
        modifier
            .height(60.dp)
            .then(if (expanded) Modifier.shadow(12.dp, shape, clip = false) else Modifier)
            .clip(shape)
            .background(fill)
            .border(1.dp, borderColor, shape)
            .clickable(onClickLabel = toggleLabel) { onToggle() }
            .padding(start = 10.dp, end = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(theme.copy(alpha = 0.16f))
                .border(1.dp, theme.copy(alpha = 0.28f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (slot == Slot.PICTURE) Icons.Rounded.Tv else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = null,
                tint = theme,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(slot.title, color = Chalk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (hasSource) theme else Color.Transparent)
                        .border(1.dp, if (hasSource) theme else Ash2, CircleShape)
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                summary,
                color = if (hasSource) theme.copy(alpha = 0.92f) else Ash2,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Color(0x12FFFFFF)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = toggleLabel,
                tint = if (expanded) theme else Ash,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun SourceEditor(
    slot: Slot,
    pane: PaneState,
    kind: String,
    vm: LiveViewModel,
    isFavorite: Boolean,
    modifier: Modifier = Modifier
) {
    val demo = if (slot == Slot.PICTURE) DEMO_STREAM_PICTURE else DEMO_STREAM_COMMENTARY
    val clipboard = LocalClipboardManager.current
    val initial = remember { if (pane.input.isNotBlank()) parseSourceInput(pane.input) else platformFromKey(kind) to "" }
    var platform by remember { mutableStateOf(initial.first) }
    var text by remember { mutableStateOf(initial.second) }
    var lastSent by remember { mutableStateOf(pane.input) }
    var pasteHint by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pane.input, kind) {
        if (pane.input != lastSent) {
            if (pane.input.isNotBlank()) {
                val parsed = parseSourceInput(pane.input)
                platform = parsed.first
                text = parsed.second
            } else {
                platform = platformFromKey(kind)
                text = ""
            }
            lastSent = pane.input
            pasteHint = null
        } else {
            val fromKind = platformFromKey(kind)
            if (fromKind != platform) platform = fromKind
        }
    }

    fun push(newPlatform: SourcePlatform, newText: String) {
        platform = newPlatform
        text = newText
        val canonical = composeSourceInput(newPlatform, newText)
        lastSent = canonical
        vm.setSourceKind(slot, newPlatform.name)
        vm.setInput(slot, canonical)
    }

    val canFavorite = pane.input.isNotBlank()
    val shape = RoundedCornerShape(18.dp)
    val theme = slotTheme(slot)

    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xF20C121C), Color(0xF2080C14))))
            .border(1.dp, HairlineStrong, shape)
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(theme))
            Spacer(Modifier.width(7.dp))
            Text(slot.title + "来源", color = Chalk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Spacer(Modifier.width(8.dp))
            Text(
                slot.subtitle,
                color = Ash2,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SourcePlatform.entries.forEach { item ->
                PlatformPill(
                    item = item,
                    selected = item == platform,
                    onClick = {
                        pasteHint = null
                        push(item, text)
                    }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { newText ->
                pasteHint = null
                var newPlatform = platform
                val trimmed = newText.trim()
                if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) || trimmed.contains(".com", true) || trimmed.contains("b23.tv", true)) {
                    detectPlatform(trimmed)?.let { detected ->
                        if (detected != SourcePlatform.DIRECT) newPlatform = detected
                    }
                }
                push(newPlatform, newText)
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            singleLine = true,
            placeholder = {
                Text(platform.hint, color = Ash2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            leadingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 10.dp)) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(platform.accent.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(platform.label, color = platform.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Spacer(Modifier.width(2.dp))
                }
            },
            trailingIcon = {
                if (text.isNotEmpty()) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).clickable {
                            pasteHint = null
                            push(platform, "")
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "清空输入", tint = Ash, modifier = Modifier.size(16.dp))
                    }
                }
            },
            shape = RoundedCornerShape(14.dp),
            textStyle = TextStyle(color = Chalk, fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (platform.numeric && !text.startsWith("http", true)) KeyboardType.Number else KeyboardType.Uri,
                imeAction = ImeAction.Done
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Chalk,
                unfocusedTextColor = Chalk,
                cursorColor = platform.accent,
                focusedBorderColor = platform.accent.copy(alpha = 0.85f),
                unfocusedBorderColor = HairlineStrong,
                focusedContainerColor = Color(0xFF070B12),
                unfocusedContainerColor = Color(0xFF070B12),
                focusedPlaceholderColor = Ash2,
                unfocusedPlaceholderColor = Ash2,
                focusedTrailingIconColor = Ash,
                unfocusedTrailingIconColor = Ash,
                focusedLeadingIconColor = platform.accent,
                unfocusedLeadingIconColor = platform.accent
            )
        )
        val hint = pasteHint
        if (hint != null) {
            Spacer(Modifier.height(5.dp))
            val warn = hint.contains("没有") || hint.contains("无法")
            Text(
                hint,
                color = if (warn) AmberDrift else Ash,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 2.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            QuietActionButton(
                onClick = {
                    try {
                        val clip = clipboard.getText()?.text?.trim().orEmpty()
                        if (clip.isEmpty()) {
                            pasteHint = "剪贴板里没有文字"
                        } else {
                            val detected = detectPlatform(clip)
                            val target = when {
                                detected != null -> detected
                                clip.all { it.isDigit() } && platform == SourcePlatform.DIRECT -> SourcePlatform.BILIBILI
                                else -> platform
                            }
                            pasteHint = if (detected != null) "已识别为 " + detected.label + " 链接" else "已粘贴"
                            push(target, clip)
                        }
                    } catch (_: Exception) {
                        pasteHint = "无法读取剪贴板，请长按输入框粘贴"
                    }
                }
            ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = Chalk, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text("粘贴", color = Chalk, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
            Spacer(Modifier.width(6.dp))
            QuietActionButton(onClick = {
                pasteHint = null
                push(SourcePlatform.DIRECT, demo)
            }) {
                Text("填入测试直链", color = Chalk, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
            Spacer(Modifier.weight(1f))
            FavoriteButton(
                isFavorite = isFavorite,
                enabled = canFavorite,
                onClick = { vm.toggleFavorite(slot) }
            )
        }
    }
}

@Composable
private fun PlatformPill(item: SourcePlatform, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(if (selected) item.accent.copy(alpha = 0.20f) else Color(0x0FFFFFFF))
            .border(1.dp, if (selected) item.accent.copy(alpha = 0.65f) else Color(0x12FFFFFF), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(item.accent))
        Spacer(Modifier.width(5.dp))
        Text(
            item.label,
            color = if (selected) item.accent else Ash,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun QuietActionButton(onClick: () -> Unit, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) Color(0x14FFFFFF) else Color(0x08FFFFFF))
            .border(1.dp, if (enabled) Color(0x18FFFFFF) else Color(0x0AFFFFFF), RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun FavoriteButton(isFavorite: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val fill = when {
        isFavorite -> AmberDrift.copy(alpha = 0.18f)
        enabled -> Color(0x14FFFFFF)
        else -> Color(0x08FFFFFF)
    }
    val border = when {
        isFavorite -> AmberDrift.copy(alpha = 0.65f)
        enabled -> Color(0x1AFFFFFF)
        else -> Color(0x0AFFFFFF)
    }
    val textColor = when {
        isFavorite -> AmberDrift
        enabled -> Chalk
        else -> Ash2
    }
    val iconTint = when {
        isFavorite -> AmberDrift
        enabled -> AmberDrift
        else -> Ash2
    }
    Row(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(fill)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            if (isFavorite) "已收藏" else "收藏",
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

// ---------------------------------------------------------------- Platform accounts

private fun accountAccent(platform: AccountPlatform): Color = when (platform) {
    AccountPlatform.HUYA -> Color(0xFFFFC857)
    AccountPlatform.DOUYU -> Color(0xFFFF9142)
    AccountPlatform.BILIBILI -> Color(0xFFFB7299)
}

@Composable
private fun AccountActionButton(label: String, tint: Color, filled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = if (filled) 0.18f else 0.08f))
            .border(1.dp, tint.copy(alpha = if (filled) 0.65f else 0.28f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = tint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun AccountRow(platform: AccountPlatform, account: AccountUiState, vm: LiveViewModel) {
    val accent = accountAccent(platform)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Text(platform.badge, color = accent, fontSize = 15.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(platform.displayName, color = Chalk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (account.loggedIn) {
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "已登录",
                        color = GreenLock,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(GreenLock.copy(alpha = 0.12f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                if (account.loggedIn) "${account.displayName ?: "已登录账号"} · 高清画质已解锁"
                else "未登录 · 登录后解锁更高清晰度",
                color = if (account.loggedIn) Ash else Ash2,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (account.loggedIn) {
            AccountActionButton("切换", accent, filled = false) { vm.startAccountLogin(platform) }
            Spacer(Modifier.width(7.dp))
            AccountActionButton("退出", RedSoft, filled = false) { vm.logoutAccount(platform) }
        } else {
            AccountActionButton("登录", accent, filled = true) { vm.startAccountLogin(platform) }
        }
    }
}

// 虎牙官方登录页是一个只接受宿主 postMessage 初始化的 iframe 组件；直接打开会是空白。
// 在官方页面自身上下文里发送同源初始化消息，让页面正常显示账号密码/短信登录。
private const val HUYA_LOGIN_BOOTSTRAP =
    """(function(){window.postMessage(JSON.stringify({origin:"udbSdkWeb",fnName:"login",opt:{embedDom:true,appid:"5002",domain:"huya.com",pageUrl:location.href,pageReferrerUrl:document.referrer,domainList:"",protocol:"https",noQrLogin:false,noThirdLogin:false}}),"*");})()"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun AccountLoginOverlay(login: AccountLoginUi, vm: LiveViewModel) {
    val accent = accountAccent(login.platform)
    LaunchedEffect(login.platform) {
        while (true) {
            delay(650)
            vm.pollAccountLogin()
            val current = vm.ui.value.accountLogin
            if (current == null || current.loggedIn || current.failed) break
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .imePadding()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0x14FFFFFF))
                    .clickable { vm.closeAccountLogin() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "返回设置", tint = Chalk, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${login.platform.displayName}账号登录", color = Chalk, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("官方页面 · 会话仅保存在本机", color = Ash2, fontSize = 11.sp, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            if (login.loggedIn || login.failed) {
                AccountActionButton("完成", if (login.loggedIn) GreenLock else RedSoft, filled = true) { vm.closeAccountLogin() }
            } else {
                Row(
                    Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.10f))
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (login.saving) "正在保存…" else "等待登录", color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (login.failed) RedSoft.copy(alpha = 0.10f) else accent.copy(alpha = 0.08f))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (login.loggedIn) Icons.Rounded.Lock else Icons.Rounded.Info,
                contentDescription = null,
                tint = if (login.loggedIn) GreenLock else if (login.failed) RedSoft else accent,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(login.statusText, color = if (login.loggedIn) GreenLock else Chalk, fontSize = 11.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.height(10.dp))
        if (login.loggedIn || login.failed) {
            Column(
                Modifier.fillMaxWidth().weight(1f).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    Modifier.size(78.dp).clip(CircleShape).background(if (login.loggedIn) Color(0x1F4ADE80) else Color(0x1FF87171)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (login.loggedIn) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (login.loggedIn) GreenLock else RedSoft,
                        modifier = Modifier.size(42.dp)
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    if (login.loggedIn) "登录成功，高清画质已解锁" else "登录没有完成",
                    color = Chalk, fontSize = 20.sp, fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (login.loggedIn) {
                        "${login.platform.displayName}会话已加密保存在本机。返回设置后重新解析直播，将优先使用该账号可用的更高清晰度。"
                    } else {
                        "官方页面没有返回完整的登录会话，请检查网络后重新尝试。原有账号不会被这次登录影响。"
                    },
                    color = Ash2, fontSize = 13.sp, lineHeight = 21.sp
                )
                Spacer(Modifier.height(22.dp))
                AccountActionButton(
                    if (login.loggedIn) "完成" else "返回设置",
                    if (login.loggedIn) GreenLock else accent,
                    filled = true
                ) { vm.closeAccountLogin() }
            }
        } else AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(AndroidColor.WHITE)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.setSupportZoom(true)
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    settings.userAgentString = DESKTOP_UA
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    settings.setSupportMultipleWindows(false)
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    val cookieManager = CookieManager.getInstance()
                    cookieManager.setAcceptCookie(true)
                    cookieManager.setAcceptThirdPartyCookies(this, true)
                    webChromeClient = WebChromeClient()
                    var huyaWidgetBooted = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val scheme = request.url.scheme?.lowercase()
                            return scheme != "http" && scheme != "https"
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            if (!huyaWidgetBooted && login.platform == AccountPlatform.HUYA &&
                                url?.startsWith("https://aq.huya.com/p/udb_login.html") == true
                            ) {
                                huyaWidgetBooted = true
                                view.evaluateJavascript(HUYA_LOGIN_BOOTSTRAP, null)
                            }
                            vm.pollAccountLogin()
                        }
                    }
                    loadUrl(login.platform.loginUrl)
                }
            },
            onRelease = { webView ->
                webView.stopLoading()
                webView.removeAllViews()
                webView.destroy()
            }
        )
    }
}

// ---------------------------------------------------------------- Settings

private enum class SettingsSection(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val tint: Color) {
    ACCOUNTS("账号与画质", Icons.Rounded.Lock, AccentCyan),
    PLAYBACK("播放设置", Icons.Rounded.PlayArrow, PictureWarm),
    DANMAKU("弹幕设置", Icons.Rounded.Chat, AccentCyan),
    FAVORITES("收藏管理", Icons.Rounded.Star, AmberDrift),
    ABOUT("关于", Icons.Rounded.LiveTv, AccentIndigo)
}

@Composable
private fun SettingsScreen(ui: AppUiState, vm: LiveViewModel) {
    var section by rememberSaveable { mutableStateOf(SettingsSection.ACCOUNTS) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 760.dp
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = if (wide) 30.dp else 10.dp, vertical = if (wide) 22.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 1120.dp).fillMaxWidth().weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(QuietFill)
                            .border(1.dp, HairlineStrong, CircleShape)
                            .clickable { vm.goHome() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = Chalk, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("设置", color = Chalk, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.4.sp, maxLines = 1)
                        Spacer(Modifier.height(2.dp))
                        Text("账号、播放、弹幕偏好与收藏管理", color = Ash, fontSize = 12.sp, maxLines = 1)
                    }
                    VersionPill("v${BuildConfig.VERSION_NAME}")
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(if (wide) 16.dp else 8.dp)) {
                    SettingsNavigation(section, { section = it }, wide)
                    key(section) {
                        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                            SettingsSectionContent(section, ui, vm)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsNavigation(active: SettingsSection, onSelect: (SettingsSection) -> Unit, wide: Boolean) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.width(if (wide) 190.dp else 82.dp).fillMaxHeight().clip(shape)
            .background(Color(0xF2141B29)).border(1.dp, Hairline, shape)
            .verticalScroll(rememberScrollState()).selectableGroup().padding(if (wide) 10.dp else 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SettingsSection.entries.forEach { section ->
            val selected = section == active
            val tint = if (selected) section.tint else Ash
            val rowShape = RoundedCornerShape(11.dp)
            val item = Modifier.fillMaxWidth().heightIn(min = if (wide) 46.dp else 56.dp).clip(rowShape)
                .background(if (selected) section.tint.copy(alpha = .14f) else Color.Transparent)
                .selectable(selected = selected, role = Role.Tab) { onSelect(section) }
            if (wide) {
                Row(item.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(section.icon, null, Modifier.size(18.dp), tint = tint)
                    Spacer(Modifier.width(10.dp))
                    Text(section.title, color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Column(item.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(section.icon, null, Modifier.size(17.dp), tint = tint)
                    Text(section.title, color = tint, fontSize = 10.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionContent(section: SettingsSection, ui: AppUiState, vm: LiveViewModel) {
    when (section) {
        SettingsSection.ACCOUNTS ->
                SettingsCard("账号与画质", Icons.Rounded.Lock, AccentCyan) {
                    Column(Modifier.fillMaxWidth()) {
                        Text("登录后可解锁平台支持的高清晰度。账号登录在官方网页完成，退出登录或切换账号后恢复未登录档位。", color = Ash2, fontSize = 11.sp, lineHeight = 16.sp)
                        Spacer(Modifier.height(6.dp))
                        AccountPlatform.entries.forEachIndexed { index, platform ->
                            if (index > 0) {
                                Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
                            }
                            AccountRow(platform, ui.accounts[platform] ?: AccountUiState(platform), vm)
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = Ash2, modifier = Modifier.padding(top = 1.dp).size(13.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("会话 Cookie 使用 Android Keystore 加密保存在本机，仅用于向对应平台请求播放地址和媒体流；不会写入日志或上传到其他服务器。", color = Ash2, fontSize = 10.sp, lineHeight = 15.sp)
                        }
                    }
                }

        SettingsSection.PLAYBACK ->
                SettingsCard("播放设置", Icons.Rounded.PlayArrow, PictureWarm) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("清晰度偏好", color = Chalk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Spacer(Modifier.height(3.dp))
                                Text("实际可选清晰度来自直播间链接；播放页每路画面可单独切换", color = Ash2, fontSize = 11.sp, lineHeight = 16.sp)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                Triple("AUTO", "自动（最高可用）", "默认优先最高可用清晰度"),
                                Triple("MEDIUM", "均衡", "优先超清 / 高清等中等清晰度"),
                                Triple("LOW", "省流", "优先流畅 / 标清等低码率清晰度")
                            ).forEach { (key, label, desc) ->
                                val selected = ui.settings.preferredQuality == key
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) AccentIndigo.copy(alpha = 0.22f) else Color(0x0FFFFFFF))
                                        .border(1.dp, if (selected) AccentIndigo.copy(alpha = 0.75f) else Color(0x14FFFFFF), RoundedCornerShape(14.dp))
                                        .clickable { vm.setPreferredQuality(key) }
                                        .padding(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(if (selected) AccentIndigo else Color.Transparent)
                                                .border(1.dp, if (selected) AccentIndigo else Ash2, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selected) Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFDDE5FF)))
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text(label, color = if (selected) Color(0xFFC7D3FF) else Ash, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Text(desc, color = if (selected) Ash else Ash2, fontSize = 10.sp, lineHeight = 14.sp, maxLines = 2)
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AccentCyan.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Chat, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(17.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("弹幕默认开启", color = Chalk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Spacer(Modifier.height(2.dp))
                                Text("进入直播间时自动显示，与弹幕开关同步", color = Ash2, fontSize = 11.sp, maxLines = 1)
                            }
                            Spacer(Modifier.width(12.dp))
                            SettingsToggle(checked = ui.settings.danmakuDefaultOn) { vm.setDanmakuDefault(!ui.settings.danmakuDefaultOn) }
                        }
                        Spacer(Modifier.height(14.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AccentIndigo.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Fullscreen, contentDescription = null, tint = Color(0xFFAFC4FF), modifier = Modifier.size(17.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("单击画面隐藏浮层", color = Chalk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Spacer(Modifier.height(2.dp))
                                Text("播放时轻点画面隐藏顶栏、底部浮动控制栏与状态栏，弹幕保持显示并继续滚动；再点一次恢复", color = Ash2, fontSize = 11.sp, maxLines = 2, lineHeight = 15.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            SettingsToggle(checked = ui.settings.tapToHideOverlays) { vm.setTapToHideOverlays(!ui.settings.tapToHideOverlays) }
                        }
                    }
                }

        SettingsSection.DANMAKU ->
                SettingsCard("弹幕设置", Icons.Rounded.Chat, AccentCyan) {
                    DanmakuSettingsContent(ui, vm)
                }

        SettingsSection.FAVORITES ->
                SettingsCard("收藏管理", Icons.Rounded.Star, AmberDrift) {
                    FavoriteSettingsContent(ui, vm)
                }

        SettingsSection.ABOUT ->
                SettingsCard("关于双路直播", Icons.Rounded.LiveTv, AccentIndigo) {
                    Column(Modifier.fillMaxWidth()) {
                        AboutRow("版本", BuildConfig.VERSION_NAME)
                        AboutRow("功能", "四平台直播与弹幕 · 账号高清解锁 · 自动对齐")
                        AboutRow("账号", "虎牙 / 斗鱼 / B站 · 官方网页登录，会话加密保存本机")
                        AboutRow("设备", "华为 MatePad 11 · HarmonyOS 4.2")
                        AboutRow("说明", "仅供个人学习与观看")
                    }
                }
    }
}

@Composable
private fun FavoriteSettingsContent(ui: AppUiState, vm: LiveViewModel) {
    var clearAll by remember { mutableStateOf(false) }
    var remove by remember { mutableStateOf<FavoriteRoom?>(null) }
    val favorites = ui.favorites
    if (favorites.isEmpty()) {
        Text("暂无收藏", color = Chalk, fontSize = 14.sp)
        Text("在首页填写直播间后，点收藏即可添加。", color = Ash2, fontSize = 12.sp)
        return
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("${favorites.size} 个直播间", color = Ash, fontSize = 12.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = { clearAll = true }) { Text("清空收藏", color = RedSoft, fontSize = 12.sp) }
    }
    if (favorites.any { it.platform != "DIRECT" && it.streamerName.isNullOrBlank() }) {
        TextButton(onClick = vm::refreshFavoriteMetadata, enabled = !ui.favoriteMetadataRefreshing) {
            Text(if (ui.favoriteMetadataRefreshing) "正在获取主播名…" else "获取缺失的主播名", fontSize = 12.sp)
        }
    }
    favorites.forEach { room ->
        key(room.id) {
            val platform = when (room.platform) {
                "BILIBILI" -> "B站"
                "DOUYU" -> "斗鱼"
                "HUYA" -> "虎牙"
                "DOUYIN" -> "抖音"
                else -> "直播直链"
            }
            val name = room.streamerName ?: if (room.platform == "DIRECT") "直播直链" else "主播名暂未获取"
            val title = room.streamTitle?.takeIf { it != room.streamerName }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Text(name, color = Chalk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                Text(
                    if (room.platform == "DIRECT") room.room else "$platform · 房间 ${room.room}",
                    color = AmberDrift, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                if (title != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(title, color = Ash, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Row {
                    TextButton(onClick = { vm.goHome(); vm.applyFavorite(room, Slot.PICTURE) }) {
                        Text("填入画面", color = AccentCyan, fontSize = 12.sp)
                    }
                    TextButton(onClick = { remove = room }) { Text("移除", color = Ash, fontSize = 12.sp) }
                }
            }
        }
    }
    val pending = remove
    if (clearAll || pending != null) {
        val dismiss = { clearAll = false; remove = null }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text(if (clearAll) "清空全部收藏？" else "移除这条收藏？") },
            text = { Text(if (clearAll) "将移除保存在本机的 ${favorites.size} 个收藏。" else "只会移除收藏，不影响已经填入的直播间。") },
            confirmButton = { TextButton(onClick = {
                if (clearAll) vm.clearFavorites() else pending?.let { vm.removeFavorite(it.id) }
                dismiss()
            }) { Text(if (clearAll) "确认清空" else "确认移除") } },
            dismissButton = { TextButton(onClick = dismiss) { Text("取消") } }
        )
    }
}

@Composable
private fun SettingsCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(16.dp, shape, clip = false)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xF2141B29), Color(0xF20D121C))))
            .border(1.dp, Brush.linearGradient(listOf(Color(0x38FFFFFF), Color(0x12FFFFFF), tint.copy(alpha = 0.18f))), shape)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(tint.copy(alpha = 0.16f))
                    .border(1.dp, tint.copy(alpha = 0.28f), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(title, color = Chalk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun SettingsToggle(checked: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(CircleShape)
            .background(if (checked) AccentCyan.copy(alpha = 0.32f) else Color(0x14FFFFFF))
            .border(1.dp, if (checked) AccentCyan.copy(alpha = 0.75f) else HairlineStrong, CircleShape)
            .clickable(onClick = onClick)
            .padding(4.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(if (checked) AccentCyan else Ash)
        )
    }
}

@Composable
private fun danmakuSliderColors() = SliderDefaults.colors(
    thumbColor = AccentCyan,
    activeTrackColor = AccentCyan,
    inactiveTrackColor = Color(0x26FFFFFF),
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent
)

@Composable
private fun DanmakuSliderRow(
    title: String,
    valueText: String,
    hint: String,
    value: Float,
    min: Float,
    max: Float,
    steps: Int,
    onChange: (Float) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Chalk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Text(hint, color = Ash2, fontSize = 11.sp, lineHeight = 15.sp, maxLines = 2)
            }
            Spacer(Modifier.width(8.dp))
            Text(valueText, color = AccentCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = min..max,
            steps = steps,
            modifier = Modifier.fillMaxWidth(),
            colors = danmakuSliderColors()
        )
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Text(label, color = Ash2, fontSize = 12.sp, modifier = Modifier.width(52.dp), maxLines = 1)
        Spacer(Modifier.width(8.dp))
        Text(value, color = Ash, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f))
    }
}

// ---------------------------------------------------------------- Player

private enum class LiveLayout(val label: String) {
    SPLIT("并排分屏"), PICTURE_MAIN("画面大窗 · 解说小窗"), COMMENTARY_MAIN("解说大窗 · 画面小窗")
}

@Composable
private fun PlayerScreen(ui: AppUiState, vm: LiveViewModel, onEnterPip: () -> Unit = {}) {
    var showCommentaryDialog by remember { mutableStateOf(false) }
    var showDanmakuPanel by remember { mutableStateOf(false) }
    val showCommentary = ui.commentaryActive && ui.picture.input.isNotBlank() && ui.commentary.input.isNotBlank()
    val primarySlot = if (ui.picture.input.isNotBlank()) Slot.PICTURE else Slot.COMMENTARY
    var layout by rememberSaveable { mutableStateOf(LiveLayout.SPLIT) }
    val cropScope = rememberCoroutineScope()
    val context = LocalView.current.context
    var cropFrame by remember(showCommentary, ui.commentary.input) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var crop by remember(showCommentary, ui.commentary.input) { mutableStateOf<Rect?>(null) }
    var sourceAspect by remember { mutableStateOf(16f / 9f) }
    val floatingMain = if (!showCommentary) null else when (layout) {
        LiveLayout.SPLIT -> null
        LiveLayout.PICTURE_MAIN -> Slot.PICTURE
        LiveLayout.COMMENTARY_MAIN -> Slot.COMMENTARY
    }
    val mode = ui.settings.danmakuDisplayMode
    val across = showCommentary && mode == DanmakuDisplayMode.ACROSS
    val pictureFeed = when {
        !ui.danmakuEnabled || across -> null
        showCommentary && mode == DanmakuDisplayMode.INDEPENDENT -> vm.pictureDanmakuMessages
        else -> vm.danmakuMessages
    }
    val commentaryFeed = when {
        !ui.danmakuEnabled || !showCommentary -> null
        mode == DanmakuDisplayMode.INDEPENDENT -> vm.commentaryDanmakuMessages
        mode == DanmakuDisplayMode.SHARED -> vm.danmakuMessages
        else -> null
    }
    var alignmentNotice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(showCommentary, ui.alignmentBusy, ui.alignmentStatus) {
        alignmentNotice = ui.alignmentStatus.takeIf { showCommentary && !ui.alignmentBusy && it.isNotBlank() }
        if (alignmentNotice != null) {
            delay(3600)
            alignmentNotice = null
        }
    }
    // 抽屉打开时系统返回键只关闭抽屉，不退出播放页。
    BackHandler(enabled = showDanmakuPanel) { showDanmakuPanel = false }
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF080B12), Color(0xFF04060A))))) {
        val wide = maxWidth >= 840.dp && maxWidth > maxHeight
        val singleRowBar = maxWidth >= 960.dp
        val pipTarget = floatingMain ?: if (showCommentary && !ui.picture.isPlaying && ui.commentary.isPlaying) Slot.COMMENTARY else primarySlot
        val pipEnabled = ui.picture.input.isNotBlank() || ui.commentary.input.isNotBlank()
        val hide = ui.overlaysHidden
        val tapEnabled = ui.settings.tapToHideOverlays
        val gap = if (wide) 8.dp else 6.dp
        // 固定外边距：浮层只是叠加在视频上，显示/隐藏浮层不会改变视频区域与弹幕轨道。
        val outerH = if (wide) 12.dp else 8.dp
        val outerV = if (wide) 10.dp else 8.dp
        val topLabelInset = if (hide) 8.dp else if (singleRowBar) 60.dp else 102.dp
        val danmakuTopPad = if (singleRowBar) 62.dp else 104.dp
        val screenWidth = maxWidth
        if (floatingMain != null) {
            PaneView(
                floatingMain, if (floatingMain == Slot.PICTURE) ui.picture else ui.commentary, vm,
                Modifier.fillMaxSize(),
                danmakuFeed = if (floatingMain == Slot.PICTURE) pictureFeed else commentaryFeed,
                danmakuSettings = ui.settings,
                overlaysHidden = hide, tapToHideEnabled = tapEnabled, onVideoTap = { vm.toggleOverlays() },
                topLabelInset = topLabelInset, danmakuTopPad = danmakuTopPad, immersive = true
            )
        } else Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = outerH, vertical = outerV)
        ) {
            if (!showCommentary) {
                // 单直播间模式：只渲染主画面，不创建也不显示解说分屏。
                val pane = if (primarySlot == Slot.PICTURE) ui.picture else ui.commentary
                PaneView(
                    primarySlot, pane, vm, Modifier.fillMaxWidth().weight(1f),
                    danmakuFeed = pictureFeed,
                    danmakuSettings = ui.settings,
                    overlaysHidden = hide, tapToHideEnabled = tapEnabled, onVideoTap = { vm.toggleOverlays() },
                    topLabelInset = topLabelInset, danmakuTopPad = danmakuTopPad
                )
            } else if (wide) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    PaneView(
                        Slot.PICTURE, ui.picture, vm, Modifier.weight(1f).fillMaxHeight(),
                        danmakuFeed = pictureFeed,
                        danmakuSettings = ui.settings,
                        overlaysHidden = hide, tapToHideEnabled = tapEnabled, onVideoTap = { vm.toggleOverlays() },
                        topLabelInset = topLabelInset, danmakuTopPad = danmakuTopPad
                    )
                    PaneView(
                        Slot.COMMENTARY, ui.commentary, vm, Modifier.weight(1f).fillMaxHeight(),
                        danmakuFeed = commentaryFeed,
                        danmakuSettings = ui.settings,
                        overlaysHidden = hide, tapToHideEnabled = tapEnabled, onVideoTap = { vm.toggleOverlays() },
                        topLabelInset = topLabelInset, danmakuTopPad = danmakuTopPad
                    )
                }
            } else {
                Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(gap)) {
                    PaneView(
                        Slot.PICTURE, ui.picture, vm, Modifier.fillMaxWidth().weight(1f),
                        danmakuFeed = pictureFeed,
                        danmakuSettings = ui.settings,
                        overlaysHidden = hide, tapToHideEnabled = tapEnabled, onVideoTap = { vm.toggleOverlays() },
                        topLabelInset = topLabelInset, danmakuTopPad = danmakuTopPad
                    )
                    PaneView(
                        Slot.COMMENTARY, ui.commentary, vm, Modifier.fillMaxWidth().weight(1f),
                        danmakuFeed = commentaryFeed,
                        danmakuSettings = ui.settings,
                        overlaysHidden = hide, tapToHideEnabled = tapEnabled, onVideoTap = { vm.toggleOverlays() },
                        topLabelInset = topLabelInset, danmakuTopPad = danmakuTopPad
                    )
                }
            }
        }
        if (across && ui.danmakuEnabled) {
            // 一个画布覆盖两个窗格及中间缝隙；同一条弹幕不在分隔线处重建或截断。
            PlayerDanmaku(
                feed = vm.danmakuMessages,
                settings = ui.settings,
                modifier = Modifier.matchParentSize().padding(
                    start = outerH, end = outerH, top = outerV + danmakuTopPad, bottom = outerV + 72.dp
                )
            )
        }
        if (floatingMain != null) {
            val inset = if (floatingMain == Slot.PICTURE) Slot.COMMENTARY else Slot.PICTURE
            val selected = crop.takeIf { inset == Slot.COMMENTARY }
            FloatingLiveWindow(inset.title, showChrome = !hide, modifier = Modifier.matchParentSize(),
                aspectRatio = selected?.let { sourceAspect * it.width / it.height } ?: (16f / 9f)) { bounds ->
                key(inset) {
                    PaneView(
                        inset, if (inset == Slot.PICTURE) ui.picture else ui.commentary, vm, bounds,
                        danmakuFeed = if (selected != null) null else if (inset == Slot.PICTURE) pictureFeed else commentaryFeed,
                        crop = selected,
                        danmakuSettings = ui.settings,
                        overlaysHidden = hide, tapToHideEnabled = tapEnabled, onVideoTap = { vm.toggleOverlays() },
                        compact = true, topLabelInset = 0.dp, danmakuTopPad = 22.dp
                    )
                }
            }
        }
        // 顶栏叠加在视频上方；隐藏浮层时与底部浮动控制栏一起隐藏。
        if (!hide) {
            PlayerTopBar(
                ui, vm, wide = wide, singleRow = singleRowBar, showCommentary = showCommentary,
                layout = layout, onLayoutChange = { layout = it },
                hasCrop = crop != null, onResetCrop = { crop = null },
                onCrop = {
                    cropScope.launch {
                        val frame = vm.commentaryFrame()
                        if (frame != null) cropFrame = frame
                        else android.widget.Toast.makeText(context, "解说画面还没准备好，请稍后重试", android.widget.Toast.LENGTH_SHORT).show()
                    }
                },
                pipEnabled = pipEnabled, onAddCommentary = { showCommentaryDialog = true }, onEnterPip = {
                    vm.preparePip(pipTarget)
                    onEnterPip()
                },
                modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = outerH, vertical = outerV)
            )
        }
        // 底部浮动控制栏：叠加在视频底部，不占 Column 高度，单路 / 分屏通用。
        if (!hide) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = outerH, vertical = outerV),
                contentAlignment = Alignment.BottomCenter
            ) {
                PlayerControlDock(
                    ui = ui, vm = vm, showCommentary = showCommentary, primarySlot = primarySlot,
                    alignmentNotice = alignmentNotice,
                    onOpenDanmakuSettings = { showDanmakuPanel = true }
                )
            }
        }
        // 弹幕设置抽屉：遮罩只负责关闭抽屉，不穿透到视频点击层。
        AnimatedVisibility(
            visible = showDanmakuPanel,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.matchParentSize()
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x73000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showDanmakuPanel = false }
            )
        }
        AnimatedVisibility(
            visible = showDanmakuPanel,
            enter = slideInHorizontally(tween(220)) { it } + fadeIn(tween(160)),
            exit = slideOutHorizontally(tween(200)) { it } + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            DanmakuSettingsDrawer(
                ui = ui,
                vm = vm,
                width = if (screenWidth < 480.dp) screenWidth * 0.92f else 360.dp,
                onClose = { showDanmakuPanel = false }
            )
        }
        cropFrame?.let { frame ->
            CommentaryCropEditor(frame, crop, onApply = { selection ->
                sourceAspect = frame.width.toFloat() / frame.height
                crop = selection
                layout = LiveLayout.PICTURE_MAIN
                cropFrame = null
            }, onCancel = { cropFrame = null })
        }
    }
    if (showCommentaryDialog) {
        CommentaryDialog(
            ui = ui,
            vm = vm,
            onDismiss = { showCommentaryDialog = false },
            onConfirm = { input, kind ->
                vm.addCommentary(input, kind)
                showCommentaryDialog = false
            },
            onRemove = {
                vm.removeCommentary()
                showCommentaryDialog = false
            }
        )
    }
}

@Composable
private fun LiveLayoutPicker(layout: LiveLayout, wide: Boolean, onSelect: (LiveLayout) -> Unit,
    hasCrop: Boolean, onCrop: () -> Unit, onResetCrop: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.height(32.dp).clip(CircleShape).background(QuietFill)
            .clickable { expanded = true }.semantics { contentDescription = "切换观看布局" }
            .padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (!wide) "布局" else when (layout) {
                LiveLayout.SPLIT -> "并排"
                LiveLayout.PICTURE_MAIN -> "画面大窗"
                LiveLayout.COMMENTARY_MAIN -> "解说大窗"
            }, color = Chalk, fontSize = 11.sp, maxLines = 1)
            Icon(Icons.Rounded.ExpandMore, null, Modifier.size(15.dp), tint = Ash)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            LiveLayout.entries.forEach { option ->
                DropdownMenuItem(text = { Text(if (option == LiveLayout.SPLIT && !wide) "上下分屏" else option.label) },
                    onClick = { expanded = false; onSelect(option) },
                    trailingIcon = if (layout == option) {{ Icon(Icons.Rounded.CheckCircle, "已选", tint = AccentCyan) }} else null)
            }
            DropdownMenuItem(text = { Text(if (hasCrop) "重新框选解说" else "框选解说摄像头") },
                onClick = { expanded = false; onCrop() })
            if (hasCrop) DropdownMenuItem(text = { Text("恢复完整解说画面") },
                onClick = { expanded = false; onResetCrop() })
        }
    }
}

/** Floating smoke bar. Tablets get one row; phones put commentary controls on their own line. */
@Composable
private fun PlayerTopBar(
    ui: AppUiState,
    vm: LiveViewModel,
    wide: Boolean,
    singleRow: Boolean,
    showCommentary: Boolean,
    layout: LiveLayout,
    onLayoutChange: (LiveLayout) -> Unit,
    hasCrop: Boolean,
    onCrop: () -> Unit,
    onResetCrop: () -> Unit,
    pipEnabled: Boolean = false,
    onAddCommentary: () -> Unit,
    onEnterPip: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val barShape = RoundedCornerShape(16.dp)
    val statusText = when {
        ui.danmakuStatus.isEmpty() -> ""
        ui.danmakuCount > 0 -> ui.danmakuStatus + " · " + ui.danmakuCount + " 条"
        else -> ui.danmakuStatus
    }
    val connected = ui.danmakuStatus.contains("已连接")
    val statusColor = if (connected) GreenLock else Ash
    Column(
        modifier
            .fillMaxWidth()
            .shadow(10.dp, barShape, clip = false)
            .clip(barShape)
            .background(Brush.horizontalGradient(listOf(Color(0xED131B2A), Color(0xED0C111B))))
            .border(1.dp, Brush.linearGradient(listOf(Color(0x30FFFFFF), Color(0x14FFFFFF), Color(0x1F6D8BFF))), barShape)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(QuietFill).clickable { vm.goHome() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = Chalk, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(2.dp))
            Text(
                if (showCommentary) "同屏观看" else "单路观看",
                color = Chalk,
                fontSize = if (singleRow) 16.sp else 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
                maxLines = 1
            )
            Spacer(Modifier.width(if (singleRow) 10.dp else 8.dp))
            if (showCommentary) LiveLayoutPicker(layout, wide, onLayoutChange, hasCrop, onCrop, onResetCrop) else Box(Modifier.clip(CircleShape).background(Color(0x14FFFFFF)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                Text(
                    "单路画面",
                    color = Ash, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1
                )
            }
            if (singleRow) {
                Spacer(Modifier.width(10.dp))
                CommentaryButton(showCommentary = showCommentary, onClick = onAddCommentary)
                if (showCommentary && ui.settings.danmakuDisplayMode != DanmakuDisplayMode.INDEPENDENT) {
                    Spacer(Modifier.width(8.dp))
                    DanmakuSourcePill(ui, vm)
                }
                if (statusText.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        statusText,
                        color = statusColor,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.width(6.dp))
                PipButton(showText = true, enabled = pipEnabled, onClick = onEnterPip)
                Spacer(Modifier.width(6.dp))
                ReloadButton(showIcon = true, onClick = { vm.reloadAll() })
            } else {
                Spacer(Modifier.weight(1f))
                PipButton(showText = false, enabled = pipEnabled, onClick = onEnterPip)
                Spacer(Modifier.width(6.dp))
                ReloadButton(showIcon = false, onClick = { vm.reloadAll() })
            }
        }
        if (!singleRow) {
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CommentaryButton(showCommentary = showCommentary, onClick = onAddCommentary)
                if (showCommentary && ui.settings.danmakuDisplayMode != DanmakuDisplayMode.INDEPENDENT) {
                    Spacer(Modifier.width(6.dp))
                    DanmakuSourcePill(ui, vm)
                }
                if (statusText.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(5.dp).clip(CircleShape).background(if (connected) GreenLock else Ash2))
                    Spacer(Modifier.width(5.dp))
                    Text(statusText, color = statusColor, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CommentaryButton(showCommentary: Boolean, onClick: () -> Unit) {
    val tint = if (showCommentary) CommentaryCool else AccentIndigo
    Row(
        Modifier
            .height(30.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = if (showCommentary) 0.16f else 0.22f))
            .border(1.dp, tint.copy(alpha = 0.5f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(if (showCommentary) Icons.Rounded.Tune else Icons.Rounded.Add, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(if (showCommentary) "解说设置" else "添加解说", color = if (showCommentary) CommentaryCool else Chalk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun DanmakuSourcePill(ui: AppUiState, vm: LiveViewModel) {
    var menuOpen by remember { mutableStateOf(false) }
    val source = ui.danmakuSource
    val tint = if (source == Slot.PICTURE) PictureWarm else CommentaryCool
    Box {
        Row(
            Modifier
                .height(30.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.13f))
                .border(1.dp, tint.copy(alpha = 0.42f), CircleShape)
                .clickable { menuOpen = true }
                .padding(start = 9.dp, end = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Chat, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                if (source == Slot.PICTURE) "弹幕：画面间" else "弹幕：解说间",
                color = tint,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Icon(Icons.Rounded.ExpandMore, contentDescription = "选择弹幕来源", tint = tint, modifier = Modifier.size(17.dp))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            Text("选择哪一路的弹幕飘在屏幕上", color = Ash, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
            listOf(Slot.PICTURE, Slot.COMMENTARY).forEach { slot ->
                val selected = source == slot
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                (if (slot == Slot.PICTURE) "画面直播间弹幕" else "解说直播间弹幕") + if (selected) "  ✓" else "",
                                color = if (selected) slotTheme(slot) else Chalk,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                            Text(
                                if (slot == Slot.PICTURE) "跟着画面间自己的弹幕走" else "画面不变，只飘解说间的弹幕",
                                color = Ash,
                                fontSize = 10.sp
                            )
                        }
                    },
                    onClick = {
                        vm.selectDanmakuSource(slot)
                        menuOpen = false
                    }
                )
            }
        }
    }
}

@Composable
private fun PipButton(showText: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) Color(0x14FFFFFF) else Color(0x08FFFFFF))
            .border(1.dp, if (enabled) Color(0x18FFFFFF) else Color(0x0AFFFFFF), RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (showText) 10.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.PictureInPictureAlt,
            contentDescription = "画中画",
            tint = if (enabled) Color(0xFFAFC4FF) else Ash2,
            modifier = Modifier.size(16.dp)
        )
        if (showText) {
            Spacer(Modifier.width(5.dp))
            Text("画中画", color = if (enabled) Chalk else Ash2, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
private fun ReloadButton(showIcon: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x14FFFFFF))
            .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showIcon) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color(0xFFAFC4FF), modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text("重新载入", color = Chalk, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun CommentaryDialog(
    ui: AppUiState,
    vm: LiveViewModel,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
    onRemove: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val initial = remember(ui.commentary.input, ui.commentaryKind) {
        if (ui.commentary.input.isNotBlank()) parseSourceInput(ui.commentary.input) else platformFromKey(ui.commentaryKind) to ""
    }
    var platform by remember { mutableStateOf(initial.first) }
    var text by remember { mutableStateOf(initial.second) }
    var hint by remember { mutableStateOf<String?>(null) }
    val active = ui.commentaryActive

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF141C2A), Color(0xFF0A0F18))))
                .border(1.dp, CommentaryCool.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(CommentaryCool.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Chat, contentDescription = null, tint = CommentaryCool, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (active) "管理解说直播间" else "添加解说直播间", color = Chalk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("画面继续播放，解说单独加载；不想看随时移除。", color = Ash, fontSize = 11.sp, lineHeight = 15.sp)
                }
                Box(Modifier.size(32.dp).clip(CircleShape).background(QuietFill).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = Ash, modifier = Modifier.size(17.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SourcePlatform.entries.forEach { item ->
                    PlatformPill(item = item, selected = item == platform, onClick = {
                        platform = item
                        hint = null
                    })
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { newText ->
                    hint = null
                    var newPlatform = platform
                    val trimmed = newText.trim()
                    if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) || trimmed.contains(".com", true) || trimmed.contains("b23.tv", true)) {
                        detectPlatform(trimmed)?.let { detected -> if (detected != SourcePlatform.DIRECT) newPlatform = detected }
                    }
                    platform = newPlatform
                    text = newText
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(platform.hint, color = Ash2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 10.dp)) {
                        Box(
                            Modifier.clip(RoundedCornerShape(8.dp)).background(platform.accent.copy(alpha = 0.16f)).padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(platform.label, color = platform.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        Spacer(Modifier.width(2.dp))
                    }
                },
                trailingIcon = {
                    if (text.isNotEmpty()) {
                        Box(Modifier.size(40.dp).clip(CircleShape).clickable { text = ""; hint = null }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, contentDescription = "清空输入", tint = Ash, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                textStyle = TextStyle(color = Chalk, fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (platform.numeric && !text.startsWith("http", true)) KeyboardType.Number else KeyboardType.Uri,
                    imeAction = ImeAction.Done
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Chalk,
                    unfocusedTextColor = Chalk,
                    cursorColor = platform.accent,
                    focusedBorderColor = platform.accent.copy(alpha = 0.85f),
                    unfocusedBorderColor = HairlineStrong,
                    focusedContainerColor = Color(0xFF070B12),
                    unfocusedContainerColor = Color(0xFF070B12),
                    focusedPlaceholderColor = Ash2,
                    unfocusedPlaceholderColor = Ash2,
                    focusedTrailingIconColor = Ash,
                    unfocusedTrailingIconColor = Ash,
                    focusedLeadingIconColor = platform.accent,
                    unfocusedLeadingIconColor = platform.accent
                )
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                QuietActionButton(onClick = {
                    try {
                        val clip = clipboard.getText()?.text?.trim().orEmpty()
                        if (clip.isEmpty()) {
                            hint = "剪贴板里没有文字"
                        } else {
                            val detected = detectPlatform(clip)
                            if (detected != null && detected != SourcePlatform.DIRECT) platform = detected
                            else if (clip.all { it.isDigit() } && platform == SourcePlatform.DIRECT) platform = SourcePlatform.BILIBILI
                            text = clip
                            hint = if (detected != null && detected != SourcePlatform.DIRECT) "已识别为 " + detected.label + " 链接" else "已粘贴"
                        }
                    } catch (_: Exception) {
                        hint = "无法读取剪贴板，请长按输入框粘贴"
                    }
                }) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = Chalk, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("粘贴", color = Chalk, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
                Spacer(Modifier.width(6.dp))
                if (ui.picture.input.isNotBlank()) {
                    QuietActionButton(onClick = {
                        val parsed = parseSourceInput(ui.picture.input)
                        platform = parsed.first
                        text = parsed.second
                        hint = "已填入画面间地址，也可以改成别的解说间"
                    }) {
                        Text("用画面间地址", color = Chalk, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                    }
                }
            }
            hint?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, color = if (it.contains("没有") || it.contains("无法")) AmberDrift else Ash, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (active) {
                Spacer(Modifier.height(8.dp))
                Text("正在同屏：解说间 " + ui.commentary.input + "（修改后点「更新解说」）", color = CommentaryCool.copy(alpha = 0.85f), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (active) {
                    Row(
                        Modifier
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(RedSoft.copy(alpha = 0.12f))
                            .border(1.dp, RedSoft.copy(alpha = 0.36f), CircleShape)
                            .clickable(onClick = onRemove)
                            .padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = RedSoft, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("移除解说", color = RedSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                Spacer(Modifier.weight(1f))
                QuietActionButton(onClick = onDismiss) {
                    Text("取消", color = Chalk, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
                Spacer(Modifier.width(8.dp))
                val canConfirm = text.isNotBlank()
                Row(
                    Modifier
                        .height(38.dp)
                        .then(if (canConfirm) Modifier.shadow(6.dp, CircleShape, clip = false) else Modifier)
                        .clip(CircleShape)
                        .background(if (canConfirm) Brush.horizontalGradient(listOf(AccentIndigo, AccentCyan)) else SolidColor(Color(0x14FFFFFF)))
                        .clickable(enabled = canConfirm) { onConfirm(composeSourceInput(platform, text), platform.name) }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (active) "更新解说" else "载入解说",
                        color = if (canConfirm) AccentInk else Ash2,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun PaneView(
    slot: Slot,
    pane: PaneState,
    vm: LiveViewModel,
    modifier: Modifier = Modifier,
    danmakuFeed: StateFlow<List<DanmakuMessage>>? = null,
    danmakuSettings: AppSettings = AppSettings(),
    overlaysHidden: Boolean = false,
    tapToHideEnabled: Boolean = false,
    onVideoTap: () -> Unit = {},
    topLabelInset: Dp = 8.dp,
    danmakuTopPad: Dp = 62.dp,
    immersive: Boolean = false,
    compact: Boolean = false,
    crop: Rect? = null
) {
    val hasSource = pane.input.isNotBlank()
    val theme = slotTheme(slot)
    val bare = overlaysHidden || immersive || compact
    val shape = if (bare) RectangleShape else RoundedCornerShape(18.dp)
    Box(
        modifier
            .then(if (bare) Modifier else Modifier.shadow(10.dp, shape, clip = false))
            .clip(shape)
            .background(Color.Black)
            .then(if (bare) Modifier else Modifier.border(1.dp, theme.copy(alpha = if (pane.isPlaying) 0.40f else 0.22f), shape))
    ) {
        if (hasSource) {
            AndroidView(
                factory = { ctx ->
                    (if (compact || immersive) android.view.LayoutInflater.from(ctx).inflate(R.layout.floating_live_player, null) as PlayerView else PlayerView(ctx)).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(AndroidColor.BLACK)
                        setKeepContentOnPlayerReset(true)
                    }.also { vm.attachPlayerView(slot, it) }
                },
                update = { view ->
                    view.player = vm.playerFor(slot)
                    view.resizeMode = if (crop == null) AspectRatioFrameLayout.RESIZE_MODE_FIT else AspectRatioFrameLayout.RESIZE_MODE_FILL
                    vm.attachPlayerView(slot, view)
                },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = 1f / (crop?.width ?: 1f)
                    scaleY = 1f / (crop?.height ?: 1f)
                    translationX = -(crop?.left ?: 0f) * size.width * scaleX
                    translationY = -(crop?.top ?: 0f) * size.height * scaleY
                }
            )
        } else {
            EmptyPane(slot, Modifier.align(Alignment.Center))
        }

        if (danmakuFeed != null) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val bottom = if (compact) 8.dp else 72.dp
                val reserve = with(androidx.compose.ui.platform.LocalDensity.current) { (danmakuSettings.danmakuSizeSp * 1.9f).sp.toDp() }
                val scale = ((maxHeight - reserve) / (danmakuTopPad + bottom)).coerceIn(0f, 1f)
                PlayerDanmaku(danmakuFeed, danmakuSettings,
                    Modifier.fillMaxSize().padding(top = danmakuTopPad * scale, bottom = bottom * scale))
            }
        }

        // 透明点击层：位于弹幕之后、浮层之前；浮层控件与底部浮动控制栏优先命中，不会被它拦截。
        if (tapToHideEnabled && hasSource) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onVideoTap
                    )
            )
        }

        if (!overlaysHidden && !compact) {
            // Top scrim keeps the small header legible over bright video.
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(topLabelInset + 56.dp)
                    .background(Brush.verticalGradient(listOf(Color(0xB3000000), Color.Transparent)))
            )
            Row(
                Modifier.align(Alignment.TopStart).fillMaxWidth().padding(start = 10.dp, end = 8.dp, top = topLabelInset, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (pane.isPlaying) theme else Ash2))
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(slot.title, color = Chalk, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                        val sourceLabel = pane.sourceLabel
                        if (sourceLabel != null) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                Modifier
                                    .weight(1f, fill = false)
                                    .clip(CircleShape)
                                    .background(theme.copy(alpha = 0.20f))
                                    .border(1.dp, theme.copy(alpha = 0.35f), CircleShape)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(sourceLabel, color = theme, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Spacer(Modifier.height(1.dp))
                    Text(
                        pane.resolvedTitle ?: slot.subtitle,
                        color = Chalk.copy(alpha = 0.76f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Center overlays: only one of error / loading / paused-play is visible at a time.
            if (hasSource) {
                when {
                    pane.error != null -> Column(
                        Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 20.dp)
                            .padding(top = 40.dp, bottom = 110.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SmokeDeep)
                            .border(1.dp, RedTally.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = RedSoft, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(
                            pane.error,
                            color = Chalk.copy(alpha = 0.92f),
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(QuietFill)
                                .border(1.dp, HairlineStrong, RoundedCornerShape(9.dp))
                                .clickable { vm.loadPane(slot) }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("重试", color = Chalk, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        }
                    }
                    pane.isPreparing || pane.isBuffering -> Column(
                        Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SmokeDeep)
                            .border(1.dp, theme.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 18.dp, vertical = 11.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = theme, strokeWidth = 2.dp, modifier = Modifier.size(22.dp), trackColor = HairlineStrong)
                        Spacer(Modifier.height(6.dp))
                        Text(if (pane.isPreparing) "正在解析直播源…" else "缓冲中…", color = Chalk.copy(alpha = 0.9f), fontSize = 12.sp)
                    }
                    !pane.isPlaying -> Box(
                        Modifier
                            .align(Alignment.Center)
                            .padding(bottom = 24.dp)
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(SmokeDeep)
                            .border(1.dp, theme.copy(alpha = 0.55f), CircleShape)
                            .clickable { vm.togglePlay(slot) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "播放", tint = Chalk, modifier = Modifier.size(34.dp))
                    }
                }
            }
        }
    }
}

/** 裸轨道音量滑块：无外框、无常驻百分比，与静音键同处一个音量胶囊内。 */
@Composable
private fun HorizontalVolumeControl(
    value: Float,
    enabled: Boolean,
    accent: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    label: String = "音量"
) {
    val shown = value.coerceIn(0f, 1f)
    val percent = (shown * 100).roundToInt()
    Box(
        modifier
            .width(width)
            .height(32.dp)
            .semantics { contentDescription = "$label $percent%" }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val r = 5.5.dp.toPx()
                fun valueAt(x: Float): Float {
                    val span = (size.width - 2f * r).coerceAtLeast(1f)
                    return ((x - r) / span).coerceIn(0f, 1f)
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    onValueChange(valueAt(down.position.x))
                    drag(down.id) { change ->
                        onValueChange(valueAt(change.position.x))
                        change.consume()
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val trackH = 3.5.dp.toPx()
            val r = 5.5.dp.toPx()
            val cy = size.height / 2f
            val startX = r
            val endX = size.width - r
            val thumbX = startX + (endX - startX) * shown
            drawRoundRect(
                color = if (enabled) Color(0x26FFFFFF) else Color(0x14FFFFFF),
                topLeft = Offset(startX, cy - trackH / 2f),
                size = Size(endX - startX, trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
            )
            if (shown > 0f) {
                drawRoundRect(
                    color = if (enabled) accent.copy(alpha = 0.92f) else Ash2.copy(alpha = 0.55f),
                    topLeft = Offset(startX, cy - trackH / 2f),
                    size = Size((thumbX - startX).coerceAtLeast(trackH), trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
            }
            drawCircle(color = Color(0xFF0B1019).copy(alpha = 0.55f), radius = r + 1.2.dp.toPx(), center = Offset(thumbX, cy))
            drawCircle(color = if (enabled) Chalk else Ash2, radius = r, center = Offset(thumbX, cy))
            drawCircle(color = if (enabled) accent else Ash2, radius = 1.8.dp.toPx(), center = Offset(thumbX, cy))
        }
    }
}

/** A virtual-time segment: from [startMs] (wall clock) the scroll speed is [speed], starting at [startVirtualMs]. */
@Composable
private fun PlayerDanmaku(
    feed: StateFlow<List<DanmakuMessage>>,
    settings: AppSettings,
    modifier: Modifier
) {
    val messages by feed.collectAsStateWithLifecycle()
    if (messages.isNotEmpty()) DanmakuLayer(messages, settings, modifier)
}

@Composable
private fun DanmakuLayer(
    messages: List<DanmakuMessage>,
    settings: AppSettings,
    modifier: Modifier = Modifier
) {
    val tracks = remember(messages.last().feedId, settings.danmakuSizeSp) { DanmakuTracks() }
    val paint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or
        android.graphics.Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = android.graphics.Typeface.DEFAULT_BOLD } }
    var frameNanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { frameNanos = it } }
    Canvas(modifier = modifier.clipToBounds()) {
        val tick = frameNanos
        if (tick == 0L || size.width <= 0f || size.height <= 0f) return@Canvas
        val font = settings.danmakuSizeSp.coerceIn(12f, 30f).sp.toPx()
        paint.textSize = minOf(font, size.height / 1.6f)
        val metrics = paint.fontMetrics
        val laneHeight = maxOf(paint.textSize * 1.82f, metrics.bottom - metrics.top)
        val pad = minOf(2.dp.toPx(), ((size.height - laneHeight) / 2f).coerceAtLeast(0f))
        val available = ((size.height * settings.danmakuAreaFraction - pad) / laneHeight).toInt()
        val lanes = DanmakuFilter.effectiveLaneCount(available, settings.danmakuMaxLines)
        val items = tracks.frame(messages, tick, size.width, lanes, maxOf(12.dp.toPx(), size.width * .035f),
            settings.danmakuSpeed.coerceIn(.5f, 2f), settings.danmakuDensity, settings.danmakuBlockKeywords) {
            paint.measureText(it)
        }
        // Single-pass glyphs, no outline or offscreen full-canvas alpha layer.
        val canvas = drawContext.canvas.nativeCanvas
        for (item in items) {
            val color = item.message.colorArgb
            val light = .299f * android.graphics.Color.red(color) + .587f * android.graphics.Color.green(color) +
                .114f * android.graphics.Color.blue(color)
            paint.color = if (light < 61f) android.graphics.Color.WHITE else color
            paint.alpha = (255 * settings.danmakuOpacity.coerceIn(.2f, 1f)).roundToInt()
            canvas.drawText(item.message.text, item.x.toFloat(), pad + item.lane * laneHeight - metrics.top, paint)
        }
    }
}

@Composable
private fun EmptyPane(slot: Slot, modifier: Modifier = Modifier) {
    Column(modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.Tv, contentDescription = null, tint = slotTheme(slot).copy(alpha = 0.65f), modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(8.dp))
        Text("未载入" + slot.title + "直播源", color = Ash, fontSize = 12.sp)
        Spacer(Modifier.height(2.dp))
        Text("返回上一页填入房间号或链接后再开始", color = Ash2, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

// ---------------------------------------------------------------- Floating player dock (0.13.5)

/**
 * 底部浮动控制栏：半透明深色玻璃胶囊，叠加在视频底部（不占 Column 高度）。
 * 包含当前路播放/暂停、画面/解说音量、当前路直播延迟（分屏时可切换目标路）、自动对齐、
 * 画面/解说清晰度、弹幕开关与弹幕设置。
 *
 * 布局要点：整条控制栏永远只有一行——外层 BoxWithConstraints 取视口宽度，内部用
 * horizontalScroll 包裹 Row；宽屏时 Row 至少铺满视口并由 Arrangement 居中，窄屏时
 * 单行横向滚动，绝不折行。自动对齐的结果只在 dock 上方以独立提示条显示，
 * 不占用控制栏这一行，因此不会把任何控件挤成两行或推动布局。
 */
@Composable
private fun PlayerControlDock(
    ui: AppUiState,
    vm: LiveViewModel,
    showCommentary: Boolean,
    primarySlot: Slot,
    alignmentNotice: String?,
    onOpenDanmakuSettings: () -> Unit
) {
    var targetSlot by remember { mutableStateOf(Slot.PICTURE) }
    // 单路只操作当前主路；分屏时默认操作画面，只有解说源非空时才允许切到解说。
    val activeSlot = when {
        !showCommentary -> primarySlot
        targetSlot == Slot.COMMENTARY && ui.commentary.input.isNotBlank() -> Slot.COMMENTARY
        else -> Slot.PICTURE
    }
    val activePane = if (activeSlot == Slot.PICTURE) ui.picture else ui.commentary
    val activeHasSource = activePane.input.isNotBlank()
    val dockShape = RoundedCornerShape(24.dp)

    Column(
        modifier = Modifier
            .widthIn(max = 1180.dp)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (alignmentNotice != null) {
            DockNotice(alignmentNotice)
            Spacer(Modifier.height(6.dp))
        }
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 1180.dp)
                .fillMaxWidth()
                .shadow(20.dp, dockShape, clip = false)
                .clip(dockShape)
                .background(Brush.verticalGradient(listOf(Color(0xF2161E2E), Color(0xF0090E17))))
                .border(
                    1.dp,
                    Brush.verticalGradient(listOf(Color(0x3DFFFFFF), Color(0x12FFFFFF), Color(0x1F6D8BFF))),
                    dockShape
                )
                // 吞掉落在控制栏空白处的点击，避免穿透到视频点击层误隐藏浮层；不拦截子控件的点击与滑块拖动。
                .pointerInput(Unit) { detectTapGestures(onTap = { }) }
        ) {
            val viewport = maxWidth
            val scroll = rememberScrollState()
            // 单行不换行：Row 宽度下限为视口宽度（宽屏居中），内容超出时由 horizontalScroll 横向滚动。
            Box(Modifier.fillMaxWidth().horizontalScroll(scroll)) {
                Row(
                    modifier = Modifier
                        .widthIn(min = viewport)
                        .height(60.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                ) {
                    // 1. 播放 / 暂停：只保留图标圆键，不再附带“播放中/已暂停”等状态胶囊。
                    val playEnabled = activeHasSource
                    Box(
                        Modifier
                            .size(38.dp)
                            .shadow(8.dp, CircleShape, clip = false)
                            .clip(CircleShape)
                            .background(
                                if (playEnabled) Brush.linearGradient(listOf(AccentIndigo, AccentCyan))
                                else SolidColor(Color(0x14FFFFFF))
                            )
                            .clickable(enabled = playEnabled) { vm.togglePlay(activeSlot) }
                            .semantics { contentDescription = if (activePane.isPlaying) "暂停" else "播放" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (activePane.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = if (playEnabled) AccentInk else Ash2,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    DockDivider()
                    // 2. 单路音量控制当前主路；双路各自独立。
                    val mainSlot = if (showCommentary) Slot.PICTURE else primarySlot
                    val mainPane = if (mainSlot == Slot.PICTURE) ui.picture else ui.commentary
                    DockVolumeGroup(
                        slot = mainSlot,
                        pane = mainPane,
                        vm = vm,
                        label = "${mainSlot.title}音量",
                        muteLabel = "${mainSlot.title}静音",
                        shortLabel = if (showCommentary) "画面" else "音量"
                    )
                    if (showCommentary) {
                        DockVolumeGroup(
                            slot = Slot.COMMENTARY,
                            pane = ui.commentary,
                            vm = vm,
                            label = "解说音量",
                            muteLabel = "解说静音",
                            shortLabel = "解说"
                        )
                    }
                    // 3. 当前路直播延迟 ±0.5s；分屏时内嵌目标路分段开关。
                    DockDelayGroup(
                        slot = activeSlot,
                        pane = activePane,
                        vm = vm,
                        showTargetSwitch = showCommentary,
                        onSelectTarget = { targetSlot = it }
                    )
                    // 4. 自动对齐：单路完全不显示；固定宽度，忙碌与空闲切换时不挤动布局。
                    if (showCommentary) {
                        DockAlignmentButton(ui, vm)
                    }
                    DockDivider()
                    // 5. 单路调整当前主路画质；分屏时解说也单独可切换。
                    DockQualityPill(
                        slot = mainSlot,
                        pane = mainPane,
                        vm = vm,
                        prefix = if (showCommentary) "画面" else "画质"
                    )
                    if (showCommentary) {
                        DockQualityPill(slot = Slot.COMMENTARY, pane = ui.commentary, vm = vm, prefix = "解说")
                    }
                    DockDivider()
                    // 6. 弹幕开关与弹幕设置抽屉入口。
                    DockDanmakuToggle(enabled = ui.danmakuEnabled, onClick = { vm.toggleDanmaku() })
                    DockDanmakuSettingsButton(onClick = onOpenDanmakuSettings)
                }
            }
        }
    }
}

/** 控制栏内的竖向渐隐分隔线：1dp × 22dp。 */
@Composable
private fun DockDivider() {
    Box(
        Modifier
            .width(1.dp)
            .height(22.dp)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x00FFFFFF), Color(0x40FFFFFF), Color(0x00FFFFFF))
                )
            )
    )
}

/** 自动对齐结果提示条：独立浮动在 dock 上方居中，单行省略，按语义着色。 */
@Composable
private fun DockNotice(text: String) {
    val isSuccess = text.contains("已基本对齐") || text.contains("已对齐") || text.contains("已延后")
    val isError = text.contains("无法") || text.contains("失败") || text.contains("请先") ||
        text.contains("尚未") || text.contains("取消") || text.contains("差异") || text.contains("暂停")
    val tint = when {
        isSuccess -> GreenLock
        isError -> RedTally
        else -> AccentCyan
    }
    val icon = when {
        isSuccess -> Icons.Rounded.CheckCircle
        isError -> Icons.Rounded.WarningAmber
        else -> Icons.Rounded.Sync
    }
    Row(
        Modifier
            .shadow(12.dp, CircleShape, clip = false)
            .clip(CircleShape)
            .background(Color(0xF00B1019))
            .border(1.dp, tint.copy(alpha = 0.38f), CircleShape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            color = Chalk.copy(alpha = 0.94f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 520.dp)
        )
    }
}

/** 延迟步进键：26dp 圆形小按钮，禁用时退为极淡白底与灰字。 */
@Composable
private fun StepButton(
    label: String,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
    contentDescription: String? = null
) {
    Box(
        Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (enabled) accent.copy(alpha = 0.14f) else Color(0x0AFFFFFF))
            .clickable(enabled = enabled, onClick = onClick)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (enabled) Chalk else Ash2,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** 单路音量胶囊：静音圆键 + 短标签 + 裸轨道滑块。 */
@Composable
private fun DockVolumeGroup(
    slot: Slot,
    pane: PaneState,
    vm: LiveViewModel,
    label: String,
    muteLabel: String,
    shortLabel: String
) {
    val theme = slotTheme(slot)
    val enabled = pane.input.isNotBlank()
    Row(
        Modifier
            .height(34.dp)
            .clip(CircleShape)
            .background(theme.copy(alpha = 0.085f))
            .border(1.dp, theme.copy(alpha = 0.20f), CircleShape)
            .padding(start = 4.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(theme.copy(alpha = 0.18f))
                .clickable(enabled = enabled) { vm.toggleMute(slot) }
                .semantics { contentDescription = if (pane.muted) "取消$muteLabel" else muteLabel },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (pane.muted || pane.volume <= 0f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = null,
                tint = theme,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            shortLabel,
            color = theme,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(22.dp)
        )
        Spacer(Modifier.width(3.dp))
        HorizontalVolumeControl(
            value = if (pane.muted) 0f else pane.volume,
            enabled = enabled,
            accent = theme,
            onValueChange = { vm.setVolume(slot, it) },
            width = 52.dp,
            label = label
        )
    }
}

/**
 * 直播延迟胶囊：标签 +（分屏时）目标路分段开关 + 步进键与当前秒数。
 * [onSelectTarget] 只改变延迟/播放操作的目标路，不直接改音量。
 */
@Composable
private fun DockDelayGroup(
    slot: Slot,
    pane: PaneState,
    vm: LiveViewModel,
    showTargetSwitch: Boolean,
    onSelectTarget: (Slot) -> Unit
) {
    val theme = slotTheme(slot)
    val hasSource = pane.input.isNotBlank()
    val delaySec = pane.delaySec
    Row(
        Modifier
            .height(34.dp)
            .clip(CircleShape)
            .background(Color(0x0DFFFFFF))
            .border(1.dp, theme.copy(alpha = 0.18f), CircleShape)
            .padding(start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("延迟", color = Ash, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        Spacer(Modifier.width(4.dp))
        if (showTargetSwitch) {
            Row(
                Modifier
                    .height(24.dp)
                    .clip(CircleShape)
                    .background(Color(0x14FFFFFF))
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(Slot.PICTURE, Slot.COMMENTARY).forEach { slotItem ->
                    val selected = slot == slotItem
                    val tint = slotTheme(slotItem)
                    Box(
                        Modifier
                            .height(20.dp)
                            .clip(CircleShape)
                            .background(if (selected) tint.copy(alpha = 0.22f) else Color.Transparent)
                            .clickable { onSelectTarget(slotItem) }
                            .semantics { contentDescription = "延迟目标" + slotItem.title }
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            slotItem.title,
                            color = if (selected) tint else Ash,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
        }
        StepButton(
            label = "-0.5",
            enabled = hasSource && delaySec > 0f,
            accent = theme,
            onClick = { vm.changeDelay(slot, -0.5f) },
            contentDescription = "${slot.title}延迟减少0.5秒"
        )
        Text(
            String.format(Locale.US, "%.1fs", delaySec),
            color = Chalk,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.width(36.dp)
        )
        StepButton(
            label = "+0.5",
            enabled = hasSource && delaySec < 60f,
            accent = theme,
            onClick = { vm.changeDelay(slot, 0.5f) },
            contentDescription = "${slot.title}延迟增加0.5秒"
        )
    }
}

/**
 * 自动对齐按钮：仅分屏时由上层渲染。固定 96dp × 34dp，忙碌/空闲宽度一致，不挤动布局；
 * 按钮内只显示“自动对齐”或“对齐 N%”，结果文案交给 DockNotice 显示在 dock 上方。
 */
@Composable
private fun DockAlignmentButton(ui: AppUiState, vm: LiveViewModel) {
    val busy = ui.alignmentBusy
    val shape = CircleShape
    Row(
        Modifier
            .width(96.dp)
            .height(34.dp)
            .then(if (busy) Modifier else Modifier.shadow(8.dp, shape, clip = false))
            .clip(shape)
            .background(
                if (busy) SolidColor(Color(0x1AFFFFFF))
                else Brush.horizontalGradient(listOf(AccentIndigo, AccentCyan))
            )
            .then(if (busy) Modifier.border(1.dp, AccentCyan.copy(alpha = 0.30f), shape) else Modifier)
            .clickable(enabled = !busy) { vm.startAutoAlign() }
            .semantics { contentDescription = "自动对齐" },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (busy) {
            CircularProgressIndicator(
                color = AccentCyan,
                strokeWidth = 2.dp,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                "对齐 ${ui.alignmentProgress}%",
                color = Chalk,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        } else {
            Icon(
                Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = AccentInk,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                "自动对齐",
                color = AccentInk,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

/** 清晰度胶囊：触发区重设计为 34dp 高的紧凑玻璃胶囊，下拉菜单逻辑与选项保持不变。 */
@Composable
private fun DockQualityPill(slot: Slot, pane: PaneState, vm: LiveViewModel, prefix: String) {
    var menuOpen by remember { mutableStateOf(false) }
    val theme = slotTheme(slot)
    val hasSource = pane.input.isNotBlank()
    val qualityText = pane.selectedQualityLabel ?: if (pane.qualities.isEmpty()) "默认" else "清晰度"
    Box {
        Row(
            Modifier
                .height(34.dp)
                .clip(CircleShape)
                .background(Color(0x0DFFFFFF))
                .border(1.dp, theme.copy(alpha = if (pane.qualities.isNotEmpty()) 0.26f else 0.12f), CircleShape)
                .clickable(enabled = hasSource) { menuOpen = true }
                .semantics { contentDescription = slot.title + "清晰度" }
                .padding(start = 9.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(prefix, color = theme, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Spacer(Modifier.width(4.dp))
            Text(
                qualityText,
                color = if (hasSource) Chalk else Ash2,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 46.dp)
            )
            Spacer(Modifier.width(1.dp))
            Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = Ash, modifier = Modifier.size(14.dp))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            Text(slot.title + "清晰度", color = Ash, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
            if (pane.qualities.isEmpty()) {
                DropdownMenuItem(
                    text = { Text(if (hasSource) "当前直播间没有可选清晰度" else "尚未载入直播源", color = Ash2, fontSize = 12.sp) },
                    onClick = { },
                    enabled = false
                )
            } else {
                pane.qualities.forEach { q ->
                    val selected = q.id == pane.selectedQualityId
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    q.label,
                                    color = if (selected) theme else if (q.enabled) Chalk else Ash2,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                                if (!q.note.isNullOrBlank()) {
                                    Text(q.note, color = if (q.enabled) Ash else Ash2, fontSize = 10.sp, maxLines = 1)
                                }
                            }
                        },
                        trailingIcon = {
                            if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = theme, modifier = Modifier.size(16.dp))
                        },
                        enabled = q.enabled,
                        onClick = {
                            menuOpen = false
                            vm.changeQuality(slot, q.id)
                        }
                    )
                }
            }
        }
    }
}

/** 弹幕开关胶囊：图标 + “弹幕” + 迷你滑动开关，不再显示“弹幕 开/关”长文字。 */
@Composable
private fun DockDanmakuToggle(enabled: Boolean, onClick: () -> Unit) {
    val shape = CircleShape
    val tint = if (enabled) AccentCyan else Ash2
    Row(
        Modifier
            .height(34.dp)
            .clip(shape)
            .background(if (enabled) AccentCyan.copy(alpha = 0.09f) else Color(0x0AFFFFFF))
            .border(1.dp, if (enabled) AccentCyan.copy(alpha = 0.26f) else Color(0x14FFFFFF), shape)
            .toggleable(value = enabled, role = Role.Checkbox, onValueChange = { onClick() })
            .semantics { contentDescription = "弹幕开关" }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.Chat,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            "弹幕",
            color = tint,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

/** 弹幕设置抽屉入口：只保留图标与标题，不再附带“17sp”等冗余参数。 */
@Composable
private fun DockDanmakuSettingsButton(onClick: () -> Unit) {
    val shape = CircleShape
    Row(
        Modifier
            .height(34.dp)
            .clip(shape)
            .background(Color(0x0DFFFFFF))
            .border(1.dp, AccentIndigo.copy(alpha = 0.26f), shape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "弹幕设置" }
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.Tune,
            contentDescription = null,
            tint = Color(0xFFAFC4FF),
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            "弹幕设置",
            color = Chalk.copy(alpha = 0.92f),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

// ---------------------------------------------------------------- Danmaku settings drawer (0.13.4)

@Composable
private fun DanmakuSettingsDrawer(ui: AppUiState, vm: LiveViewModel, width: Dp, onClose: () -> Unit) {
    val shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
    Box(
        Modifier
            .width(width)
            .fillMaxHeight()
            .imePadding(),
        contentAlignment = Alignment.CenterEnd
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .shadow(24.dp, shape, clip = false)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xF5161E2E), Color(0xF5090D15))))
                .border(1.dp, Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x12FFFFFF), AccentCyan.copy(alpha = 0.20f))), shape)
                // 面板自身消费点击，避免穿透到遮罩把抽屉一起关掉。
                .pointerInput(Unit) { detectTapGestures(onTap = { }) }
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(AccentCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Chat, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("弹幕", color = Chalk, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    Text("调整后立即生效，自动保存在本机", color = Ash2, fontSize = 10.sp, maxLines = 1)
                }
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(QuietFill)
                        .border(1.dp, Hairline, CircleShape)
                        .clickable(onClick = onClose)
                        .semantics { contentDescription = "关闭弹幕设置" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = Chalk, modifier = Modifier.size(18.dp))
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                DanmakuSettingsContent(ui, vm)
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun DanmakuSectionDivider() {
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(1.dp).background(Hairline))
}

private fun danmakuAreaLabel(fraction: Float): String = when {
    abs(fraction - 0.25f) < 0.001f -> "顶部 25%"
    abs(fraction - 0.5f) < 0.001f -> "上半屏 50%"
    abs(fraction - 1f) < 0.001f -> "全屏 100%"
    else -> "${(fraction * 100f).roundToInt()}%"
}

@Composable
private fun DanmakuDisplaySettings(ui: AppUiState, vm: LiveViewModel) {
    val mode = ui.settings.danmakuDisplayMode
    val isDual = ui.commentaryActive && ui.picture.input.isNotBlank() && ui.commentary.input.isNotBlank()
    Text("双路弹幕", color = Chalk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
    val options = listOf(
        DanmakuDisplayMode.PRIMARY_ONLY to "只在画面间",
        DanmakuDisplayMode.ACROSS to "跨屏滚动",
        DanmakuDisplayMode.INDEPENDENT to "各放各的",
        DanmakuDisplayMode.SHARED to "两边放同一间"
    )
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (option, label) ->
                    DanmakuDisplayChoice(label, mode == option, Modifier.weight(1f)) {
                        vm.setDanmakuDisplayMode(option)
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    val description = when (mode) {
        DanmakuDisplayMode.PRIMARY_ONLY -> "只在画面间显示所选来源的弹幕。"
        DanmakuDisplayMode.ACROSS -> "左右分屏时，弹幕从右往左连续经过两个画面。"
        DanmakuDisplayMode.INDEPENDENT -> "画面间、解说间各自显示本直播间的弹幕。"
        DanmakuDisplayMode.SHARED -> "两个画面同时显示所选直播间的弹幕。"
    }
    Text(description, color = Ash2, fontSize = 11.sp, lineHeight = 15.sp)
    if (isDual && mode != DanmakuDisplayMode.INDEPENDENT) {
        Spacer(Modifier.height(8.dp))
        Text("弹幕来源", color = Ash, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (slot in listOf(Slot.PICTURE, Slot.COMMENTARY)) {
                DanmakuDisplayChoice("${slot.title}间", ui.danmakuSource == slot, Modifier.weight(1f)) {
                    vm.selectDanmakuSource(slot)
                }
            }
        }
    }
}

@Composable
private fun DanmakuDisplayChoice(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier.heightIn(min = 36.dp).clip(shape)
            .background(if (selected) AccentCyan.copy(alpha = 0.16f) else QuietFill)
            .border(1.dp, if (selected) AccentCyan.copy(alpha = 0.55f) else Hairline, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (selected) AccentCyan else Chalk, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

/**
 * 弹幕具体设置内容：播放页右侧抽屉与设置页“弹幕设置”卡片共用同一套控件与状态，
 * 因此两处读数、持久化和实时预览始终一致。
 */
@Composable
private fun DanmakuSettingsContent(ui: AppUiState, vm: LiveViewModel) {
    val s = ui.settings
    Column(Modifier.fillMaxWidth()) {
        // 显示弹幕（顶栏、底部浮动栏、抽屉共用；切换即写入本机偏好，下次进入直播间沿用）
        Row(
            Modifier.fillMaxWidth().clickable { vm.toggleDanmaku() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("显示弹幕", color = Chalk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Text(
                    if (ui.danmakuEnabled) "弹幕已开启；轻点画面隐藏浮层时仍保持显示" else "弹幕已关闭，直播继续播放",
                    color = Ash2,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    maxLines = 2
                )
            }
            Spacer(Modifier.width(10.dp))
            SettingsToggle(checked = ui.danmakuEnabled) { vm.toggleDanmaku() }
        }
        DanmakuSectionDivider()
        DanmakuDisplaySettings(ui, vm)
        DanmakuSectionDivider()
        DanmakuSliderRow(
            title = "字号",
            valueText = "${s.danmakuSizeSp.roundToInt()} sp",
            hint = "12–30 sp，默认 17 sp",
            value = s.danmakuSizeSp,
            min = 12f,
            max = 30f,
            steps = 17,
            onChange = vm::setDanmakuSize
        )
        DanmakuSectionDivider()
        DanmakuSliderRow(
            title = "速度",
            valueText = DanmakuFilter.speedLabel(s.danmakuSpeed),
            hint = "0.5×–2.0×，默认 中 1.0×；调速时已在屏上的弹幕不会跳位",
            value = s.danmakuSpeed,
            min = 0.5f,
            max = 2f,
            steps = 5,
            onChange = vm::setDanmakuSpeed
        )
        DanmakuSectionDivider()
        DanmakuSliderRow(
            title = "透明度",
            valueText = "${(s.danmakuOpacity * 100f).roundToInt()}%",
            hint = "20% 更淡，100% 完全不透明；纯色文字整体淡出，无描边",
            value = s.danmakuOpacity,
            min = 0.20f,
            max = 1f,
            steps = 15,
            onChange = vm::setDanmakuOpacity
        )
        DanmakuSectionDivider()
        DanmakuSliderRow(
            title = "密度",
            valueText = "${(s.danmakuDensity * 100f).roundToInt()}%",
            hint = "按比例稳定抽样显示弹幕，100% 全部显示",
            value = s.danmakuDensity,
            min = 0.10f,
            max = 1f,
            steps = 17,
            onChange = vm::setDanmakuDensity
        )
        DanmakuSectionDivider()
        // 占用画面：顶部 / 上半屏 / 全屏 + 自定义百分比
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("占用画面", color = Chalk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Text("限制弹幕出现的画面高度，从画面上方开始计算", color = Ash2, fontSize = 11.sp, lineHeight = 15.sp, maxLines = 2)
            }
            Spacer(Modifier.width(8.dp))
            Text(danmakuAreaLabel(s.danmakuAreaFraction), color = AccentCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.25f to "顶部", 0.5f to "上半屏", 1f to "全屏").forEach { (fraction, label) ->
                val selected = abs(s.danmakuAreaFraction - fraction) < 0.001f
                Box(
                    Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) AccentCyan.copy(alpha = 0.22f) else Color(0x0FFFFFFF))
                        .border(1.dp, if (selected) AccentCyan.copy(alpha = 0.75f) else Color(0x14FFFFFF), RoundedCornerShape(10.dp))
                        .clickable { vm.setDanmakuAreaFraction(fraction) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (selected) Color(0xFFC8FFF8) else Ash,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Slider(
            value = s.danmakuAreaFraction,
            onValueChange = vm::setDanmakuAreaFraction,
            valueRange = 0.10f..1f,
            steps = 17,
            modifier = Modifier.fillMaxWidth(),
            colors = danmakuSliderColors()
        )
        Text("也可拖动滑块按 5% 步进自定义比例（10%–100%）。", color = Ash2, fontSize = 10.sp, lineHeight = 14.sp)
        DanmakuSectionDivider()
        DanmakuSliderRow(
            title = "最大行数",
            valueText = if (s.danmakuMaxLines <= 0) "不限" else "${s.danmakuMaxLines} 行",
            hint = "限制同屏弹幕轨道数；不限 = 按可用高度自动排满",
            value = s.danmakuMaxLines.toFloat().coerceIn(0f, 8f),
            min = 0f,
            max = 8f,
            steps = 7,
            onChange = { vm.setDanmakuMaxLines(it.roundToInt()) }
        )
        DanmakuSectionDivider()
        // 屏蔽关键词（纯本地过滤，不联网）
        Column(Modifier.fillMaxWidth()) {
            Text("屏蔽关键词", color = Chalk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text("空格、逗号或顿号分隔；命中的弹幕不显示，清空即恢复", color = Ash2, fontSize = 11.sp, lineHeight = 15.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = s.danmakuBlockKeywords,
                onValueChange = vm::setDanmakuBlockKeywords,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("例如：广告 加群、刷屏", color = Ash2, fontSize = 13.sp, maxLines = 1) },
                trailingIcon = {
                    if (s.danmakuBlockKeywords.isNotEmpty()) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable { vm.setDanmakuBlockKeywords("") }
                                .semantics { contentDescription = "清空屏蔽词" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = Ash, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                textStyle = TextStyle(color = Chalk, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentCyan.copy(alpha = 0.7f),
                    unfocusedBorderColor = HairlineStrong,
                    focusedContainerColor = Color(0x14FFFFFF),
                    unfocusedContainerColor = Color(0x0AFFFFFF),
                    cursorColor = AccentCyan
                )
            )
        }
    }
}
