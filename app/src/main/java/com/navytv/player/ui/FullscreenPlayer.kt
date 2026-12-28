package com.navytv.player.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

/** Fullscreen playback. The infobar is laid out from the skin's own InfoBar geometry. */
@Composable
fun FullscreenPlayer(
    ui: MainUi,
    accent: Color,
    player: ExoPlayer?,
    onExit: () -> Unit,
    onStep: (Int) -> Unit = {},
    onPick: (com.navytv.player.data.Channel) -> Unit = {},
    onSection: (String) -> Unit = {}
) {
    var showInfo by remember { mutableStateOf(true) }
    // 0 = nothing, 1 = the channel tree, 2 = the player options, 3 = the section card menu
    var overlay by remember { mutableStateOf(0) }
    var aspect by remember { mutableStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var stamp by remember { mutableLongStateOf(0L) }

    LaunchedEffect(showInfo, stamp) {
        if (showInfo) {
            delay(10000)
            showInfo = false
        }
    }

    // Hardware/gesture Back always unwinds: overlay -> info bar -> leave fullscreen.
    BackHandler(enabled = true) {
        when {
            overlay != 0 -> overlay = 0
            showInfo -> showInfo = false
            else -> onExit()
        }
    }

    // the fullscreen screen has to hold focus itself, otherwise the D-pad reaches nothing
    val rootFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(overlay) { if (overlay == 0) runCatching { rootFocus.requestFocus() } }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Back -> {
                        // the tree climbs one level per press, so it gets Back first
                        if (overlay == 1) return@onPreviewKeyEvent false
                        // back closes the overlay, then the banner, and only then leaves the player
                        when {
                            overlay != 0 -> overlay = 0
                            showInfo -> showInfo = false
                            else -> onExit()
                        }
                        return@onPreviewKeyEvent true
                    }
                    Key.DirectionCenter, Key.Enter -> {
                        // inside the card or the tree, OK belongs to the focused row
                        if (overlay != 0) return@onPreviewKeyEvent false
                        // otherwise OK brings the banner back for its five seconds
                        showInfo = true
                        stamp = System.currentTimeMillis()
                        return@onPreviewKeyEvent true
                    }
                    Key.DirectionUp, Key.DirectionDown -> {
                        // next / previous channel without leaving fullscreen; inside an overlay the
                        // keys belong to the overlay's own focus
                        if (overlay != 0) return@onPreviewKeyEvent false
                        onStep(if (event.key == Key.DirectionDown) 1 else -1)
                        showInfo = true
                        stamp = System.currentTimeMillis()
                        return@onPreviewKeyEvent true
                    }
                    Key.DirectionLeft -> {
                        // the tree owns left while it is open; Left closes card menu if open
                        when (overlay) {
                            1 -> return@onPreviewKeyEvent false
                            3 -> overlay = 0
                            else -> overlay = 1
                        }
                        return@onPreviewKeyEvent true
                    }
                    Key.Menu -> {
                        // the player's own options (picture, audio, subtitles) live on Menu
                        overlay = if (overlay == 2) 0 else 2
                        return@onPreviewKeyEvent true
                    }
                    Key.DirectionRight -> {
                        // Right closes player options when open; otherwise toggles channel options card
                        overlay = when (overlay) {
                            2, 3 -> 0
                            else -> 3
                        }
                        return@onPreviewKeyEvent true
                    }
                    else -> {
                        showInfo = true
                        stamp = System.currentTimeMillis()
                        false
                    }
                }
            }
    ) {
        if (player != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = aspect
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        this.player = player
                    }
                },
                update = { it.player = player; it.resizeMode = aspect },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize()
            )
        }
        if (showInfo && overlay == 0) {
            TvOsd(ui.toOsd(), Modifier.align(Alignment.BottomCenter), accent)
        }
        // a stream that failed says so on the picture, not only in the diagnostics
        if (ui.error != null && overlay == 0) {
            Box(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp)
                    .background(EcoGlass.surface, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    .border(1.dp, Accents.red.copy(alpha = 0.65f), androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Label(ui.error!!, 14.sp, EcoGlass.text, androidx.compose.ui.text.font.FontWeight.SemiBold)
            }
        }
        if (overlay == 3) {
            CardMenuOverlay(
                accent = accent,
                onTv = { overlay = 1 },
                onMovies = { overlay = 0; onSection("movies") },
                onShows = { overlay = 0; onSection("shows") },
                onSettings = { overlay = 0; onSection("settings") },
                onClose = { overlay = 0 }
            )
        }
        if (overlay == 1) {
            ChannelTreeOverlay(
                flat = true,
                ui = ui,
                accent = accent,
                onPick = { channel ->
                    overlay = 0
                    onPick(channel)
                },
                onClose = { overlay = 0 }
            )
        }
        if (overlay == 2) {
            PlayerOptionsOverlay(
                player = player,
                accent = accent,
                onAspect = { mode ->
                    aspect = when (mode) {
                        0 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        1 -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        2 -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        else -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    }
                },
                onClose = { overlay = 0 }
            )
        }
    }
}


/**
 * The splash: his four artwork layers, animated the way he approved it - the frame scales in, the
 * triangle follows, the leaf drops in and flutters about its stem, the wordmark fades up, then the
 * whole thing holds still. 2.0s, then the controller lifts it. Layers keep their own alpha, so the
 * leaf's soft edge and shadow stay translucent over the triangle.
 */
@Composable
fun StartupSplash(accent: Color) {
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        clock.animateTo(2.0f, androidx.compose.animation.core.tween(2000, easing = androidx.compose.animation.core.LinearEasing))
    }
    val t = clock.value
    fun ease(x: Float): Float { val c = x.coerceIn(0f, 1f); return 1f - (1f - c) * (1f - c) * (1f - c) }
    fun clamp01(x: Float) = x.coerceIn(0f, 1f)

    // the mark is 740 x 939 units: his mockup scaled so the frame is 740 wide
    val U = 939f
    val frameAlpha = clamp01(t / 0.18f)
    val frameScale = 0.90f + 0.10f * ease(t / 0.50f)
    val triP = clamp01((t - 0.25f) / 0.50f)
    val triScale = 0.55f + 0.45f * ease(triP)
    val triAlpha = clamp01(triP * 2.5f)
    val leafP = clamp01((t - 0.55f) / 0.40f)
    val leafAlpha = clamp01(leafP * 2.2f)
    // flutter: 3 diminishing swings about the stem end, settled at 1.50s
    var flutterAngle = 0f
    var breath = 1f
    if (t > 0.95f && t < 1.50f) {
        val u = (t - 0.95f) / 0.55f
        val win = 1f - u * u * (3f - 2f * u)
        flutterAngle = 5.5f * win * kotlin.math.sin((2.0 * Math.PI * 3.0 * u).toFloat())
        breath = 1f + 0.022f * win * kotlin.math.sin((2.0 * Math.PI * 1.5 * u + 0.6).toFloat())
    }
    val leafScale = (0.86f + 0.14f * ease(leafP)) * breath
    val wordP = clamp01((t - 1.05f) / 0.50f)

    Box(Modifier.fillMaxSize().background(Color(0xFF08080A)), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxHeight(0.87f)) {
            val unit = (maxHeight / U)
            val w = unit * 740f
            val h = maxHeight
            Box(Modifier.width(w).height(h)) {
                @Composable fun layer(res: Int, x: Float, y: Float, lw: Float, scale: Float, alpha: Float,
                          originX: Float = 0.5f, originY: Float = 0.5f, rotate: Float = 0f, dy: Float = 0f) {
                    if (alpha <= 0.001f) return
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(id = res),
                        contentDescription = null,
                        modifier = Modifier
                            .offset(x = unit * x, y = unit * (y + dy))
                            .width(unit * lw)
                            .graphicsLayer {
                                this.alpha = alpha
                                scaleX = scale; scaleY = scale
                                rotationZ = rotate
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(originX, originY)
                            },
                        contentScale = androidx.compose.ui.layout.ContentScale.FillWidth
                    )
                }
                layer(com.navytv.player.R.drawable.splash_frame, 0f, 65.3f, 740f, frameScale, frameAlpha)
                layer(com.navytv.player.R.drawable.splash_tri, 159.5f, 0f, 500f, triScale, triAlpha, dy = 14f * (1f - ease(triP)))
                layer(com.navytv.player.R.drawable.splash_leaf, 158.6f, 187.1f, 300.7f, leafScale, leafAlpha,
                      originX = 0.014f, originY = 0.99f, rotate = flutterAngle, dy = -16f * (1f - ease(leafP)))
                layer(com.navytv.player.R.drawable.splash_word, 48.6f, 698.7f, 661f, 0.94f + 0.06f * ease(wordP),
                      clamp01(wordP * 1.6f), dy = 26f * (1f - ease(wordP)))
            }
        }
    }
}
