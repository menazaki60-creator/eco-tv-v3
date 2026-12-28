package com.navytv.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.navytv.player.data.Channel
import com.navytv.player.data.GuideMatcher
import com.navytv.player.data.SavedPlaylist
import kotlin.math.cos
import kotlin.math.sin

/**
 * Soft indigo-cyan focus treatment: an indigo inner ring inside a subtle cyan halo.
 * Never a hard white box.
 */
fun Modifier.ecoFocusHalo(
    focused: Boolean,
    selected: Boolean = false,
    radius: Dp = 12.dp,
    accent: Color = EcoGlass.cyan,
    ring: Color = EcoGlass.indigo
): Modifier {
    val outer = RoundedCornerShape(radius + 2.dp)
    val inner = RoundedCornerShape(radius)
    return when {
        focused -> this
            .border(3.dp, accent.copy(alpha = 0.36f), outer)
            .padding(2.dp)
            .border(1.5.dp, ring, inner)
        selected -> this
            .border(2.5.dp, accent.copy(alpha = 0.28f), outer)
            .padding(1.5.dp)
            .border(1.25.dp, accent.copy(alpha = 0.90f), inner)
        else -> this
            .border(1.dp, EcoGlass.border, inner)
    }
}

enum class RailSection { Profile, Search, Live, Guide, Movies, Series, Settings }

/**
 * Persistent left vertical icon rail matching TiviMate 6.0.0:
 * profile & search at the top, Live TV, Guide, Movies, Series in the middle,
 * and Settings pinned at the bottom. Active item carries a 4dp accent bar on its left edge.
 */
@Composable
fun EcoRail(
    active: RailSection,
    accent: Color = EcoGlass.cyan,
    onSelect: (RailSection) -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = Modifier
                .width(78.dp)
                .fillMaxHeight()
                .background(EcoGlass.rail)
                .border(1.dp, EcoGlass.border.copy(alpha = 0.55f))
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RailIconButton(
                section = RailSection.Profile,
                label = "حساب",
                active = active == RailSection.Profile,
                accent = accent,
                onClick = { onSelect(RailSection.Profile) }
            )
            Spacer(Modifier.height(6.dp))
            RailIconButton(
                section = RailSection.Search,
                label = "بحث",
                active = active == RailSection.Search,
                accent = accent,
                onClick = { onSelect(RailSection.Search) }
            )
            Spacer(Modifier.height(10.dp))
            Box(Modifier.width(42.dp).height(1.dp).background(EcoGlass.border.copy(alpha = 0.7f)))
            Spacer(Modifier.height(10.dp))
            RailIconButton(
                section = RailSection.Live,
                label = "Live TV",
                active = active == RailSection.Live,
                accent = accent,
                onClick = { onSelect(RailSection.Live) }
            )
            Spacer(Modifier.height(6.dp))
            RailIconButton(
                section = RailSection.Guide,
                label = "Guide",
                active = active == RailSection.Guide,
                accent = accent,
                onClick = { onSelect(RailSection.Guide) }
            )
            Spacer(Modifier.height(6.dp))
            RailIconButton(
                section = RailSection.Movies,
                label = "Movies",
                active = active == RailSection.Movies,
                accent = accent,
                onClick = { onSelect(RailSection.Movies) }
            )
            Spacer(Modifier.height(6.dp))
            RailIconButton(
                section = RailSection.Series,
                label = "Series",
                active = active == RailSection.Series,
                accent = accent,
                onClick = { onSelect(RailSection.Series) }
            )
            Spacer(Modifier.weight(1f))
            RailIconButton(
                section = RailSection.Settings,
                label = "Settings",
                active = active == RailSection.Settings,
                accent = accent,
                onClick = { onSelect(RailSection.Settings) }
            )
        }
    }
}

@Composable
private fun RailIconButton(
    section: RailSection,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val tint = when {
        focused -> Color.White
        active -> accent
        else -> EcoGlass.dim
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .focusable()
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (active) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .width(4.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                    .background(accent)
            )
        }
        Box(
            modifier = Modifier
                .width(62.dp)
                .height(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    when {
                        focused -> EcoGlass.surfaceSolid
                        active -> EcoGlass.surfaceAlt
                        else -> Color.Transparent
                    }
                )
                .then(
                    if (focused) {
                        Modifier.ecoFocusHalo(focused = true, radius = 10.dp, accent = accent)
                    } else if (active) {
                        Modifier.border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    } else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RailGlyph(section = section, tint = tint, size = 18.dp)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = label,
                    color = tint,
                    fontSize = 9.sp,
                    fontWeight = if (active || focused) FontWeight.SemiBold else FontWeight.Normal,
                    fontFamily = NavyFonts.forText(label),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun RailGlyph(section: RailSection, tint: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = 1.6.dp.toPx()
        when (section) {
            RailSection.Profile -> {
                drawCircle(tint, radius = w * 0.2f, center = Offset(w * 0.5f, h * 0.3f), style = Stroke(s))
                val path = Path().apply {
                    moveTo(w * 0.16f, h * 0.88f)
                    cubicTo(w * 0.18f, h * 0.58f, w * 0.82f, h * 0.58f, w * 0.84f, h * 0.88f)
                }
                drawPath(path, tint, style = Stroke(s, cap = StrokeCap.Round))
            }
            RailSection.Search -> {
                drawCircle(tint, radius = w * 0.29f, center = Offset(w * 0.43f, h * 0.43f), style = Stroke(s))
                drawLine(tint, Offset(w * 0.65f, h * 0.65f), Offset(w * 0.9f, h * 0.9f), s, cap = StrokeCap.Round)
            }
            RailSection.Live -> {
                drawRoundRect(
                    tint, topLeft = Offset(w * 0.08f, h * 0.18f),
                    size = Size(w * 0.84f, h * 0.56f),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = Stroke(s)
                )
                drawLine(tint, Offset(w * 0.30f, h * 0.86f), Offset(w * 0.70f, h * 0.86f), s, cap = StrokeCap.Round)
                val tri = Path().apply {
                    moveTo(w * 0.43f, h * 0.34f); lineTo(w * 0.63f, h * 0.46f); lineTo(w * 0.43f, h * 0.58f); close()
                }
                drawPath(tri, tint)
            }
            RailSection.Guide -> {
                drawRoundRect(
                    tint, topLeft = Offset(w * 0.08f, h * 0.14f),
                    size = Size(w * 0.84f, h * 0.72f),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = Stroke(s)
                )
                drawLine(tint, Offset(w * 0.08f, h * 0.38f), Offset(w * 0.92f, h * 0.38f), s * 0.8f)
                drawLine(tint, Offset(w * 0.08f, h * 0.62f), Offset(w * 0.92f, h * 0.62f), s * 0.8f)
                drawLine(tint, Offset(w * 0.36f, h * 0.14f), Offset(w * 0.36f, h * 0.86f), s * 0.8f)
            }
            RailSection.Movies -> {
                drawRoundRect(
                    tint, topLeft = Offset(w * 0.08f, h * 0.16f),
                    size = Size(w * 0.84f, h * 0.68f),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = Stroke(s)
                )
                drawLine(tint, Offset(w * 0.08f, h * 0.36f), Offset(w * 0.92f, h * 0.36f), s * 0.85f)
                drawLine(tint, Offset(w * 0.30f, h * 0.16f), Offset(w * 0.22f, h * 0.36f), s * 0.8f)
                drawLine(tint, Offset(w * 0.56f, h * 0.16f), Offset(w * 0.48f, h * 0.36f), s * 0.8f)
                drawLine(tint, Offset(w * 0.80f, h * 0.16f), Offset(w * 0.72f, h * 0.36f), s * 0.8f)
            }
            RailSection.Series -> {
                drawRoundRect(
                    tint, topLeft = Offset(w * 0.22f, h * 0.12f),
                    size = Size(w * 0.68f, h * 0.58f),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = Stroke(s)
                )
                drawRoundRect(
                    tint, topLeft = Offset(w * 0.10f, h * 0.28f),
                    size = Size(w * 0.68f, h * 0.58f),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = Stroke(s)
                )
            }
            RailSection.Settings -> {
                drawCircle(tint, radius = w * 0.20f, style = Stroke(s))
                for (i in 0 until 8) {
                    val a = (Math.PI / 4.0 * i).toFloat()
                    drawLine(
                        tint,
                        Offset(w * 0.5f + cos(a) * w * 0.29f, h * 0.5f + sin(a) * h * 0.29f),
                        Offset(w * 0.5f + cos(a) * w * 0.44f, h * 0.5f + sin(a) * h * 0.44f),
                        s,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

/**
 * In-app search dialog reachable from the rail Search icon. Matches raw & cleaned names plus groups.
 */
@Composable
fun SearchChannelsDialog(
    channels: List<Channel>,
    accent: Color,
    onPick: (Channel) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val req = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { req.requestFocus() } }
    val filtered = remember(query, channels) {
        val raw = query.trim().lowercase()
        if (raw.isEmpty()) channels.take(60)
        else {
            val norm = GuideMatcher.normalize(raw)
            channels.filter { c ->
                c.name.lowercase().contains(raw) ||
                    channelLabel(c.name).lowercase().contains(raw) ||
                    c.group.lowercase().contains(raw) ||
                    (norm.isNotEmpty() && GuideMatcher.normalize(c.name).contains(norm))
            }.take(80)
        }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Dialog(onDismissRequest = onDismiss) {
            Column(
                Modifier
                    .width(560.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(EcoGlass.surfaceSolid)
                    .border(1.dp, EcoGlass.borderStrong, RoundedCornerShape(14.dp))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("بحث في القنوات", 15.sp, EcoGlass.text, FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Label("${filtered.size} قناة", 11.sp, accent)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Label("اكتب اسم القناة أو المجموعة...", 10.sp, EcoGlass.dim) },
                    textStyle = TextStyle(fontSize = 12.sp, color = EcoGlass.text, fontFamily = NavyFonts.forText(query)),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = EcoGlass.text,
                        unfocusedTextColor = EcoGlass.text,
                        focusedBorderColor = EcoGlass.cyan,
                        unfocusedBorderColor = EcoGlass.border,
                        cursorColor = EcoGlass.cyan,
                        focusedLabelColor = EcoGlass.cyan,
                        unfocusedLabelColor = EcoGlass.dim,
                        focusedContainerColor = EcoGlass.bgDeep,
                        unfocusedContainerColor = EcoGlass.bgDeep
                    ),
                    modifier = Modifier.fillMaxWidth().focusRequester(req)
                )
                Spacer(Modifier.height(10.dp))
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        Label("لا توجد قنوات مطابقة للبحث", 12.sp, EcoGlass.dim)
                    }
                } else {
                    LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 310.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filtered, key = { it.key }) { ch ->
                            var focused by remember { mutableStateOf(false) }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (focused) Color(0xCC24344D) else Color(0x66162033))
                                    .ecoFocusHalo(focused = focused, radius = 10.dp, accent = accent)
                                    .onFocusChanged { focused = it.isFocused }
                                    .clickable { onPick(ch) }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChannelLogo(channel = ch, size = 24.dp, accent = accent)
                                Spacer(Modifier.width(10.dp))
                                Label(channelLabel(ch.name), 13.sp, if (focused) Color.White else EcoGlass.text, FontWeight.Medium, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                Label(channelLabel(ch.group), 10.sp, EcoGlass.dim)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillButton("إغلاق", EcoGlass.dim, onDismiss)
                }
            }
        }
    }
}

/**
 * Profile & status summary dialog reachable from the rail Profile icon.
 */
@Composable
fun ProfileDialog(
    version: String,
    versionCode: Int,
    playlists: List<SavedPlaylist>,
    channelCount: Int,
    groupCount: Int,
    deadCount: Int,
    accent: Color,
    onOpenPlaylists: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Dialog(onDismissRequest = onDismiss) {
            Column(
                Modifier
                    .width(480.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(EcoGlass.surfaceSolid)
                    .border(1.dp, EcoGlass.borderStrong, RoundedCornerShape(14.dp))
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(EcoGlass.indigo.copy(alpha = 0.25f))
                            .border(1.5.dp, EcoGlass.cyan.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        RailGlyph(RailSection.Profile, EcoGlass.text, 20.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Label("ECO Player", 16.sp, EcoGlass.text, FontWeight.Bold)
                        Label("الإصدار $version ($versionCode)", 11.sp, accent)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("القنوات", "$channelCount", EcoGlass.cyan, Modifier.weight(1f))
                    StatTile("المجموعات", "$groupCount", EcoGlass.indigo, Modifier.weight(1f))
                    StatTile("المتوقفة", "$deadCount", if (deadCount > 0) Accents.red else EcoGlass.good, Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Label("القوائم المفعلة (${playlists.count { it.enabled }}/${playlists.size})", 11.sp, EcoGlass.dim, FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                playlists.forEach { p ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(10.dp)).background(EcoGlass.bgDeep)
                            .border(1.dp, EcoGlass.border, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(if (p.enabled) EcoGlass.good else EcoGlass.dimmer))
                        Spacer(Modifier.width(8.dp))
                        Label(p.name, 12.sp, EcoGlass.text, modifier = Modifier.weight(1f))
                        Label(if (p.kind == "xtream") "Xtream" else if (p.url.startsWith("asset://")) "Bundled" else "M3U", 10.sp, EcoGlass.dim)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillButton("إدارة القوائم", accent, onOpenPlaylists)
                    GlassPillButton("الإعدادات", EcoGlass.indigo, onOpenSettings)
                    GlassPillButton("إغلاق", EcoGlass.dim, onDismiss)
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(EcoGlass.bgDeep)
            .border(1.dp, EcoGlass.border, RoundedCornerShape(10.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Label(value, 18.sp, color, FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Label(label, 10.sp, EcoGlass.dim)
    }
}

@Composable
fun GlassPillButton(text: String, color: Color, onClick: () -> Unit, enabled: Boolean = true) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) color.copy(alpha = 0.22f) else Color(0x661E293B))
            .ecoFocusHalo(focused = focused, radius = 10.dp, accent = color)
            .onFocusChanged { focused = it.isFocused }
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Label(text, 11.sp, if (enabled) EcoGlass.text else EcoGlass.dimmer, FontWeight.SemiBold)
    }
}
