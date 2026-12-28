package com.navytv.player.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.navytv.player.data.Channel
import com.navytv.player.data.Episode
import com.navytv.player.data.SeriesDetail
import com.navytv.player.data.VodDetail

/**
 * Movies and Shows the way a streaming app does it on a TV: a vertical stack of rows, one row per
 * category with its name above it, landscape 16:9 tiles inside each row. The page scrolls down,
 * every row scrolls sideways on its own, and the focused tile grows, lifts and carries a light
 * border while its neighbours slide aside. What the focused tile is lands in fixed space under the
 * row, so nothing is covered. Selecting opens the detail: backdrop, poster, plot, credits, Play.
 *
 * The art and the words come from the playlist itself (stream_icon for a movie, cover for a series).
 * A tile with no art is not a hole: the title sits on a plain plate of the same shape.
 */

private val RBG get() = EcoGlass.bg
private val RPANEL get() = EcoGlass.surface
private val RSEP get() = EcoGlass.border
private val RTEXT get() = EcoGlass.text
private val RDIM get() = EcoGlass.dim
private val RDIMMER get() = EcoGlass.dimmer

@Composable
fun VodRowsScreen(
    ui: MainUi,
    accent: Color,
    series: Boolean,
    pageState: androidx.compose.foundation.lazy.LazyListState,
    onNeedData: () -> Unit,
    onPeek: (Channel) -> Unit,
    onOpen: (Channel) -> Unit,
    onPlay: (Channel) -> Unit,
    onEpisode: (Episode, String, String?) -> Unit
) {
    val items = if (series) ui.series else ui.vod
    val loading = if (series) ui.seriesLoading else ui.vodLoading
    val error = if (series) ui.seriesError else ui.vodError
    LaunchedEffect(series) { onNeedData() }

    val rows = remember(items) {
        val seen = LinkedHashMap<String, MutableList<Channel>>()
        for (c in items) seen.getOrPut(c.group) { ArrayList() }.add(c)
        seen.toList()
    }
    var focusedKey by remember { mutableStateOf<String?>(null) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    Box(Modifier.fillMaxSize().background(Color.Transparent)) {
        Column(Modifier.fillMaxSize()) {
            // top bar: the section name on the right and nothing else competing
            Row(
                Modifier.fillMaxWidth().height(48.dp).background(EcoGlass.rail).padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(4.dp).height(20.dp).background(accent, androidx.compose.foundation.shape.RoundedCornerShape(2.dp)))
                Spacer(Modifier.width(10.dp))
                Label(if (series) "المسلسلات" else "الأفلام", 17.sp, RTEXT, FontWeight.Bold)
                Spacer(Modifier.weight(1f))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(RSEP))
            when {
                items.isEmpty() && loading -> Note("جاري تحميل القائمة…")
                items.isEmpty() && error != null -> Note(error)
                items.isEmpty() -> Note(if (series) "ما في مسلسلات في القائمة" else "ما في أفلام في القائمة")
                else -> LazyColumn(
                    state = pageState,
                    contentPadding = PaddingValues(top = 12.dp, bottom = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(rows, key = { it.first }) { (cat, list) ->
                        CategoryRow(
                            title = cat,
                            items = list,
                            accent = accent,
                            focusedKey = focusedKey,
                            onFocus = { ch ->
                                focusedKey = ch.key
                                onPeek(ch)
                            },
                            onOpen = onOpen
                        )
                    }
                }
            }
        }

        // the focused preview: title, meta and the short plot, in fixed space, covering nothing
        val peek = ui.vodPeek
        if (!series && peek != null && focusedKey == ui.vodPeekKey) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .background(EcoGlass.surface, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                    .border(1.dp, EcoGlass.borderStrong, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Label(peek.title, 15.sp, RTEXT, FontWeight.Bold, maxLines = 1)
                val meta = listOfNotNull(
                    peek.year, peek.genre,
                    peek.rating?.let { "★ $it" },
                    peek.duration
                ).joinToString("   ·   ")
                if (meta.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Label(meta, 10.sp, accent)
                }
                if (!peek.plot.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Label(peek.plot, 10.5.sp, EcoGlass.text, maxLines = 2)
                }
            }
        }

        val detail = ui.vodDetail
        if (!series && (detail != null || ui.vodDetailLoading || ui.vodDetailError != null)) {
            DetailPane(
                title = detail?.title ?: "…",
                poster = detail?.poster,
                plot = detail?.plot,
                cast = detail?.cast,
                director = detail?.director,
                genre = detail?.genre,
                year = detail?.year,
                rating = detail?.rating,
                duration = detail?.duration,
                loading = ui.vodDetailLoading,
                error = ui.vodDetailError,
                accent = accent,
                playLabel = "تشغيل الفيلم",
                onPlay = { ui.vod.firstOrNull { it.name == detail?.title }?.let(onPlay) },
                episodes = null,
                series = null,
                onEpisode = onEpisode
            )
        }
        val show = ui.seriesDetail
        if (series && (show != null || ui.seriesDetailLoading || ui.seriesDetailError != null)) {
            DetailPane(
                title = show?.title ?: "…",
                poster = show?.cover,
                plot = show?.plot,
                cast = show?.cast,
                director = show?.director,
                genre = show?.genre,
                year = show?.year,
                rating = show?.rating,
                duration = show?.duration,
                loading = ui.seriesDetailLoading,
                error = ui.seriesDetailError,
                accent = accent,
                playLabel = null,
                onPlay = {},
                episodes = show?.episodes,
                series = show,
                onEpisode = onEpisode
            )
        }
    }
    }
}

@Composable
private fun Note(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Label(text, 15.sp, RDIM) }
}

@Composable
private fun CategoryRow(
    title: String,
    items: List<Channel>,
    accent: Color,
    focusedKey: String?,
    onFocus: (Channel) -> Unit,
    onOpen: (Channel) -> Unit
) {
    val state = rememberLazyListState()
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            Label(title, 12.sp, Color(0xFFD8D8D8), FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(
            state = state,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 28.dp),
            modifier = Modifier.fillMaxWidth().height(128.dp)
        ) {
            itemsIndexed(items, key = { _, c -> c.key }) { i, ch ->
                val focused = focusedKey == ch.key
                val scale by animateFloatAsState(if (focused) 1.26f else 1f, label = "tile")
                // keep the focused tile on screen: the row slides, it does not jump
                LaunchedEffect(focused) {
                    if (focused) runCatching { state.animateScrollToItem(i) }
                }
                Column(
                    Modifier.width(184.dp).fillMaxHeight()
                        .scale(scale)
                        .onFocusChanged { if (it.isFocused) onFocus(ch) }
                        .clickable { onOpen(ch) }
                ) {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                            .ecoFocusHalo(focused = focused, radius = 12.dp, accent = accent)
                            .background(RPANEL, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    ) {
                        if (!ch.logo.isNullOrBlank()) {
                            AsyncImage(
                                model = ch.logo,
                                contentDescription = ch.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                            )
                        } else {
                            Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                                Label(channelLabel(ch.name), 11.sp, RTEXT, FontWeight.SemiBold, maxLines = 2)
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Label(
                        channelLabel(ch.name), 10.sp,
                        if (focused) Color.White else RDIMMER,
                        if (focused) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Backdrop, poster, plot and credits from the playlist, then Play, or a series' seasons and episodes. */
@Composable
private fun DetailPane(
    title: String,
    poster: String?,
    plot: String?,
    cast: String?,
    director: String?,
    genre: String?,
    year: String?,
    rating: String?,
    duration: String?,
    loading: Boolean,
    error: String?,
    accent: Color,
    playLabel: String?,
    onPlay: () -> Unit,
    episodes: Map<Int, List<Episode>>?,
    series: SeriesDetail?,
    onEpisode: (Episode, String, String?) -> Unit
) {
    Box(Modifier.fillMaxSize().background(RBG)) {
        // the backdrop: the same art, full bleed, darkened on the text side
        if (!poster.isNullOrBlank()) {
            AsyncImage(
                model = poster,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().background(RBG)
            )
            Box(Modifier.fillMaxSize().background(Color(0xB80A0A0A)))
        }
        Row(Modifier.fillMaxSize().padding(34.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Label(title, 24.sp, RTEXT, FontWeight.Bold, maxLines = 2)
                Spacer(Modifier.height(6.dp))
                val meta = listOfNotNull(
                    year, genre,
                    rating?.let { "★ $it" },
                    duration
                ).joinToString("   ·   ")
                if (meta.isNotBlank()) Label(meta, 12.sp, RDIM)
                Spacer(Modifier.height(12.dp))
                if (loading) {
                    Label("جاري تحميل المعلومات…", 12.sp, RDIMMER)
                } else if (error != null) {
                    Label(error, 12.sp, Color(0xFFE07070))
                } else {
                    if (!plot.isNullOrBlank()) {
                        Label(plot, 12.sp, RTEXT, maxLines = 5)
                        Spacer(Modifier.height(10.dp))
                    }
                    if (!cast.isNullOrBlank()) {
                        Label("البطولة: $cast", 11.sp, RDIM, maxLines = 2)
                        Spacer(Modifier.height(4.dp))
                    }
                    if (!director.isNullOrBlank()) Label("المخرج: $director", 11.sp, RDIM)
                    Spacer(Modifier.height(4.dp))
                    Label("المصدر: معلومات القائمة", 10.sp, RDIMMER)
                }
                Spacer(Modifier.height(14.dp))
                if (playLabel != null) ActionButton(playLabel, accent, onPlay)
                if (episodes != null && episodes.isNotEmpty()) {
                    SeasonsAndEpisodes(series, episodes, accent, onEpisode, Modifier.weight(1f))
                }
            }
            Spacer(Modifier.width(26.dp))
            Box(
                Modifier.width(200.dp).aspectRatio(0.68f).background(RPANEL)
                    .border(1.dp, RSEP)
            ) {
                if (!poster.isNullOrBlank()) {
                    AsyncImage(
                        model = poster,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
                        Label(title, 13.sp, RTEXT, FontWeight.SemiBold, maxLines = 4)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionButton(text: String, accent: Color, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val req = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { req.requestFocus() } }
    Row(
        Modifier.height(40.dp).focusRequester(req)
            .background(if (focused) accent.copy(alpha = 0.25f) else EcoGlass.surfaceSolid, androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
            .ecoFocusHalo(focused = focused, radius = 10.dp, accent = accent)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Label(text, 13.sp, if (focused) Color.White else EcoGlass.text, FontWeight.Bold)
    }
}

@Composable
private fun SeasonsAndEpisodes(
    series: SeriesDetail?,
    episodes: Map<Int, List<Episode>>,
    accent: Color,
    onEpisode: (Episode, String, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var season by remember(series?.title) { mutableStateOf(series?.seasons?.firstOrNull() ?: 1) }
    Column(modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (s in series?.seasons.orEmpty()) {
                var f by remember { mutableStateOf(false) }
                Row(
                    Modifier.height(32.dp)
                        .ecoFocusHalo(focused = f, selected = season == s, radius = 8.dp, accent = accent)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                        .background(if (f || season == s) EcoGlass.surfaceSolid else RPANEL)
                        .onFocusChanged { f = it.isFocused }
                        .clickable { season = s }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Label("الموسم $s", 11.sp, if (f || season == s) Color.White else RDIM)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val list = episodes[season].orEmpty()
        if (list.isEmpty()) {
            Label("ما في حلقات لهذا الموسم", 11.sp, RDIMMER)
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(list, key = { "${it.season}:${it.number}:${it.id}" }) { e ->
                    var focused by remember { mutableStateOf(false) }
                    Row(
                        Modifier.fillMaxWidth().height(38.dp)
                            .padding(vertical = 2.dp)
                            .background(if (focused) EcoGlass.surfaceSolid else Color.Transparent, androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                            .then(if (focused) Modifier.ecoFocusHalo(true, radius = 10.dp, accent = accent) else Modifier)
                            .onFocusChanged { focused = it.isFocused }
                            .clickable { onEpisode(e, series?.title.orEmpty(), series?.cover) }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Label("${e.number}", 11.sp, if (focused) accent else RDIMMER, FontWeight.SemiBold)
                        Spacer(Modifier.width(10.dp))
                        Label(e.title, 12.sp, if (focused) Color.White else RDIM, maxLines = 1, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
