package com.navytv.player.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.navytv.player.data.Channel
import com.navytv.player.data.ChannelMeta
import com.navytv.player.data.GroupOrder
import com.navytv.player.data.Programme
import com.navytv.player.data.Weather
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * The Guide screen following TiviMate 6.0.0 in the ECO dark glassmorphism system:
 * persistent left vertical icon rail, header with large clock/weather/date & status badges,
 * right-aligned category chips, now-playing preview card, and pinned-ruler / pinned-column
 * EPG grid with a single non-conflicting horizontal scroll offset, vertical LazyColumn,
 * smooth D-pad navigation, plain Arabic empty-guide rows, and a live now-line.
 */
@Composable
fun GuideScreen(
    ui: MainUi,
    accent: Color,
    day: Map<String, List<Programme>>,
    onSection: (String) -> Unit,
    onPlay: (Channel) -> Unit,
    onSettings: () -> Unit,
    onSearch: () -> Unit = {},
    onProfile: () -> Unit = {},
    windowStartMs: Long = 0L
) {
    val ordered = remember(ui.channels) {
        val grouped = ui.channels.groupBy { it.group }.toList()
        GroupOrder.sort(grouped) { it.first }.flatMap { it.second }.take(120)
    }
    var chip by remember { mutableStateOf(0) }
    val chips = listOf("All Channels", "Sports", "Entertainment", "News", "Movies")
    val shown = remember(ordered, chip) {
        if (chip == 0) ordered else ordered.filter { c ->
            val g = c.group.lowercase()
            when (chip) {
                1 -> g.contains("رياض") || g.contains("sport")
                2 -> g.contains("عام") || g.contains("entertain") || g.contains("متنوع") || g.contains("mbc") || g.contains("osn")
                3 -> g.contains("أخبار") || g.contains("اخبار") || g.contains("news")
                else -> g.contains("أفلام") || g.contains("افلام") || g.contains("movie") || g.contains("film")
            }
        }
    }

    // Live-ticking current clock for accurate now-line, progress percentage, and live outlines.
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val stepMs = 30L * 60_000L
    val fromMs = remember(windowStartMs) {
        if (windowStartMs > 0L) windowStartMs
        else (System.currentTimeMillis() / stepMs) * stepMs - stepMs
    }
    val toMs = fromMs + 4L * 3600_000L
    val pxPerMin = 4.2f
    val totalGridWidth = (((toMs - fromMs) / 60000f) * pxPerMin).dp
    val channelColW = 212.dp

    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val vState = rememberLazyListState()
    // Single horizontal scroll position shared via offset() + clipToBounds() so rows & ruler never fight.
    val hScroll = rememberScrollState()

    var focusedChannel by remember(shown) { mutableStateOf(shown.firstOrNull()) }
    var focusedProgramme by remember(shown) { mutableStateOf<Programme?>(null) }
    var focusedOnProgramme by remember { mutableStateOf(false) }

    val channelRequesters = remember(shown) {
        HashMap<String, FocusRequester>(shown.size)
    }
    val firstRowFocus = remember { FocusRequester() }
    LaunchedEffect(shown) {
        val first = shown.firstOrNull()
        focusedChannel = first
        focusedProgramme = first?.let { ch ->
            day[ch.key]?.firstOrNull { p -> p.startMs <= nowMs && p.endMs > nowMs }
        }
        focusedOnProgramme = false
        if (first != null) {
            delay(30)
            runCatching { firstRowFocus.requestFocus() }
        }
    }
    LaunchedEffect(day, focusedChannel?.key) {
        if (!focusedOnProgramme) {
            focusedProgramme = focusedChannel?.let { ch ->
                day[ch.key]?.firstOrNull { p -> p.startMs <= nowMs && p.endMs > nowMs }
            }
        }
    }

    // Back climbs one level inside Guide: programme block -> channel column -> All Channels -> exit.
    BackHandler(enabled = focusedOnProgramme || chip != 0) {
        when {
            focusedOnProgramme -> {
                focusedOnProgramme = false
                focusedProgramme = focusedChannel?.let { ch ->
                    day[ch.key]?.firstOrNull { p -> p.startMs <= nowMs && p.endMs > nowMs }
                }
                val key = focusedChannel?.key
                if (key != null) runCatching { channelRequesters[key]?.requestFocus() }
            }
            chip != 0 -> chip = 0
        }
    }

    fun currentProgrammeOf(ch: Channel?): Programme? =
        ch?.let { c -> day[c.key]?.firstOrNull { p -> p.startMs <= nowMs && p.endMs > nowMs } }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(EcoGlass.bg, EcoGlass.bgDeep)))
        ) {
            /* ---------------- persistent left rail ---------------- */
            EcoRail(
                active = RailSection.Guide,
                accent = accent,
                onSelect = { section ->
                    when (section) {
                        RailSection.Profile -> onProfile()
                        RailSection.Search -> onSearch()
                        RailSection.Live -> onSection("live")
                        RailSection.Guide -> Unit
                        RailSection.Movies -> onSection("movies")
                        RailSection.Series -> onSection("series")
                        RailSection.Settings -> onSettings()
                    }
                }
            )

            /* ---------------- main content ---------------- */
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                /* ---------------- header: clock, weather, date, chips ---------------- */
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = ui.clock.ifBlank { fmt(nowMs) },
                                color = Color.White,
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = NavyFonts.clock
                            )
                            Spacer(Modifier.width(12.dp))
                            if (ui.weatherTemp != null) {
                                Text(
                                    text = "${ui.weatherTemp}°C",
                                    color = EcoGlass.cyan,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = NavyFonts.latin
                                )
                                if (ui.weatherCode >= 0) {
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = Weather.label(ui.weatherCode),
                                        color = EcoGlass.dim,
                                        fontSize = 12.sp,
                                        fontFamily = NavyFonts.latin
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Label(ui.dateLine, 12.sp, EcoGlass.dim)
                            Spacer(Modifier.width(10.dp))
                            listOf("4K", "Wi-Fi", "Cast", "ECO").forEach { badge ->
                                Box(
                                    Modifier
                                        .padding(end = 6.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(EcoGlass.surfaceAlt)
                                        .border(1.dp, EcoGlass.border, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = badge,
                                        color = if (badge == "ECO") accent else EcoGlass.dim,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = NavyFonts.latin
                                    )
                                }
                            }
                        }
                    }

                    // Right-aligned category chips
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        chips.forEachIndexed { i, title ->
                            CategoryChip(
                                text = title,
                                selected = i == chip,
                                accent = accent,
                                onClick = { chip = i }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                /* ---------------- now-playing preview card ---------------- */
                GuidePreviewCard(
                    ui = ui,
                    channel = focusedChannel,
                    programme = focusedProgramme ?: currentProgrammeOf(focusedChannel),
                    nowMs = nowMs,
                    accent = accent
                )

                Spacer(Modifier.height(10.dp))

                /* ---------------- guide grid with pinned ruler & channel column ---------------- */
                val timeLabels = remember(fromMs) {
                    (0..8).map { k ->
                        val t = fromMs + k * stepMs
                        val cal = Calendar.getInstance().apply { timeInMillis = t }
                        val h = cal.get(Calendar.HOUR_OF_DAY)
                        val m = cal.get(Calendar.MINUTE)
                        val ampm = if (h < 12) "AM" else "PM"
                        val h12 = when { h == 0 -> 12; h > 12 -> h - 12; else -> h }
                        val label = if (m == 0) "$h12:00 $ampm" else "$h12:30 $ampm"
                        label to (((t - fromMs) / 60000f) * pxPerMin).dp
                    }
                }
                val nowX = (((nowMs - fromMs) / 60000f) * pxPerMin).dp

                BoxWithConstraints(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(EcoGlass.bgDeep.copy(alpha = 0.85f))
                        .border(1.dp, EcoGlass.border, RoundedCornerShape(12.dp))
                ) {
                    val viewportW = (maxWidth - channelColW - 1.dp).coerceAtLeast(100.dp)
                    val viewportPx = with(density) { viewportW.toPx() }
                    val totalGridPx = with(density) { totalGridWidth.toPx() }
                    val maxScrollPx = (totalGridPx - viewportPx).coerceAtLeast(0f).roundToInt()

                    fun ensureVisibleX(startX: Dp, endX: Dp) {
                        val sPx = with(density) { startX.toPx() }
                        val ePx = with(density) { endX.toPx() }
                        val cur = hScroll.value.toFloat()
                        val target = when {
                            sPx < cur + 16f -> (sPx - 24f).coerceIn(0f, maxScrollPx.toFloat())
                            ePx > cur + viewportPx - 16f -> (ePx - viewportPx + 24f).coerceIn(0f, maxScrollPx.toFloat())
                            else -> cur
                        }.roundToInt()
                        if (target != hScroll.value) {
                            scope.launch { runCatching { hScroll.animateScrollTo(target) } }
                        }
                    }

                    Column(Modifier.fillMaxSize()) {
                        // Pinned time ruler row (never scrolls vertically)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(30.dp)
                                .background(EcoGlass.surfaceAlt)
                        ) {
                            Box(
                                Modifier
                                    .width(channelColW)
                                    .fillMaxHeight()
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Label("القنوات (${shown.size})", 11.sp, EcoGlass.dim, FontWeight.SemiBold)
                            }
                            Box(Modifier.width(1.dp).fillMaxHeight().background(EcoGlass.border))
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clipToBounds()
                                    .scrollable(
                                        state = hScroll,
                                        orientation = Orientation.Horizontal,
                                        reverseDirection = true
                                    )
                            ) {
                                Box(
                                    Modifier
                                        .width(totalGridWidth)
                                        .fillMaxHeight()
                                        .offset { IntOffset(-hScroll.value.coerceIn(0, maxScrollPx), 0) }
                                ) {
                                    timeLabels.forEach { (label, x) ->
                                        Box(
                                            Modifier
                                                .offset(x = x)
                                                .width(1.dp)
                                                .fillMaxHeight()
                                                .background(EcoGlass.border.copy(alpha = 0.45f))
                                        )
                                        Text(
                                            text = label,
                                            color = EcoGlass.dim,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            fontFamily = NavyFonts.latin,
                                            modifier = Modifier.offset(x = x + 6.dp, y = 8.dp)
                                        )
                                    }
                                    if (nowMs in fromMs..toMs) {
                                        Box(
                                            Modifier
                                                .offset(x = nowX - 1.dp)
                                                .width(2.dp)
                                                .fillMaxHeight()
                                                .background(accent)
                                        )
                                    }
                                }
                            }
                        }

                        Box(Modifier.fillMaxWidth().height(1.dp).background(EcoGlass.border))

                        if (shown.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Label(
                                    if (ui.loading || ui.refreshing) "جاري تحميل القنوات..." else "لا توجد قنوات في هذا التصنيف",
                                    13.sp,
                                    EcoGlass.dim
                                )
                            }
                        } else {
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                LazyColumn(
                                    state = vState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .scrollable(
                                            state = hScroll,
                                            orientation = Orientation.Horizontal,
                                            reverseDirection = true
                                        ),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    itemsIndexed(shown, key = { _, ch -> ch.key }) { rowIdx, ch ->
                                        val chanReq = channelRequesters.getOrPut(ch.key) {
                                            if (rowIdx == 0) firstRowFocus else FocusRequester()
                                        }
                                        GuideGridRow(
                                            channel = ch,
                                            programmes = day[ch.key].orEmpty(),
                                            fromMs = fromMs,
                                            toMs = toMs,
                                            nowMs = nowMs,
                                            pxPerMin = pxPerMin,
                                            totalGridWidth = totalGridWidth,
                                            channelColW = channelColW,
                                            scrollPx = hScroll.value.coerceIn(0, maxScrollPx),
                                            isSelectedChannel = focusedChannel?.key == ch.key,
                                            accent = accent,
                                            channelFocusReq = chanReq,
                                            onFocusChannel = {
                                                focusedChannel = ch
                                                focusedProgramme = currentProgrammeOf(ch)
                                                focusedOnProgramme = false
                                            },
                                            onFocusProgramme = { prog, sX, eX ->
                                                focusedChannel = ch
                                                focusedProgramme = prog
                                                focusedOnProgramme = true
                                                ensureVisibleX(sX, eX)
                                            },
                                            onReturnToChannel = {
                                                focusedOnProgramme = false
                                                focusedProgramme = currentProgrammeOf(ch)
                                                runCatching { chanReq.requestFocus() }
                                            },
                                            onPlay = { onPlay(ch) }
                                        )
                                    }
                                }

                                // Vertical now-line spanning the grid timeline area (stays synced with hScroll)
                                if (nowMs in fromMs..toMs) {
                                    Row(Modifier.fillMaxSize()) {
                                        Spacer(Modifier.width(channelColW + 1.dp))
                                        Box(
                                            Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .clipToBounds()
                                        ) {
                                            Box(
                                                Modifier
                                                    .offset {
                                                        val lineX = with(density) { nowX.toPx() } - hScroll.value.coerceIn(0, maxScrollPx)
                                                        IntOffset((lineX - 1f).roundToInt(), 0)
                                                    }
                                                    .width(2.dp)
                                                    .fillMaxHeight()
                                                    .background(accent.copy(alpha = 0.85f))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(
    text: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(
                when {
                    focused -> EcoGlass.surfaceSolid
                    selected -> EcoGlass.surfaceSolid.copy(alpha = 0.92f)
                    else -> EcoGlass.surfaceAlt.copy(alpha = 0.72f)
                }
            )
            .ecoFocusHalo(focused = focused, selected = selected, radius = 22.dp, accent = accent)
            .focusable()
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected || focused) Color.White else EcoGlass.dim,
            fontSize = 11.sp,
            fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Medium,
            fontFamily = NavyFonts.latin,
            maxLines = 1
        )
    }
}

private fun channelResolutionHint(ui: MainUi, channel: Channel?): String {
    if (channel != null && ui.current?.key == channel.key) {
        val res = ui.stats.resolution
        if (res.isNotBlank() && res != "—") {
            return when {
                res.contains("2160") || res.contains("4K", ignoreCase = true) -> "4K"
                res.contains("1080") -> "FHD"
                res.contains("720") -> "HD"
                else -> "SD"
            }
        }
    }
    val raw = channel?.name.orEmpty()
    return when {
        Regex("\\b(4K|UHD|2160p?)\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> "4K"
        Regex("\\b(FHD|1080p?)\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> "FHD"
        Regex("\\b(HD|720p?)\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> "HD"
        Regex("\\bSD\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> "SD"
        else -> "SD"
    }
}

@Composable
private fun GuidePreviewCard(
    ui: MainUi,
    channel: Channel?,
    programme: Programme?,
    nowMs: Long,
    accent: Color
) {
    val isLiveProgramme = programme == null || (nowMs in programme.startMs until programme.endMs)
    val progress = if (programme != null && programme.endMs > programme.startMs) {
        ((nowMs - programme.startMs).toFloat() / (programme.endMs - programme.startMs)).coerceIn(0f, 1f)
    } else 0f
    val pct = (progress * 100f).roundToInt()
    val resBadge = channelResolutionHint(ui, channel)
    val description = programme?.desc?.takeIf { it.isNotBlank() }
        ?: ui.infoExtract?.takeIf { it.isNotBlank() && programme != null && ui.infoTitle == programme.title }
    val metaCountry = channel?.let { ChannelMeta.country(it) }
    val metaLang = channel?.let { ChannelMeta.language(it) }

    Row(
        Modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(EcoGlass.surface)
            .border(1.dp, EcoGlass.borderStrong, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            Modifier.weight(1f).padding(end = 14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChannelLogo(channel = channel, size = 24.dp, accent = accent)
                Spacer(Modifier.width(8.dp))
                Label(
                    channel?.let { channelLabel(it.name) } ?: "—",
                    15.sp,
                    Color.White,
                    FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(Modifier.width(10.dp))
                if (channel != null) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(EcoGlass.bgDeep)
                            .border(1.dp, EcoGlass.border, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Label(channelLabel(channel.group), 9.sp, EcoGlass.dim)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Label(
                programme?.title ?: "لا يوجد دليل لهذه القناة",
                16.sp,
                if (programme != null) EcoGlass.text else EcoGlass.dim,
                FontWeight.SemiBold,
                maxLines = 1
            )
            if (programme != null) {
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0x3394A3B8))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(progress.coerceIn(0.01f, 1f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(accent)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "$pct%",
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = NavyFonts.latin
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "${fmt(programme.startMs)} - ${fmt(programme.endMs)}",
                        color = EcoGlass.dim,
                        fontSize = 10.sp,
                        fontFamily = NavyFonts.latin
                    )
                }
                if (!description.isNullOrBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Label(description, 11.sp, EcoGlass.dim, maxLines = 2)
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RatingBadge(resBadge, EcoGlass.cyan)
                    programme.category?.takeIf { it.isNotBlank() }?.let { RatingBadge(it, EcoGlass.indigo) }
                    programme.year?.takeIf { it.isNotBlank() }?.let { RatingBadge(it, EcoGlass.dim) }
                    if (programme.category.isNullOrBlank() && metaCountry != null) RatingBadge(metaCountry, EcoGlass.indigo)
                    if (programme.year.isNullOrBlank() && metaLang != null) RatingBadge(metaLang, EcoGlass.dim)
                }
            } else {
                Spacer(Modifier.height(6.dp))
                Label("اضغط OK لتشغيل القناة مباشرة.", 11.sp, EcoGlass.dimmer)
            }
        }

        // Thumbnail preview box with LIVE/NEXT & resolution badges + optional guide art + channel logo
        Box(
            Modifier
                .width(184.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF1E3A5F), EcoGlass.bgDeep)))
                .border(1.dp, EcoGlass.borderStrong, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (!programme?.icon.isNullOrBlank()) {
                AsyncImage(
                    model = programme?.icon,
                    contentDescription = programme?.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(Modifier.fillMaxSize().background(Color(0x990B1220)))
            }
            ChannelLogo(channel = channel, size = 48.dp, accent = accent)
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (isLiveProgramme) EcoGlass.live else EcoGlass.indigo)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        if (isLiveProgramme) "LIVE" else "NEXT",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = NavyFonts.latin
                    )
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xCC0F172A))
                        .border(1.dp, EcoGlass.border, RoundedCornerShape(5.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(resBadge, color = EcoGlass.cyan, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, fontFamily = NavyFonts.latin)
                }
            }
        }
    }
}

@Composable
private fun RatingBadge(text: String, color: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp)
    ) {
        Label(text, 9.sp, color, FontWeight.SemiBold)
    }
}

@Composable
private fun GuideGridRow(
    channel: Channel,
    programmes: List<Programme>,
    fromMs: Long,
    toMs: Long,
    nowMs: Long,
    pxPerMin: Float,
    totalGridWidth: Dp,
    channelColW: Dp,
    scrollPx: Int,
    isSelectedChannel: Boolean,
    accent: Color,
    channelFocusReq: FocusRequester,
    onFocusChannel: () -> Unit,
    onFocusProgramme: (Programme, Dp, Dp) -> Unit,
    onReturnToChannel: () -> Unit,
    onPlay: () -> Unit
) {
    var channelFocused by remember { mutableStateOf(false) }
    val visible = remember(programmes, fromMs, toMs) {
        programmes.filter { it.endMs > fromMs && it.startMs < toMs }.sortedBy { it.startMs }
    }
    val progRequesters = remember(visible) { List(visible.size) { FocusRequester() } }
    val liveIndex = remember(visible, nowMs) {
        visible.indexOfFirst { it.startMs <= nowMs && it.endMs > nowMs }.takeIf { it >= 0 } ?: 0
    }

    Row(Modifier.fillMaxWidth().height(50.dp)) {
        // Pinned channel cell (number, logo, name)
        Row(
            Modifier
                .width(channelColW)
                .fillMaxHeight()
                .background(
                    when {
                        channelFocused -> Color(0xCC24344D)
                        isSelectedChannel -> EcoGlass.surfaceSolid.copy(alpha = 0.85f)
                        else -> EcoGlass.surfaceAlt.copy(alpha = 0.72f)
                    }
                )
                .then(
                    if (channelFocused) Modifier.ecoFocusHalo(focused = true, radius = 6.dp, accent = accent)
                    else Modifier.border(0.5.dp, EcoGlass.border)
                )
                .focusRequester(channelFocusReq)
                .onPreviewKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionRight && progRequesters.isNotEmpty()) {
                        runCatching { progRequesters[liveIndex].requestFocus() }
                        true
                    } else false
                }
                .focusable()
                .onFocusChanged {
                    channelFocused = it.isFocused
                    if (it.isFocused) onFocusChannel()
                }
                .clickable(onClick = onPlay)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = channel.number.toString().padStart(3, '0'),
                color = EcoGlass.dimmer,
                fontSize = 10.sp,
                fontFamily = NavyFonts.latin,
                modifier = Modifier.width(26.dp)
            )
            ChannelLogo(channel = channel, size = 24.dp, accent = accent)
            Spacer(Modifier.width(8.dp))
            Label(
                channelLabel(channel.name),
                12.sp,
                if (channelFocused || isSelectedChannel) Color.White else EcoGlass.text,
                if (channelFocused || isSelectedChannel) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        }

        Box(Modifier.width(1.dp).fillMaxHeight().background(EcoGlass.border))

        // Clipped timeline viewport synced to shared scrollPx (zero fighting ScrollStates)
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clipToBounds()
        ) {
            if (visible.isEmpty()) {
                var focusedEmpty by remember { mutableStateOf(false) }
                // Pinned inside the visible viewport so the Arabic empty-guide label never scrolls away
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(EcoGlass.surface.copy(alpha = 0.45f))
                        .then(
                            if (focusedEmpty) Modifier.ecoFocusHalo(focused = true, radius = 8.dp, accent = accent)
                            else Modifier.border(0.5.dp, EcoGlass.border, RoundedCornerShape(8.dp))
                        )
                        .onPreviewKeyEvent { e ->
                            if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionLeft) {
                                onReturnToChannel()
                                true
                            } else false
                        }
                        .focusable()
                        .onFocusChanged {
                            focusedEmpty = it.isFocused
                            if (it.isFocused) onFocusChannel()
                        }
                        .clickable(onClick = onPlay)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Label("لا يوجد دليل لهذه القناة", 11.sp, EcoGlass.dimmer)
                }
            } else {
                Box(
                    Modifier
                        .width(totalGridWidth)
                        .fillMaxHeight()
                        .offset { IntOffset(-scrollPx, 0) }
                ) {
                    visible.forEachIndexed { idx, p ->
                        val startX = (((p.startMs.coerceAtLeast(fromMs) - fromMs) / 60000f) * pxPerMin).dp
                        val endX = (((p.endMs.coerceAtMost(toMs) - fromMs) / 60000f) * pxPerMin).dp
                        val w = (endX - startX).coerceAtLeast(54.dp)
                        val live = p.startMs <= nowMs && p.endMs > nowMs
                        var progFocused by remember { mutableStateOf(false) }
                        Box(
                            Modifier
                                .offset(x = startX)
                                .width(w - 2.dp)
                                .fillMaxHeight()
                                .padding(vertical = 2.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        progFocused -> Color(0xE6263A59)
                                        live -> Color(0xCC22334C)
                                        else -> EcoGlass.surface.copy(alpha = 0.72f)
                                    }
                                )
                                .ecoFocusHalo(focused = progFocused, selected = live, radius = 8.dp, accent = accent)
                                .focusRequester(progRequesters[idx])
                                .onPreviewKeyEvent { e ->
                                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when (e.key) {
                                        Key.DirectionLeft -> {
                                            if (idx > 0) runCatching { progRequesters[idx - 1].requestFocus() }
                                            else onReturnToChannel()
                                            true
                                        }
                                        Key.DirectionRight -> {
                                            if (idx + 1 < progRequesters.size) runCatching { progRequesters[idx + 1].requestFocus() }
                                            true
                                        }
                                        else -> false
                                    }
                                }
                                .focusable()
                                .onFocusChanged {
                                    progFocused = it.isFocused
                                    if (it.isFocused) onFocusProgramme(p, startX, startX + w)
                                }
                                .clickable(onClick = onPlay)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Column {
                                Text(
                                    text = p.title,
                                    color = if (progFocused || live) Color.White else EcoGlass.text,
                                    fontSize = 11.sp,
                                    fontWeight = if (progFocused || live) FontWeight.SemiBold else FontWeight.Normal,
                                    fontFamily = NavyFonts.forText(p.title),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${fmt(p.startMs)} - ${fmt(p.endMs)}",
                                    color = if (live) accent else EcoGlass.dim,
                                    fontSize = 9.sp,
                                    fontFamily = NavyFonts.latin,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
