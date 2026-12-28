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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.draw.paint
import androidx.compose.ui.res.painterResource

@Composable
fun Label(
    text: String,
    size: TextUnit = 11.sp,
    color: Color = Navy.dim,
    weight: FontWeight = FontWeight.Normal,
    align: TextAlign? = null,
    maxLines: Int = 1,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontFamily = NavyFonts.forText(text),
        fontSize = size,
        fontWeight = weight,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = align
    )
}

/** Number disc with the channel logo, as on the skin. */
@Composable
fun ChannelDisc(
    number: Int,
    logo: String?,
    accent: Color,
    size: Dp,
    ring: Boolean,
    numberSize: TextUnit = 12.sp
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Navy.disc)
            .border(if (ring) 2.dp else 1.dp, if (ring) accent else Navy.hair, CircleShape)
    ) {
        Label(number.toString(), numberSize, Navy.text, FontWeight.Bold)
        if (!logo.isNullOrBlank()) {
            AsyncImage(
                model = logo,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(size - 12.dp)
            )
        }
    }
}

/** Thin progress line with a bright head, like the skin's time-left bars. */
@Composable
fun TimeBar(progress: Float, accent: Color, width: Dp = 90.dp, height: Dp = 3.dp) {
    Box(
        Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(Color(0x33FFFFFF))
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(accent)
        )
    }
}

@Composable
fun Chip(text: String, color: Color, filled: Boolean = false) {
    Box(
        Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (filled) color.copy(alpha = 0.18f) else Color(0x14FFFFFF))
            .border(1.dp, color.copy(alpha = if (filled) 0.85f else 0.30f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Label(text, 9.sp, if (filled) color else Navy.dim, FontWeight.SemiBold)
    }
}

@Composable
fun StatLine(label: String, value: String, accent: Color) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Label(label, 9.sp, Navy.dimmer, maxLines = 1, modifier = Modifier.width(74.dp))
        Label(value, 9.sp, Navy.text, FontWeight.Medium, maxLines = 1)
        Spacer(Modifier.width(6.dp))
        Box(Modifier.height(2.dp).weight(1f).clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.45f)))
    }
}

/** Focusable pill used by the bottom legend and the settings rows. */
@Composable
fun LegendItem(text: String, icon: IconKind, dot: Color, selected: Boolean, accent: Color, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (focused || selected) Color(0xF21A1F3D) else Color(0x66101529))
            .border(if (focused) 2.dp else 1.dp, if (focused) accent else Navy.hair, RoundedCornerShape(50))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        TechIcon(icon, if (focused || selected) dot else Navy.dim, 10.dp)
        Spacer(Modifier.width(5.dp))
        Label(text, 10.sp, if (focused || selected) Navy.text else Navy.dim, FontWeight.Medium)
    }
}

@Composable
fun PosterBox(icon: String?, width: Dp, height: Dp) {
    Box(
        Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(8.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1B2347), Color(0xFF0B1024))))
            .border(1.dp, Navy.hair, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (!icon.isNullOrBlank()) {
            AsyncImage(
                model = icon,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(4.dp)
            )
        } else {
            Label("TV", 12.sp, Navy.dimmer, FontWeight.Bold)
        }
    }
}

/** Soft vertical wash used behind the whole app. */
fun navyBackground(): Brush = Brush.verticalGradient(listOf(Navy.bgTop, Navy.bgBottom))


/**
 * The channel's logo wherever it appears: the playlist's own image, else the library's by the
 * cleaned name, else its first letter. The index is read on a background thread, so this draws
 * the letter first and swaps the image in when the index is ready - it never waits.
 */
/** the name as he wants to see it: tidied, or exactly as the playlist wrote it */
fun channelLabel(raw: String): String {
    if (raw.isBlank()) return raw
    return com.navytv.player.data.Memo.label(raw)
}

@Composable
fun ChannelLogo(
    channel: com.navytv.player.data.Channel?,
    size: androidx.compose.ui.unit.Dp,
    accent: Color,
    modifier: Modifier = Modifier
) {
    // reading the version is what redraws the rows once the logo index is in memory
    com.navytv.player.data.LogoResolver.version.value
    val on = com.navytv.player.data.DisplayOptions.autoLogos.value
    val url = if (on) channel?.let { com.navytv.player.data.Memo.logo(it) } else null
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        if (url != null) {
            coil.compose.AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier.size(size)
            )
        } else {
            Label(
                channel?.let { com.navytv.player.data.LogoResolver.initial(it) } ?: "",
                (size.value * 0.6f).sp,
                accent.copy(alpha = 0.85f),
                FontWeight.SemiBold
            )
        }
    }
}
