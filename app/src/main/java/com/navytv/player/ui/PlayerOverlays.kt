package com.navytv.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.exoplayer.ExoPlayer
import com.navytv.player.data.Channel
import kotlinx.coroutines.delay

/**
 * The compact channel tree that opens over the picture. Groups are the top level, the group he is
 * watching is already open, and the playing channel is scrolled into view.
 */
@Composable
fun ChannelTreeOverlay(
    ui: MainUi,
    accent: Color,
    onPick: (Channel) -> Unit,
    onClose: () -> Unit,
    initialStage: Int = -1,
    /** one flat list of the group he is watching in: no drill-down, no levels */
    flat: Boolean = false
) {
    // One popup that drills down in place: playlists, then a playlist's groups, then its channels.
    // Each level keeps its own scroll position and the row he came from, so opening a group starts
    // at the playing channel and going back up lands on the group he opened, never at the top.
    val current = ui.current
    val playlists = remember(ui.channels) { ui.channels.mapNotNull { it.playlist }.distinct() }
    var level by remember { mutableStateOf(if (flat) 2 else if (initialStage >= 0) initialStage else if (playlists.size > 1) 0 else 1) }
    var playlist by remember { mutableStateOf(playlists.firstOrNull()) }
    var group by remember(playlist) { mutableStateOf<String?>(if (flat) current?.group else null) }

    val statePlaylists = rememberLazyListState()
    val stateGroups = rememberLazyListState()
    val stateChannels = rememberLazyListState()
    val state = when (level) {
        0 -> statePlaylists
        1 -> stateGroups
        else -> stateChannels
    }
    var pickPlaylist by remember { mutableStateOf(0) }
    var pickGroup by remember { mutableStateOf(0) }
    val focus = remember { FocusRequester() }

    val inPlaylist = remember(ui.channels, playlist, level) {
        if (playlist == null) ui.channels else ui.channels.filter { it.playlist == playlist }
    }
    // the groups of this playlist that are visible; hiding lives in Settings, not here
    val groupRows = remember(inPlaylist) {
        val seen = LinkedHashMap<String, Int>()
        for (c in inPlaylist) seen[c.group] = (seen[c.group] ?: 0) + 1
        seen.toList()
    }
    val channels = remember(inPlaylist, group) {
        if (group == null) inPlaylist else inPlaylist.filter { it.group == group }.ifEmpty { inPlaylist }
    }

    // the row this level should open on: the playlist and group he came from, the channel playing now
    val playingIndex = remember(channels, current) { channels.indexOfFirst { it.key == current?.key } }
    val target = when (level) {
        0 -> pickPlaylist
        1 -> pickGroup
        else -> if (playingIndex >= 0) playingIndex else 0
    }
    LaunchedEffect(level, playlist, group, target) {
        runCatching { state.scrollToItem((target - 2).coerceAtLeast(0)) }
        // the row has to exist before it can take focus
        delay(16)
        runCatching { focus.requestFocus() }
    }

    val title = when (level) {
        0 -> "القوائم"
        1 -> playlist ?: "المجموعات"
        else -> group ?: "القنوات"
    }
    val count = when (level) {
        0 -> playlists.size
        1 -> groupRows.size
        else -> channels.size
    }

    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.align(Alignment.TopEnd)
                    .padding(top = 24.dp, end = 24.dp)
                    .width(340.dp)
                    .fillMaxHeight()
                    .padding(bottom = 24.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(EcoGlass.surface)
                    .border(1.dp, EcoGlass.borderStrong, RoundedCornerShape(12.dp))
                    .padding(10.dp)
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key) {
                            // Left and Back both climb one level, and only close at the top
                            Key.DirectionLeft, Key.Back -> when {
                                flat -> { onClose(); true }
                                level == 2 -> { group = null; level = 1; true }
                                level == 1 -> if (playlists.size > 1) { playlist = null; level = 0; true } else { onClose(); true }
                                else -> { onClose(); true }
                            }
                            else -> false
                        }
                    }
            ) {
                Row(Modifier.fillMaxWidth().height(30.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(3.dp).height(15.dp).clip(RoundedCornerShape(2.dp)).background(accent))
                    Spacer(Modifier.width(8.dp))
                    Label(title, 13.sp, Color.White, FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                    Label("$count", 10.sp, Navy.dimmer)
                }
                Spacer(Modifier.height(6.dp))
                LazyColumn(state = state, modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    when (level) {
                        0 -> itemsIndexed(playlists, key = { _, p -> p }) { i, p ->
                            OverlayRow(
                                text = p,
                                trailing = "›",
                                accent = accent,
                                open = false,
                                indent = false,
                                modifier = if (i == target) Modifier.focusRequester(focus) else Modifier,
                                onClick = { pickPlaylist = i; playlist = p; level = 1 }
                            )
                        }
                        1 -> itemsIndexed(groupRows, key = { _, g -> g.first }) { i, (name, n) ->
                            OverlayRow(
                                text = channelLabel(name),
                                trailing = "$n  ›",
                                accent = accent,
                                open = false,
                                indent = false,
                                modifier = if (i == target) Modifier.focusRequester(focus) else Modifier,
                                onClick = { pickGroup = i; group = name; level = 2 }
                            )
                        }
                        else -> itemsIndexed(channels, key = { _, c -> c.key }) { i, ch ->
                            OverlayRow(
                                text = channelLabel(ch.name),
                                trailing = if (ch.key == current?.key) "▶" else "",
                                accent = accent,
                                open = false,
                                indent = false,
                                modifier = if (i == target) Modifier.focusRequester(focus) else Modifier,
                                channel = ch,
                                number = ch.number,
                                onClick = { onPick(ch) }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Label("Left رجوع  ·  OK فتح", 9.sp, Navy.dimmer, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun OverlayRow(
    text: String,
    trailing: String,
    accent: Color,
    open: Boolean,
    indent: Boolean,
    modifier: Modifier = Modifier,
    channel: com.navytv.player.data.Channel? = null,
    number: Int? = null,
    onFocus: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .height(if (indent) 32.dp else 38.dp)
            .padding(vertical = 1.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    focused -> EcoGlass.surfaceSolid
                    open -> EcoGlass.indigo.copy(alpha = 0.18f)
                    else -> Color.Transparent
                }
            )
            .then(if (focused) Modifier.ecoFocusHalo(true, radius = 10.dp, accent = accent) else Modifier)
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus?.invoke() }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (indent) Spacer(Modifier.width(14.dp))
        if (channel != null) {
            // the logo leads the row, on the right in RTL, then its number, then the name
            ChannelLogo(channel = channel, size = 18.dp, accent = accent)
            Spacer(Modifier.width(6.dp))
        }
        if (number != null) {
            Label(
                number.toString(),
                10.sp,
                if (focused) Color.White else Navy.dimmer,
                FontWeight.Medium,
                modifier = Modifier.width(26.dp)
            )
        }
        Label(
            text,
            if (indent) 12.sp else 13.sp,
            if (focused) Color.White else if (open) accent else Color(0xFFDCDEE2),
            if (focused || open) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Label(trailing, 10.sp, if (focused) Color.White else Navy.dimmer)
    }
}

/**
 * Player options, read from the player's own tracks. A row exists only when the stream really
 * carries it: no subtitles means no subtitles row, one audio track means no audio row.
 */
@Composable
fun PlayerOptionsOverlay(
    player: ExoPlayer?,
    accent: Color,
    onAspect: (Int) -> Unit,
    onClose: () -> Unit
) {
    var stamp by remember { mutableStateOf(0) }
    val firstOptFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        // tracks arrive a moment after playback starts; re-read a few times
        runCatching { firstOptFocus.requestFocus() }
        repeat(6) { stamp++; kotlinx.coroutines.delay(700) }
    }
    val tracks = remember(player, stamp) { runCatching { player?.currentTracks }.getOrNull() }

    Box(
        Modifier.fillMaxHeight().width(380.dp)
            .padding(10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(EcoGlass.surface)
            .border(1.dp, EcoGlass.borderStrong, RoundedCornerShape(12.dp))
            .padding(12.dp)
            .onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown && (e.key == Key.Back || e.key == Key.DirectionRight)) {
                    onClose()
                    true
                } else false
            }
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().height(30.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(4.dp).height(16.dp).clip(RoundedCornerShape(2.dp)).background(accent))
                Spacer(Modifier.width(8.dp))
                Label("الخيارات", 14.sp, Color.White, FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Label("يمين للإغلاق", 10.sp, Navy.dimmer)
            }
            Spacer(Modifier.height(6.dp))
            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val textGroups = tracks?.groups?.filter { it.type == C.TRACK_TYPE_TEXT }.orEmpty()
                if (textGroups.isNotEmpty()) {
                    item { SectionLabel("الترجمة", accent) }
                    item {
                        OverlayRow("إيقاف", if (player?.trackSelectionParameters?.disabledTrackTypes?.contains(C.TRACK_TYPE_TEXT) == true) "✓" else "", accent, false, true) {
                            player?.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                            stamp++
                        }
                    }
                    for (g in textGroups) {
                        val lang = g.mediaTrackGroup.getFormat(0).language ?: g.mediaTrackGroup.getFormat(0).label ?: ""
                        item {
                            OverlayRow("ترجمة $lang", if (g.isSelected) "✓" else "", accent, false, true) {
                                player?.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, 0)).build()
                                stamp++
                            }
                        }
                    }
                }
                val audioGroups = tracks?.groups?.filter { it.type == C.TRACK_TYPE_AUDIO }.orEmpty()
                if (audioGroups.size > 1) {
                    item { SectionLabel("الصوت", accent) }
                    for (g in audioGroups) {
                        val label = g.mediaTrackGroup.getFormat(0).label ?: g.mediaTrackGroup.getFormat(0).language ?: ""
                        item {
                            OverlayRow(label.ifBlank { "Audio" }, if (g.isSelected) "✓" else "", accent, false, true) {
                                player?.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                    .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, 0)).build()
                                stamp++
                            }
                        }
                    }
                }
                val videoGroups = tracks?.groups?.filter { it.type == C.TRACK_TYPE_VIDEO }.orEmpty()
                if (videoGroups.size > 1) {
                    item { SectionLabel("الجودة", accent) }
                    for (g in videoGroups) {
                        val h = g.mediaTrackGroup.getFormat(0).height
                        item {
                            OverlayRow(if (h > 0) "${h}p" else "Video", if (g.isSelected) "✓" else "", accent, false, true) {
                                player?.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                    .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, 0)).build()
                                stamp++
                            }
                        }
                    }
                }
                item { SectionLabel("أبعاد الصورة", accent) }
                item {
                    OverlayRow("ملء الشاشة", "", accent, false, true, Modifier.focusRequester(firstOptFocus)) { onAspect(0) }
                }
                item { OverlayRow("16:9", "", accent, false, true) { onAspect(1) } }
                item { OverlayRow("4:3", "", accent, false, true) { onAspect(2) } }
                item { OverlayRow("تكبير", "", accent, false, true) { onAspect(3) } }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, accent: Color) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Label(text, 11.sp, accent, FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.height(1.dp).weight(1f).background(accent.copy(alpha = 0.25f)))
    }
}

/**
 * TiviMate's first card: a small menu over the live picture with one icon row per section.
 * It is deliberately light - a card, four rows, the focused row filled - so it comes up on the
 * first press and the picture behind it keeps playing.
 */
@Composable
fun CardMenuOverlay(
    accent: Color,
    onTv: () -> Unit,
    onMovies: () -> Unit,
    onShows: () -> Unit,
    onSettings: () -> Unit,
    onClose: () -> Unit
) {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 56.dp, end = 40.dp)
                .width(228.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(EcoGlass.surface)
                .border(1.dp, EcoGlass.borderStrong, RoundedCornerShape(12.dp))
                .padding(10.dp)
        ) {
            MenuRow("القنوات", MenuIcon.Tv, accent, true, Modifier.focusRequester(focus), onTv)
            MenuRow("الأفلام", MenuIcon.Movies, accent, false, Modifier, onMovies)
            MenuRow("المسلسلات", MenuIcon.Shows, accent, false, Modifier, onShows)
            MenuRow("الإعدادات", MenuIcon.Settings, accent, false, Modifier, onSettings)
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x22FFFFFF)).padding(top = 4.dp))
            Spacer(Modifier.height(4.dp))
            Label("رجوع للإغلاق", 9.sp, Navy.dimmer, modifier = Modifier.padding(start = 8.dp, top = 2.dp))
        }
    }
}

enum class MenuIcon { Tv, Movies, Shows, Settings }

@Composable
private fun MenuRow(
    text: String,
    icon: MenuIcon,
    accent: Color,
    first: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .height(38.dp)
            .padding(vertical = 1.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) EcoGlass.surfaceSolid else Color.Transparent)
            .then(if (focused) Modifier.ecoFocusHalo(true, radius = 10.dp, accent = accent) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MenuGlyph(icon, if (focused) Color.White else accent)
        Spacer(Modifier.width(10.dp))
        Label(text, 13.sp, if (focused) Color.White else Color(0xFFDCDEE2), if (focused) FontWeight.Bold else FontWeight.Medium)
    }
}

/** four small shapes drawn here, so the card carries no bitmap and no extra dependency */
@Composable
private fun MenuGlyph(kind: MenuIcon, tint: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.6.dp.toPx()
        when (kind) {
            MenuIcon.Tv -> {
                drawRoundRect(tint, topLeft = androidx.compose.ui.geometry.Offset(0f, h * 0.1f), size = androidx.compose.ui.geometry.Size(w, h * 0.66f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f), style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                drawLine(tint, androidx.compose.ui.geometry.Offset(w * 0.3f, h * 0.95f), androidx.compose.ui.geometry.Offset(w * 0.7f, h * 0.95f), stroke)
            }
            MenuIcon.Movies -> {
                drawRoundRect(tint, size = androidx.compose.ui.geometry.Size(w, h), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f), style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.42f, h * 0.3f); lineTo(w * 0.68f, h * 0.5f); lineTo(w * 0.42f, h * 0.7f); close()
                }
                drawPath(p, tint)
            }
            MenuIcon.Shows -> {
                for (i in 0..2) {
                    val y = h * (0.22f + 0.28f * i)
                    drawLine(tint, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(w, y), stroke)
                }
            }
            MenuIcon.Settings -> {
                drawCircle(tint, radius = w * 0.28f, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                for (i in 0 until 6) {
                    val a = (Math.PI / 3 * i).toFloat()
                    drawLine(tint, androidx.compose.ui.geometry.Offset(w * 0.5f + kotlin.math.cos(a) * w * 0.36f, h * 0.5f + kotlin.math.sin(a) * h * 0.36f), androidx.compose.ui.geometry.Offset(w * 0.5f + kotlin.math.cos(a) * w * 0.48f, h * 0.5f + kotlin.math.sin(a) * h * 0.48f), stroke)
                }
            }
        }
    }
}
