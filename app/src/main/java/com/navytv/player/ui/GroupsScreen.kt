package com.navytv.player.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Settings → الجروبات: every group of every enabled playlist with its switch, and the hidden ones
 * at the bottom to bring back. Hiding never touches the playlist - the channels come back the
 * moment the group is switched on again, and a refresh does not undo it.
 */
@Composable
fun GroupsScreen(
    channels: List<com.navytv.player.data.Channel>,
    isHidden: (String?, String) -> Boolean,
    onToggle: (String?, String) -> Unit,
    isChannelHidden: (com.navytv.player.data.Channel) -> Boolean,
    onToggleChannel: (com.navytv.player.data.Channel) -> Unit,
    onClose: () -> Unit
) {
    val accent = Navy.accent
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(Modifier.fillMaxSize().background(Color(0xE60B1220)), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 720.dp).padding(20.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(EcoGlass.surface)
                    .border(1.dp, EcoGlass.borderStrong, RoundedCornerShape(14.dp))
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("الجروبات", 18.sp, Navy.text, FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Label("الظاهر منها بيطلع بالقائمة والشجرة، المخفي بيضل بالبلاي ليست", 9.sp, Navy.dimmer)
                }
                Spacer(Modifier.height(10.dp))
                val groups = channels.map { it.playlist to it.group }.distinct()
                val shownGroups = groups.filterNot { isHidden(it.first, it.second) }
                val hiddenGroups = groups.filter { isHidden(it.first, it.second) }
                LazyColumn(Modifier.fillMaxWidth().height(330.dp)) {
                    for ((playlist, list) in shownGroups.groupBy { it.first }) {
                        if (playlist != null) item { Label(playlist, 10.sp, accent, FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)) }
                        for ((pl, group) in list) {
                            item { GroupRow(pl, group, false, accent, onToggle) }
                            val kids = channels.filter { it.playlist == pl && it.group == group }
                            itemsIndexed(kids, key = { _, c -> c.key }) { _, c ->
                                ChannelRowManage(c, isChannelHidden(c), accent, onToggleChannel)
                            }
                        }
                    }
                    if (hiddenGroups.isNotEmpty()) {
                        item {
                            Column(Modifier.padding(top = 10.dp)) {
                                Label("المخفي", 11.sp, Navy.text, FontWeight.Bold)
                                Label("اضغط لترجيع المجموعة أو القناة", 9.sp, Navy.dimmer)
                            }
                        }
                        for ((pl, group) in hiddenGroups) {
                            item { GroupRow(pl, group, true, accent, onToggle) }
                        }
                        val hiddenChannels = channels.filter { isChannelHidden(it) }
                        itemsIndexed(hiddenChannels, key = { _, c -> "h" + c.key }) { _, c ->
                            ChannelRowManage(c, true, accent, onToggleChannel)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton("رجوع", Accents.silver, onClose)
                }
            }
        }
    }
}

private fun Modifier.heightIn2(): Modifier = this.then(Modifier.height(340.dp))

@Composable
private fun ChannelRowManage(
    channel: com.navytv.player.data.Channel,
    hidden: Boolean,
    accent: Color,
    onToggle: (com.navytv.player.data.Channel) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChannelLogo(channel = channel, size = 18.dp, accent = accent)
        Spacer(Modifier.width(8.dp))
        Label(
            channelLabel(channel.name),
            11.sp,
            if (hidden) Navy.dimmer else Navy.text,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        ActionButton(if (hidden) "مخفي" else "ظاهر", if (hidden) Accents.silver else accent) {
            onToggle(channel)
        }
    }
}

@Composable
private fun GroupRow(
    playlist: String?,
    group: String,
    hidden: Boolean,
    accent: Color,
    onToggle: (String?, String) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Label(
            channelLabel(group),
            13.sp,
            if (hidden) Navy.dimmer else Navy.text,
            FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        ActionButton(if (hidden) "مخفي" else "ظاهر", if (hidden) Accents.silver else accent) {
            onToggle(playlist, group)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Navy.hair))
}

@Composable
private fun ActionButton(text: String, color: Color, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier.clip(RoundedCornerShape(10.dp))
            .background(if (focused) color.copy(alpha = 0.24f) else Color(0x661E293B))
            .ecoFocusHalo(focused = focused, radius = 10.dp, accent = color)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Label(text, 10.sp, EcoGlass.text, FontWeight.SemiBold)
    }
}
