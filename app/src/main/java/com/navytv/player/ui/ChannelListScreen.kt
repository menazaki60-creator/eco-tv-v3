package com.navytv.player.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.State
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.delay
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.navytv.player.data.Channel
import com.navytv.player.data.ChannelMeta
import com.navytv.player.data.Episode
import com.navytv.player.data.Programme

/**
 * The main screen, in the way TiviMate lays it out: a channel column on the left with its group
 * in the header, and on the right a 16:9 preview with the selected channel's programmes under it.
 * Flat rows, thin separators, one accent colour for the focused row. No touch anywhere: every
 * destination is a fixed strip at the top of the column, one press up from the list.
 */

private val BG get() = EcoGlass.bg
private val PANEL get() = EcoGlass.surface
private val SEP get() = EcoGlass.border
private val TEXT get() = EcoGlass.text
private val DIM get() = EcoGlass.dim
private val DIMMER get() = EcoGlass.dimmer

private enum class Tab(val label: String) {
    All("All"), Groups("Groups"), Favourites("Favourites"), Guide("Guide"),
    Movies("Movies"), Series("Series"), Settings("Settings")
}

private sealed class Item {
    data class Row(val channel: Channel) : Item()
    data class SeriesRow(val channel: Channel) : Item()
    data class SeasonHead(val season: Int) : Item()
    data class EpisodeRow(val episode: Episode) : Item()
    data class GuideRow(val programme: Programme) : Item()
    data class GroupRow(val name: String, val count: Int) : Item()
}

@Composable
fun ChannelListScreen(
    ui: MainUi,
    accent: Color,
    player: ExoPlayer?,
    /** the focused channel and its programme, read only by the right pane */
    focusState: State<FocusInfo>? = null,
    focusedKey: String? = null,
    onChannel: (Channel) -> Unit,
    onSettings: () -> Unit,
    onGuideScreen: () -> Unit = {},
    onLinkGuide: () -> Unit,
    onNeedVod: () -> Unit = {},
    onNeedSeries: () -> Unit = {},
    onSeries: (Channel) -> Unit = {},
    onCloseSeries: () -> Unit = {},
    onEpisode: (Episode, String, String?) -> Unit = { _, _, _ -> },
    onGuideChannel: (Channel) -> Unit = {},
    onCloseGuide: () -> Unit = {},
    onVod: (Channel) -> Unit = {},
    onCloseVod: () -> Unit = {},
    onPlayVod: (Channel) -> Unit = {},
    onPeekVod: (Channel) -> Unit = {},
    onFocusChannel: (Channel) -> Unit = {},
    initialSection: String? = null,
    onSectionConsumed: () -> Unit = {},
    initialMenuOpen: Boolean = false,
    /** kept above this screen so the list is where he left it after playback */
    listState: androidx.compose.foundation.lazy.LazyListState? = null,
    listSig: String = "",
    onListSig: (String) -> Unit = {},
    onSearch: () -> Unit = {},
    onProfile: () -> Unit = {}
) {
    var tab by remember { mutableStateOf(Tab.All) }
    var openGroup by remember { mutableStateOf<String?>(null) }
    var groupsOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(initialMenuOpen) }
    // the grid keeps its place and its category when he comes back to it
    val moviePage = rememberLazyListState()
    val showPage = rememberLazyListState()
    LaunchedEffect(initialMenuOpen) { if (initialMenuOpen) menuOpen = true }
    LaunchedEffect(initialSection) {
        when (initialSection) {
            "movies" -> { tab = Tab.Movies; onNeedVod() }
            "shows" -> { tab = Tab.Series; onNeedSeries() }
            "tv" -> tab = Tab.All
        }
        if (initialSection != null) onSectionConsumed()
    }

    fun switchTo(t: Tab) {
        if (t == Tab.Guide) {
            menuOpen = false
            onGuideScreen()
            return
        }
        if (t == Tab.Settings) {
            // Settings is its own screen, not a list tab
            menuOpen = false
            onSettings()
            return
        }
        tab = t
        openGroup = null
        groupsOpen = false
        menuOpen = false
        if (t == Tab.Movies) onNeedVod()
        if (t == Tab.Series) onNeedSeries()
    }

    BackHandler(
        enabled = menuOpen || groupsOpen || openGroup != null || ui.seriesDetail != null || ui.seriesDetailLoading ||
            ui.vodDetail != null || ui.vodDetailLoading || ui.guideChannel != null
    ) {
        when {
            menuOpen -> menuOpen = false
            groupsOpen -> groupsOpen = false
            ui.vodDetail != null || ui.vodDetailLoading -> onCloseVod()
            ui.seriesDetail != null || ui.seriesDetailLoading -> onCloseSeries()
            ui.guideChannel != null -> onCloseGuide()
            else -> openGroup = null
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(EcoGlass.bg, EcoGlass.bgDeep)))
        ) {
            val activeRail = when (tab) {
                Tab.Movies -> RailSection.Movies
                Tab.Series -> RailSection.Series
                else -> RailSection.Live
            }
            EcoRail(
                active = activeRail,
                accent = accent,
                onSelect = { section ->
                    when (section) {
                        RailSection.Profile -> onProfile()
                        RailSection.Search -> onSearch()
                        RailSection.Live -> switchTo(Tab.All)
                        RailSection.Guide -> switchTo(Tab.Guide)
                        RailSection.Movies -> switchTo(Tab.Movies)
                        RailSection.Series -> switchTo(Tab.Series)
                        RailSection.Settings -> switchTo(Tab.Settings)
                    }
                }
            )
            Box(Modifier.weight(1f).fillMaxHeight()) {
                if (tab == Tab.Movies || tab == Tab.Series) {
                    VodRowsScreen(
                        ui = ui,
                        accent = accent,
                        series = tab == Tab.Series,
                        pageState = if (tab == Tab.Series) showPage else moviePage,
                        onNeedData = { if (tab == Tab.Series) onNeedSeries() else onNeedVod() },
                        onPeek = onPeekVod,
                        onOpen = { if (tab == Tab.Series) onSeries(it) else onVod(it) },
                        onPlay = onPlayVod,
                        onEpisode = onEpisode
                    )
                } else {
                    Row(Modifier.fillMaxSize().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(
                            Modifier.weight(0.39f).fillMaxHeight()
                                .clip(RoundedCornerShape(12.dp))
                                .background(EcoGlass.surfaceAlt)
                                .border(1.dp, EcoGlass.border, RoundedCornerShape(12.dp))
                        ) {
                            GroupHeader(
                                ui = ui,
                                tab = tab,
                                openGroup = openGroup,
                                groupsOpen = groupsOpen,
                                accent = accent,
                                onOpen = { groupsOpen = !groupsOpen }
                            )
                            Box(Modifier.fillMaxWidth().height(1.dp).background(SEP))
                            ContentList(
                                modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 6.dp, vertical = 4.dp),
                                ui = ui,
                                tab = tab,
                                accent = accent,
                                openGroup = openGroup,
                                groupsOpen = groupsOpen,
                                focusedKey = focusedKey,
                                listState = listState,
                                listSig = listSig,
                                onListSig = onListSig,
                                onChannel = onChannel,
                                onFocusChannel = onFocusChannel,
                                onGroup = { name ->
                                    groupsOpen = false
                                    when (name) {
                                        "المفضلة" -> switchTo(Tab.Favourites)
                                        "كل القنوات" -> {
                                            tab = Tab.All
                                            openGroup = null
                                        }
                                        else -> {
                                            if (tab == Tab.Groups) openGroup = name
                                            else openGroup = if (openGroup == name) null else name
                                        }
                                    }
                                },
                                onSeries = onSeries,
                                onEpisode = onEpisode,
                                onGuideChannel = onGuideChannel
                            )
                        }
                        Column(
                            Modifier.weight(0.61f).fillMaxHeight()
                                .clip(RoundedCornerShape(12.dp))
                                .background(EcoGlass.surfaceAlt)
                                .border(1.dp, EcoGlass.border, RoundedCornerShape(12.dp))
                        ) {
                            LivePane(ui = ui, accent = accent, player = player, focusState = focusState)
                        }
                    }
                }
                if (menuOpen) {
                    SideMenu(
                        tab = tab,
                        accent = accent,
                        onPick = { switchTo(it) },
                        onClose = { menuOpen = false }
                    )
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ side menu */

/**
 * Left opens this and nothing else lives on screen permanently: Live, Movies, Shows, Guide and
 * Settings, the way TiviMate's side menu works. Right or Back closes it.
 */
@Composable
private fun SideMenu(tab: Tab, accent: Color, onPick: (Tab) -> Unit, onClose: () -> Unit) {
    val entries = listOf(
        Tab.All to "LIVE",
        Tab.Movies to "MOVIES",
        Tab.Series to "SHOWS",
        Tab.Guide to "GUIDE",
        Tab.Settings to "SETTINGS"
    )
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }
    Row(Modifier.fillMaxSize()) {
        Column(
            Modifier.width(260.dp).fillMaxHeight()
                .background(EcoGlass.rail)
                .border(1.dp, EcoGlass.border)
                .padding(vertical = 18.dp, horizontal = 10.dp)
        ) {
            Label(Brand.name, 16.sp, TEXT, FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp))
            Spacer(Modifier.height(14.dp))
            entries.forEachIndexed { i, (t, name) ->
                var focused by remember { mutableStateOf(false) }
                Row(
                    Modifier.fillMaxWidth().height(44.dp)
                        .padding(vertical = 2.dp)
                        .then(if (i == 0) Modifier.focusRequester(requester) else Modifier)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (focused) EcoGlass.surfaceSolid else Color.Transparent)
                        .then(if (focused) Modifier.ecoFocusHalo(true, radius = 10.dp, accent = accent) else Modifier)
                        .onFocusChanged { focused = it.isFocused }
                        .clickable { onPick(t) }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.width(3.dp).height(if (focused || tab == t) 22.dp else 10.dp).background(if (focused || tab == t) accent else Color.Transparent))
                    Spacer(Modifier.width(12.dp))
                    Label(name, 14.sp, if (focused) Color.White else if (tab == t) accent else DIM, FontWeight.SemiBold)
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight().background(Color(0x99020617)).clickable(onClick = onClose))
    }
}

/* ------------------------------------------------------------------ left column */

@Composable
private fun GroupHeader(
    ui: MainUi,
    tab: Tab,
    openGroup: String?,
    groupsOpen: Boolean,
    accent: Color,
    onOpen: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val name = if (groupsOpen) "المجموعات" else when (tab) {
        Tab.Groups -> openGroup ?: "المجموعات"
        Tab.Favourites -> "المفضلة"
        Tab.Movies -> "الأفلام"
        Tab.Series -> ui.seriesDetail?.title ?: "المسلسلات"
        Tab.Guide -> ui.guideChannel?.name ?: "الدليل"
        else -> openGroup ?: "كل القنوات"
    }
    val shown = if (tab == Tab.Groups || openGroup != null) channelLabel(name) else name
    Row(
        Modifier.fillMaxWidth().height(44.dp)
            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            .background(if (focused) EcoGlass.surfaceSolid else PANEL)
            .then(if (focused) Modifier.ecoFocusHalo(true, radius = 10.dp, accent = accent) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Label(shown, 14.sp, if (focused) Color.White else TEXT, FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
        // the playlist is re-read behind the list: a line here, never a loader over the picture
        if (ui.refreshing) {
            Box(Modifier.size(6.dp).background(accent, androidx.compose.foundation.shape.CircleShape))
            Spacer(Modifier.width(6.dp))
            Label("جاري التحديث", 10.sp, DIM, maxLines = 1)
            Spacer(Modifier.width(8.dp))
        } else if (ui.refreshFailed) {
            Label("تعذر التحديث", 10.sp, Accents.red, maxLines = 1)
            Spacer(Modifier.width(8.dp))
        }
        Label(if (groupsOpen) "▴" else "▾", 12.sp, accent)
    }
}

@Composable
private fun ContentList(
    modifier: Modifier,
    ui: MainUi,
    tab: Tab,
    accent: Color,
    openGroup: String?,
    groupsOpen: Boolean,
    focusedKey: String?,
    listState: androidx.compose.foundation.lazy.LazyListState? = null,
    listSig: String = "",
    onListSig: (String) -> Unit = {},
    onChannel: (Channel) -> Unit,
    onFocusChannel: (Channel) -> Unit,
    onGroup: (String) -> Unit,
    onSeries: (Channel) -> Unit,
    onEpisode: (Episode, String, String?) -> Unit,
    onGuideChannel: (Channel) -> Unit
) {
    val items = remember(ui.channels, ui.favourites, tab, openGroup, ui.vod, ui.series, ui.seriesDetail, ui.guideChannel, ui.guideProgrammes, groupsOpen) {
        val out = ArrayList<Item>()
        if (groupsOpen) {
            out.add(Item.GroupRow("المفضلة", ui.favourites.size))
            out.add(Item.GroupRow("كل القنوات", ui.channels.size))
            for ((n, list) in ui.channels.groupBy { it.group }.toList().let { g -> com.navytv.player.data.GroupOrder.sort(g) { it.first } }) {
                out.add(Item.GroupRow(n, list.size))
            }
            return@remember out
        }
        when (tab) {
            Tab.Groups -> {
                val g = openGroup
                if (g != null) ui.channels.filter { it.group == g }.forEach { out.add(Item.Row(it)) }
                else ui.channels.groupBy { it.group }.toList().let { g -> com.navytv.player.data.GroupOrder.sort(g) { it.first } }
                    .forEach { out.add(Item.GroupRow(it.first, it.second.size)) }
            }
            Tab.Favourites -> ui.channels.filter { ui.favourites.contains(it.key) }.forEach { out.add(Item.Row(it)) }
            Tab.Movies -> {
                val expanded = openGroup ?: ui.vod.firstOrNull()?.group
                for ((n, list) in ui.vod.groupBy { it.group }.toList().let { g -> com.navytv.player.data.GroupOrder.sort(g) { it.first } }) {
                    out.add(Item.GroupRow(n, list.size))
                    if (n == expanded) list.forEach { out.add(Item.Row(it)) }
                }
            }
            Tab.Series -> {
                val d = ui.seriesDetail
                if (d != null) {
                    for (s in d.seasons) {
                        out.add(Item.SeasonHead(s))
                        d.episodes[s]?.forEach { out.add(Item.EpisodeRow(it)) }
                    }
                } else {
                    val expanded = openGroup ?: ui.series.firstOrNull()?.group
                    for ((n, list) in ui.series.groupBy { it.group }.toList().let { g -> com.navytv.player.data.GroupOrder.sort(g) { it.first } }) {
                        out.add(Item.GroupRow(n, list.size))
                        if (n == expanded) list.forEach { out.add(Item.SeriesRow(it)) }
                    }
                }
            }
            Tab.Guide -> {
                if (ui.guideChannel == null) ui.channels.forEach { out.add(Item.Row(it)) }
                else ui.guideProgrammes.forEach { out.add(Item.GuideRow(it)) }
            }
            else -> {
                // Live: an accordion. Groups closed, the group he is in open, its channels inline.
                val expanded = openGroup ?: ui.current?.group
                for ((n, list) in ui.channels.groupBy { it.group }.toList().let { g -> com.navytv.player.data.GroupOrder.sort(g) { it.first } }) {
                    out.add(Item.GroupRow(n, list.size))
                    if (n == expanded) list.forEach { out.add(Item.Row(it)) }
                }
            }
        }
        out
    }
    fun isExpanded(name: String): Boolean {
        val auto = when (tab) {
            Tab.All -> ui.current?.group
            Tab.Movies -> ui.vod.firstOrNull()?.group
            Tab.Series -> ui.series.firstOrNull()?.group
            else -> null
        }
        return if (openGroup == null) name == auto else name == openGroup
    }
    val state = listState ?: rememberLazyListState()
    val curFocus = remember { FocusRequester() }
    // reset to the top only when he actually moves between sections, never when the screen comes
    // back from playback: the signature lives above this composable so it survives that
    val sig = "$tab|$openGroup|$groupsOpen"
    LaunchedEffect(sig) {
        if (sig != listSig) {
            onListSig(sig)
            runCatching { state.scrollToItem(0) }
        } else {
            val idx = items.indexOfFirst { it is Item.Row && it.channel.key == ui.current?.key }
            if (idx >= 0) runCatching { state.scrollToItem((idx - 2).coerceAtLeast(0)) }
            delay(50)
            runCatching { curFocus.requestFocus() }
        }
    }
    LaunchedEffect(ui.current?.key) {
        if (tab == Tab.All && !groupsOpen && openGroup == null) {
            val idx = items.indexOfFirst { it is Item.Row && it.channel.key == ui.current?.key }
            if (idx > 2) runCatching { state.scrollToItem(idx - 2) }
        }
    }

    if (items.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Label(
                when {
                    groupsOpen -> "لا مجموعات"
                    tab == Tab.Movies && ui.vodLoading -> "جاري تحميل الأفلام"
                    tab == Tab.Movies && ui.vodError != null -> ui.vodError!!
                    tab == Tab.Movies -> "لا أفلام بعد"
                    tab == Tab.Series && ui.seriesDetailError != null -> ui.seriesDetailError!!
                    tab == Tab.Series && ui.seriesError != null -> ui.seriesError!!
                    tab == Tab.Series -> "لا مسلسلات بعد"
                    tab == Tab.Guide && ui.guideError != null -> "تعذر تحميل الدليل"
                    tab == Tab.Guide && !ui.guideReady -> "الدليل قيد التحميل"
                    tab == Tab.Guide -> "لا برامج لهذه القناة"
                    ui.channels.isEmpty() && (ui.loading || ui.refreshing) -> "جاري التحميل"
                    ui.channels.isEmpty() -> "لا توجد قنوات بعد"
                    else -> "لا قنوات"
                },
                13.sp, DIM
            )
        }
        return
    }

    LazyColumn(state = state, modifier = modifier) {
        itemsIndexed(items) { index, item ->
            when (item) {
                is Item.GroupRow -> FlatRow(
                    left = channelLabel(item.name),
                    right = if (isExpanded(item.name)) "▾  ${item.count}" else "▸  ${item.count}",
                    accent = accent,
                    onClick = { onGroup(item.name) }
                )
                is Item.Row -> ChannelRow(
                    channel = item.channel,
                    accent = accent,
                    playing = ui.current?.key == item.channel.key,
                    focusedForced = focusedKey == item.channel.key,
                    focusReq = if (item.channel.key == ui.current?.key) curFocus else null,
                    onFocus = { onFocusChannel(item.channel) },
                    onClick = { if (tab == Tab.Guide) onGuideChannel(item.channel) else onChannel(item.channel) }
                )
                is Item.SeriesRow -> FlatRow(
                    left = displayName(item.channel.name),
                    right = "",
                    accent = accent,
                    onClick = { onSeries(item.channel) }
                )
                is Item.SeasonHead -> FlatRow(
                    left = "الموسم ${item.season}",
                    right = "",
                    accent = accent,
                    header = true,
                    onClick = {}
                )
                is Item.EpisodeRow -> FlatRow(
                    left = "${item.episode.number}.  ${item.episode.title}",
                    right = "",
                    accent = accent,
                    onClick = { onEpisode(item.episode, ui.seriesDetail?.title.orEmpty(), ui.seriesDetail?.cover) }
                )
                is Item.GuideRow -> ProgrammeRow(
                    programme = item.programme,
                    accent = accent,
                    now = System.currentTimeMillis() in item.programme.startMs until item.programme.endMs,
                    onClick = {}
                )
            }
        }
    }
}

/** a plain flat row: name on the left, count on the right, thin separator under it */
@Composable
private fun FlatRow(
    left: String,
    right: String,
    accent: Color,
    header: Boolean = false,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().height(40.dp)
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) EcoGlass.surfaceSolid else if (header) Color(0x401E293B) else Color.Transparent)
            .then(if (focused) Modifier.ecoFocusHalo(true, radius = 10.dp, accent = accent) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.width(3.dp).height(if (focused) 22.dp else 12.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (focused) accent else Color.Transparent)
        )
        Spacer(Modifier.width(8.dp))
        Label(
            left,
            if (header) 12.sp else 13.5.sp,
            if (focused) Color.White else if (header) accent else TEXT,
            if (focused || header) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        if (right.isNotEmpty()) Label(right, 11.sp, if (focused) Color.White else DIMMER)
    }
}

@Composable
private fun ChannelRow(
    channel: Channel,
    accent: Color,
    playing: Boolean,
    focusedForced: Boolean,
    focusReq: FocusRequester? = null,
    onFocus: () -> Unit = {},
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val on = focused || focusedForced
    Row(
        Modifier.fillMaxWidth().height(44.dp)
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (on) EcoGlass.surfaceSolid else if (playing) EcoGlass.indigo.copy(alpha = 0.16f) else Color.Transparent)
            .then(
                when {
                    on -> Modifier.ecoFocusHalo(true, radius = 10.dp, accent = accent)
                    playing -> Modifier.border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    else -> Modifier
                }
            )
            .then(if (focusReq != null) Modifier.focusRequester(focusReq) else Modifier)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocus()
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.width(3.dp).height(if (on || playing) 24.dp else 10.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (on || playing) accent else Color.Transparent)
        )
        Spacer(Modifier.width(8.dp))
        Label(
            channel.number.toString(),
            12.sp,
            if (on) accent else DIMMER,
            FontWeight.SemiBold,
            modifier = Modifier.width(30.dp)
        )
        ChannelLogo(channel = channel, size = 24.dp, accent = accent)
        Spacer(Modifier.width(9.dp))
        Label(
            displayName(channel.name),
            14.sp,
            if (on) Color.White else TEXT,
            if (on || playing) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        if (playing) Box(Modifier.size(7.dp).background(accent, androidx.compose.foundation.shape.CircleShape))
    }
}

/* ------------------------------------------------------------------ right column */

/**
 * The right pane: the picture (only while something is playing), the channel banner, the
 * programme block and the channel block. It follows the focused channel, so a channel that is
 * not playing still says what it is and what is on it, the way the mock does.
 */
@Composable
private fun LivePane(
    ui: MainUi,
    accent: Color,
    player: ExoPlayer?,
    focusState: State<FocusInfo>? = null
) {
    val focus = focusState?.value
    val shown = focus?.channel ?: ui.current
    val playing = ui.current != null && player != null
    val onAir = shown != null && shown.key == ui.current?.key
    val now = if (onAir) ui.now else focus?.now
    val next = if (onAir) ui.next.firstOrNull() else focus?.next
    val channelDesc = ui.channelDesc?.takeIf { it.isNotBlank() && ui.channelInfoName == shown?.name }
    Column(Modifier.fillMaxSize()) {
        Preview(
            channel = shown,
            player = if (playing) player else null,
            accent = accent,
            clock = ui.clock,
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
        ChannelBanner(channel = shown, now = now, stats = ui.stats, accent = accent)
        Box(Modifier.fillMaxWidth().height(1.dp).background(SEP))
        ProgrammeBlock(
            ui = ui,
            shown = shown,
            now = now,
            next = next,
            accent = accent,
            modifier = Modifier.fillMaxWidth()
        )
        ChannelBlock(shown = shown, now = now, desc = channelDesc, accent = accent)
    }
}

@Composable
private fun Preview(
    channel: Channel?,
    player: ExoPlayer?,
    accent: Color,
    clock: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (player != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        this.player = player
                    }
                },
                update = { it.player = player },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // nothing is playing: one line, never a spinner and never a box
            Label("لا شيء قيد التشغيل", 13.sp, DIMMER)
        }
        Row(
            Modifier.align(Alignment.TopStart).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(3.dp).height(14.dp).background(accent))
            Spacer(Modifier.width(6.dp))
            Label("LIVE", 11.sp, Color.White, FontWeight.SemiBold)
            Spacer(Modifier.width(10.dp))
            Label(clock, 13.sp, Color.White, FontWeight.Medium)
        }
    }
}

/**
 * The channel banner: its own logo on a dark plate beside the name and the programme, the way
 * TiviMate shows it, with the technical line kept to resolution, codec and bitrate on the right.
 * A channel without a logo shows its initial in the same plate, so nothing shifts and nothing
 * ever looks broken.
 */
@Composable
private fun ChannelBanner(channel: Channel?, now: Programme?, stats: PlayerStats, accent: Color) {
    val tech = listOf(
        stats.resolution.takeIf { it.isNotBlank() && it != "\u2014" },
        stats.video.takeIf { it.isNotBlank() && it != "\u2014" },
        if (stats.bitrateKbps > 0) "%.1f Mb/s".format(stats.bitrateKbps / 1024f) else null
    ).filterNotNull()
    Row(
        Modifier.fillMaxWidth().height(56.dp).background(PANEL).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                .background(EcoGlass.bgDeep).border(1.dp, SEP, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            ChannelLogo(channel = channel, size = 36.dp, accent = accent)
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Label(displayName(channel?.name.orEmpty()), 15.sp, TEXT, FontWeight.SemiBold, maxLines = 1)
            Label(
                now?.title ?: channel?.group.orEmpty(),
                11.sp,
                if (now != null) DIM else DIMMER,
                maxLines = 1
            )
        }
        Spacer(Modifier.weight(1f))
        if (tech.isNotEmpty()) {
            Column(horizontalAlignment = Alignment.End) {
                Label(tech.joinToString("  \u00b7  "), 11.sp, DIM, maxLines = 1)
                if (now != null) {
                    Label("${fmt(now.startMs)} - ${fmt(now.endMs)}", 10.sp, DIMMER, maxLines = 1)
                }
            }
        }
    }
}

/**
 * What is on now: title, times, how far through, the description and what follows it. The guide
 * is the first source; when the guide has no text the Wikipedia line is used and says so. When
 * there is nothing at all the block is one line, not an empty box.
 */
@Composable
private fun ProgrammeBlock(
    ui: MainUi,
    shown: Channel?,
    now: Programme?,
    next: Programme?,
    accent: Color,
    modifier: Modifier
) {
    if (!ui.epgOn) {
        // the guide is switched off: the block stays out of the way instead of filling the space
        Box(modifier.background(BG))
        return
    }
    val wiki = ui.infoExtract?.takeIf { it.isNotBlank() && ui.infoTitle == now?.title }
    val desc = now?.desc?.takeIf { it.isNotBlank() } ?: wiki
    val source = when {
        now?.desc?.isNotBlank() == true -> "المصدر: دليل البرامج"
        wiki != null -> "المصدر: ويكيبيديا"
        else -> null
    }
    val progress = now?.let {
        val span = (it.endMs - it.startMs).toFloat().coerceAtLeast(1f)
        ((System.currentTimeMillis() - it.startMs).toFloat() / span).coerceIn(0f, 1f)
    } ?: 0f
    Column(modifier.background(BG).padding(horizontal = 14.dp)) {
        if (shown == null || (now == null && desc == null)) {
            Label("ما في معلومات", 12.sp, DIMMER, modifier = Modifier.padding(top = 12.dp))
            return@Column
        }
        if (now != null) {
            Label(now.title, 17.sp, Color.White, FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label("${fmt(now.startMs)} - ${fmt(now.endMs)}", 12.sp, accent, FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                val left = ((now.endMs - System.currentTimeMillis()) / 60000L).toInt().coerceAtLeast(0)
                Label("باقي $left د", 11.sp, DIMMER)
            }
            Spacer(Modifier.height(5.dp))
            Box(Modifier.fillMaxWidth().height(3.dp).background(SEP)) {
                Box(Modifier.fillMaxWidth(progress.coerceIn(0.01f, 1f)).height(3.dp).background(accent))
            }
        }
        if (desc != null) {
            Spacer(Modifier.height(7.dp))
            Label(
                desc,
                12.5.sp,
                TEXT,
                align = androidx.compose.ui.text.style.TextAlign.End,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            if (source != null) {
                Label(
                    source,
                    10.sp,
                    DIMMER,
                    align = androidx.compose.ui.text.style.TextAlign.End,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                )
            }
        }
        if (next != null) {
            Spacer(Modifier.height(5.dp))
            Label(
                "التالي   ${fmt(next.startMs)}   ${next.title}",
                11.sp,
                DIM,
                align = androidx.compose.ui.text.style.TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * The channel itself: country, language and genre as the playlist gives them, then the channel's
 * own two lines. A field the playlist does not carry is left out with its label, and a channel
 * with no article keeps the block to the facts it has.
 */
@Composable
private fun ChannelBlock(shown: Channel?, now: Programme?, desc: String?, accent: Color) {
    if (shown == null) return
    val meta = listOfNotNull(
        ChannelMeta.country(shown)?.let { "البلد: $it" },
        ChannelMeta.language(shown)?.let { "اللغة: $it" },
        ChannelMeta.genre(shown, now?.category)?.let { "النوع: $it" }
    )
    if (meta.isEmpty() && desc == null) return
    Row(
        Modifier.fillMaxWidth().background(PANEL).padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
    ChannelLogo(channel = shown, size = 34.dp, accent = accent)
    Spacer(Modifier.width(10.dp))
    Column(Modifier.weight(1f)) {
        if (meta.isNotEmpty()) {
            Label(
                meta.joinToString("      "),
                12.sp,
                TEXT,
                FontWeight.Medium,
                align = androidx.compose.ui.text.style.TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (desc != null) {
            Label(
                desc,
                11.sp,
                DIM,
                align = androidx.compose.ui.text.style.TextAlign.End,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth().padding(top = 3.dp)
            )
        }
        Spacer(Modifier.height(2.dp))
    }
    }
}

/** time on the left, title, and a progress line on the playing row only */
@Composable
private fun ProgrammeRow(programme: Programme, accent: Color, now: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val fmt = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.US) }
    val progress = if (now) {
        val nowMs = System.currentTimeMillis()
        ((nowMs - programme.startMs).toFloat() / (programme.endMs - programme.startMs).coerceAtLeast(1L).toFloat())
            .coerceIn(0f, 1f)
    } else 0f
    Column(
        Modifier.fillMaxWidth()
            .background(if (focused) accent.copy(alpha = 0.28f) else if (now) accent.copy(alpha = 0.12f) else Color.Transparent)
    ) {
        Row(
            Modifier.fillMaxWidth().height(36.dp)
                .onFocusChanged { focused = it.isFocused }
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(3.dp).height(if (now || focused) 20.dp else 10.dp).background(if (now || focused) accent else Color.Transparent))
            Spacer(Modifier.width(8.dp))
            Label(fmt.format(java.util.Date(programme.startMs)), 11.sp, if (now) accent else DIM, FontWeight.Medium, modifier = Modifier.width(46.dp))
            Spacer(Modifier.width(6.dp))
            Label(
                programme.title,
                13.sp,
                if (focused || now) Color.White else TEXT,
                if (now) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (now) Label("▶", 10.sp, accent)
        }
        if (now) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(SEP)) {
                Box(Modifier.fillMaxWidth(progress.coerceIn(0.01f, 1f)).height(2.dp).background(accent))
            }
        } else {
            Box(Modifier.fillMaxWidth().height(1.dp).background(SEP))
        }
    }
}

/** the provider's name carries its own resolution and flags; the row shows the name alone */
private val QUALITY_SUFFIX = Regex("\\s*\\((?:\\d{3,4}[pi]|4K|UHD|FHD|HD|SD)\\)", RegexOption.IGNORE_CASE)
private val FLAG_SUFFIX = Regex("\\s*\\[[^\\]]*\\]")

internal fun displayName(name: String): String = channelLabel(name)
