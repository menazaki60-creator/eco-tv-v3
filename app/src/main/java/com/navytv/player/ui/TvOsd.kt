package com.navytv.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.navytv.player.R
import com.navytv.player.data.Programme
import java.util.Locale

/**
 * State for the TV OSD. Anything only a tuner could report stays null and the bar prints the
 * fallback instead of a number it does not have.
 */
data class TvOsdUiState(
    val channelNumber: Int? = null,
    val channelName: String? = null,
    val logoUrl: String? = null,
    val badge: String? = null,
    val satTag: String? = null,
    val programmeTitle: String? = null,
    val programmeTitleAlt: String? = null,
    val timeRange: String? = null,
    val remaining: String? = null,
    val progress: Float? = null,
    // what the IPTV stream itself reports - nothing here ever prints a placeholder
    val videoLine: String? = null,
    val audioLine: String? = null,
    val bitrate: String? = null,
    val bitrateFraction: Float = 0f,
    val bufferText: String? = null,
    val bufferFraction: Float = 0f,
    val uptimeText: String? = null,
    val nextLine: String? = null,
    val ipAddress: String? = null,
    val clock: String? = null,
    val cpuTempC: Float? = null,
    val location: String? = null,
    val weatherTempC: Int? = null,
    val weatherCondition: String? = null,
    val weatherCode: Int = -1,
    val chips: List<String> = emptyList(),
    val protocolLabel: String? = null,
    val locked: Boolean? = null
)

private fun isArabic(text: String?): Boolean =
    text?.any { it.code in 0x0600..0x06FF || it.code in 0xFB50..0xFDFF || it.code in 0xFE70..0xFEFF } == true

fun MainUi.toOsd(): TvOsdUiState {
    val badge = when {
        stats.resolution == "\u2014" -> null
        stats.resolution.contains("2160") || stats.resolution.contains("4K") -> "4K"
        stats.resolution.contains("1080") -> "FHD"
        stats.resolution.contains("720") -> "HD"
        else -> "SD"
    }
    val videoLine = listOfNotNull(
        stats.video.takeIf { it != "\u2014" },
        stats.resolution.takeIf { it != "\u2014" }?.let { if (it.contains("x")) "${it}p" else it },
        stats.fps.takeIf { it != "\u2014" }
    ).joinToString("  \u00b7  ").ifBlank { null }
    val audioLine = listOfNotNull(
        stats.audio.takeIf { it != "\u2014" },
        stats.audioDetail.takeIf { it.isNotBlank() }
    ).joinToString("  \u00b7  ").ifBlank { null }
    val nextOne = next.firstOrNull()
    return TvOsdUiState(
        channelNumber = current?.number,
        channelName = current?.name?.let { channelLabel(it) },
        // the playlist's own tvg-logo first, then the logo index; the number stands in only when both are empty
        logoUrl = current?.let { com.navytv.player.data.Memo.logo(it) } ?: current?.logo,
        badge = badge,
        satTag = current?.group,
        programmeTitle = now?.title ?: current?.name?.let { channelLabel(it) },
        programmeTitleAlt = infoTitle?.takeIf { it.isNotBlank() && it != now?.title },
        timeRange = now?.let { "${fmt(it.startMs)} - ${fmt(it.endMs)}" },
        remaining = remaining.takeIf { it.isNotBlank() },
        progress = progress.takeIf { now != null },
        videoLine = videoLine,
        audioLine = audioLine,
        bitrate = if (stats.bitrateKbps > 0) "%.2f Mb/s".format(Locale.US, stats.bitrateKbps / 1024f) else null,
        bitrateFraction = (stats.bitrateKbps / 1024f / 12f).coerceIn(0f, 1f),
        bufferText = if (stats.bufferMs > 0) "%.1f s".format(Locale.US, stats.bufferMs / 1000f) else null,
        bufferFraction = (stats.bufferMs / 4000f).coerceIn(0f, 1f),
        uptimeText = if (stats.uptimeMs > 0) uptimeText(stats.uptimeMs) else null,
        nextLine = nextOne?.let { "NEXT  ${fmt(it.startMs)}  \u00b7  ${it.title}" },
        ipAddress = stats.ip.takeIf { it.isNotBlank() },
        clock = clock.takeIf { it != "--:--" },
        cpuTempC = stats.tempC,
        location = city.takeIf { it.isNotBlank() },
        weatherTempC = weatherTemp,
        weatherCondition = if (weatherCode >= 0) com.navytv.player.data.Weather.label(weatherCode) else null,
        weatherCode = weatherCode,
        chips = listOfNotNull(badge, stats.video.takeIf { it != "\u2014" }, stats.audio.takeIf { it != "\u2014" }),
        protocolLabel = "IPTV",
        locked = null
    )
}

private fun uptimeText(ms: Long): String {
    val totalMin = ms / 60000L
    val h = totalMin / 60L
    return if (h > 0) "${h}h ${totalMin % 60L}m" else "${totalMin}m"
}

// measured on his reference (2031 x 312 crop; the bar itself runs x 95..1900, y 15..255 px,
// i.e. 1805 x 240 px = 898 x 117 dp at 2 px per dp): disc 96 dp at x 21, number centred at 148.5,
// programme plate 200..415, telemetry divider at 704, columns 466..696 and 712..890.
private val BAR_W = 898.dp
private val BAR_H = 117.dp
private val BAR_R = 26.dp

private val DISC_D = 96.dp
private val DISC_X = 24.5.dp
private val DISC_Y = 9.dp
private val DISC_CX = 72.5.dp
private val DISC_CY = 57.dp

private val NUM_CX = 148.dp
private val BADGE_X = 129.dp
private val BADGE_Y = 76.dp
private val BADGE_W = 36.dp

private val PANEL_X = 192.dp
private val PANEL_R = 452.dp
// text stops short of the plate's inner edge: the red line climbs at 444 dp and must not cross a glyph
private val PANEL_TEXT_R = 436.dp
private val PLATE_X = 190.dp
private val PLATE_R = 454.dp

private val DIV_X = 704.dp
private val COL_A_X = 466.dp
private val COL_A_R = 696.dp
private val COL_B_X = 712.dp
private val COL_B_R = 890.dp

private val BarFill = Color(0xE80F172A)
private val PlateFill = Color(0xD91E293B)
private val Hair = Color(0x66334155)
private val DiscFill = Color(0xFF0B1220)
private val Ring = Color(0x8838BDF8)

private val Amber = Color(0xFFFBBF24)
private val Green = Color(0xFF4ADE80)
private val Blue = Color(0xFF38BDF8)
private val Red = Color(0xFFEF4444)
private val Purple = Color(0xFF6366F1)
private val Orange = Color(0xFFF59E0B)
private val Grey = Color(0xFF94A3B8)
private val Cyan = Color(0xFF38BDF8)

@Composable
private fun T(
    text: String,
    x: Dp,
    y: Dp,
    w: Dp,
    size: TextUnit,
    color: Color = Navy.text,
    weight: FontWeight = FontWeight.Normal,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = 1
) {
    Text(
        text = text,
        modifier = Modifier.offset(x, y).width(w),
        color = color,
        fontSize = size,
        fontWeight = weight,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = align,
        fontFamily = NavyFonts.forText(text),
        style = TextStyle(fontFeatureSettings = "tnum")
    )
}

@Composable
private fun Meter(x: Dp, y: Dp, w: Dp, percent: Int?, color: Color) {
    Canvas(Modifier.offset(x, y).width(w).height(7.dp)) {
        val r = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(Color(0x66334155), size = size, cornerRadius = r)
        if (percent != null) {
            val fw = (size.width * (percent / 100f)).coerceIn(3f, size.width)
            drawRoundRect(color, size = Size(fw, size.height), cornerRadius = r)
        }
    }
}

/** The skin's own badge: dark inside, thin coloured outline, coloured bold text. */
@Composable
private fun QualityBadge(
    text: String,
    fill: Color,
    fg: Color,
    h: Dp = 17.dp,
    size: TextUnit = 9.5.sp
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val fam = NavyFonts.forText(text)
    val w = remember(text, h, size, fam) {
        val px = measurer.measure(
            text = AnnotatedString(text),
            style = TextStyle(fontFamily = fam, fontWeight = FontWeight.Bold, fontSize = size, fontFeatureSettings = "tnum"),
            maxLines = 1
        ).size.width
        with(density) { px.toDp() } + 20.dp
    }
    Box(
        Modifier.width(w).height(h).clip(RoundedCornerShape(h / 2)).background(fill),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = size,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            fontFamily = fam,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

/** chip colours, taken from his chip row: solid fills for the coloured ones, grey on grey for the rest */
private val ChipBlue = Color(0xFF0284C7)
private val ChipPurple = Color(0xFF6366F1)
private val ChipOrange = Color(0xFFC8642A)
private val ChipCyan = Color(0xFF0EA5E9)
private val ChipGreyFill = Color(0x99334155)
private val ChipGreyText = Color(0xFFCBD5E1)

/** The quality logos he sent, used as artwork and never redrawn. */
private fun qualityLogo(label: String): Int? = when {
    label.contains("4K") -> R.drawable.badge_4k
    label.startsWith("FHD") -> R.drawable.badge_fullhd
    label.startsWith("HD") -> R.drawable.badge_hd
    label == "SD" -> R.drawable.badge_sd
    else -> null
}

/** on-screen height of a quality logo, and its width from the artwork's own aspect */
private fun qualityLogoWidth(label: String, h: Dp): Dp = when {
    label.contains("4K") -> h * 1.855f
    label.startsWith("FHD") -> h * 1.825f
    label.startsWith("HD") -> h * 1.85f
    label == "SD" -> h * 1.87f
    else -> h * 1.85f
}

private fun qualityStyle(label: String): Pair<Color, Brush?> = when {
    label.contains("4K") || label.contains("UHD", true) -> Purple to null
    label.startsWith("FHD") -> Amber to null
    label == "SD" -> Grey to null
    label.startsWith("HD") -> Amber to Brush.horizontalGradient(listOf(Blue, Amber))
    else -> Grey to null
}

@Composable
private fun Pill(
    text: String,
    x: Dp,
    y: Dp,
    maxW: Dp,
    h: Dp,
    bg: Color,
    fg: Color = Color.White,
    size: TextUnit = 9.sp
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val fam = NavyFonts.forText(text)
    val w = remember(text, size, maxW, fam) {
        val px = measurer.measure(
            text = AnnotatedString(text),
            style = TextStyle(fontFamily = fam, fontWeight = FontWeight.Bold, fontSize = size),
            maxLines = 1
        ).size.width
        val want = with(density) { px.toDp() } + 12.dp
        if (want > maxW) maxW else want
    }
    Box(
        Modifier.offset(x, y).width(w).height(h).clip(RoundedCornerShape(h / 2)).background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = size,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            fontFamily = fam
        )
    }
}

/**
 * Same as [T] but measures the string and steps the size down until it fits [w], so a long
 * programme name or channel label is never cut mid-character inside the plate.
 */
@Composable
private fun FitT(
    text: String,
    x: Dp,
    y: Dp,
    w: Dp,
    maxSize: TextUnit,
    minSize: TextUnit,
    color: Color = Navy.text,
    weight: FontWeight = FontWeight.Normal,
    align: TextAlign = TextAlign.Start
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val fam = NavyFonts.forText(text)
    val size = remember(text, w, maxSize, minSize, fam, weight, density) {
        val limit = with(density) { w.toPx() }
        var s = maxSize
        while (s.value > minSize.value) {
            val px = measurer.measure(
                text = AnnotatedString(text),
                style = TextStyle(fontFamily = fam, fontWeight = weight, fontSize = s, fontFeatureSettings = "tnum"),
                maxLines = 1
            ).size.width
            if (px <= limit) break
            s = (s.value - 0.5f).sp
        }
        s
    }
    Text(
        text = text,
        modifier = Modifier.offset(x, y).width(w),
        color = color,
        fontSize = size,
        fontWeight = weight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = align,
        fontFamily = fam,
        style = TextStyle(fontFeatureSettings = "tnum")
    )
}

/** The channel number: the skin's own digit face (its "Clock" font, Inter Display Bold). */
@Composable
private fun NumberT(text: String, x: Dp, y: Dp, w: Dp, maxSize: TextUnit, minSize: TextUnit) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val size = remember(text, w, maxSize, minSize, density) {
        val limit = with(density) { w.toPx() }
        var s = maxSize
        while (s.value > minSize.value) {
            val px = measurer.measure(
                text = AnnotatedString(text),
                style = TextStyle(fontFamily = NavyFonts.clock, fontWeight = FontWeight.Bold, fontSize = s, fontFeatureSettings = "tnum"),
                maxLines = 1
            ).size.width
            if (px <= limit) break
            s = (s.value - 0.5f).sp
        }
        s
    }
    Text(
        text = text,
        modifier = Modifier.offset(x, y + ((maxSize.value - size.value) * 0.3f).dp).width(w),
        color = Navy.text,
        fontSize = size,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Clip,
        textAlign = TextAlign.Center,
        fontFamily = NavyFonts.clock,
        style = TextStyle(fontFeatureSettings = "tnum")
    )
}

/**
 * The InfoBar: one continuous bar. The red frame is the card's own outline - a true semicircle
 * centred on the disc carries the logo, runs into the straight top and bottom edges with no seam,
 * and dissolves at its far right end.
 */
@Composable
fun TvOsd(state: TvOsdUiState, modifier: Modifier = Modifier, accent: Color = Navy.accent) {
    val red = accent
    val ctx = LocalContext.current
    val lineBitmap: ImageBitmap? = remember {
        runCatching {
            android.graphics.BitmapFactory.decodeResource(ctx.resources, R.drawable.redline).asImageBitmap()
        }.getOrNull()
    }
    Box(modifier.fillMaxWidth()) {
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(200.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x4D000000), Color(0xB3000000))))
        )
        Box(
            Modifier.align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp)
                .padding(bottom = 20.dp)
                .size(BAR_W, BAR_H)
                .clip(RoundedCornerShape(BAR_R))
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val barR = CornerRadius(BAR_R.toPx(), BAR_R.toPx())
                drawRoundRect(BarFill, size = size, cornerRadius = barR)
                drawRoundRect(Color(0x8838BDF8), size = size, cornerRadius = barR, style = Stroke(1.2f))
                // programme plate, a shade lighter than the bar, kept inside the red frame
                drawRoundRect(
                    PlateFill,
                    topLeft = Offset(PLATE_X.toPx(), 11.dp.toPx()),
                    size = Size((PLATE_R - PLATE_X).toPx(), 94.dp.toPx()),
                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                )
                drawLine(Hair, Offset(DIV_X.toPx(), 8.dp.toPx()), Offset(DIV_X.toPx(), size.height - 8.dp.toPx()), 1.2f)

                // ---- the accent line: his skin asset, drawn at an exact rect and recoloured by
                // the live theme. The shape, the glow and both end fades live in the asset's
                // alpha, so a SRC_IN tint repaints it in the theme's accent without redrawing a
                // single curve of it. Switching theme recolours it on the next frame.
                if (lineBitmap != null) {
                    drawImage(
                        image = lineBitmap,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(lineBitmap.width, lineBitmap.height),
                        dstOffset = IntOffset((-39.7f).dp.toPx().roundToInt(), (-5.7f).dp.toPx().roundToInt()),
                        dstSize = IntSize((974.6f).dp.toPx().roundToInt(), (149.8f).dp.toPx().roundToInt()),
                        colorFilter = ColorFilter.tint(red, BlendMode.SrcIn),
                        filterQuality = FilterQuality.High
                    )
                }
            }

            // ---- disc, carried inside the red semicircle
            Box(
                Modifier.offset(DISC_X, DISC_Y).size(DISC_D).clip(CircleShape)
                    .background(DiscFill)
                    .border(1.dp, Ring, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (!state.logoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = state.logoUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(52.dp)
                    )
                } else {
                    // no logo: the number stands in, fitted inside the circle and sharing the
                    // arch number's baseline so the two read as one design
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
                        NumberT(
                            state.channelNumber?.toString() ?: "",
                            7.dp, 30.dp, DISC_D - 14.dp, 24.sp, 8.sp
                        )
                    }
                }
            }

            // ---- number inside the frame
            val numText = state.channelNumber?.toString().orEmpty()
            NumberT(
                numText, NUM_CX - 17.5.dp, 39.dp, 35.dp, 24.sp, 9.sp
            )
            if (state.badge != null) {
                // his own quality artwork, pasted as-is under the number, centred in the arch
                val logo = qualityLogo(state.badge)
                if (logo != null) {
                    val bh = 16.dp
                    val bw = qualityLogoWidth(state.badge, bh)
                    Image(
                        painter = painterResource(logo),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.offset(NUM_CX - bw / 2, 75.dp).width(bw).height(bh)
                    )
                } else {
                    Box(
                        Modifier.offset(NUM_CX - 30.dp, 75.dp).width(60.dp),
                        contentAlignment = Alignment.Center
                    ) { QualityBadge(state.badge, ChipBlue, Color.White, 16.dp, 9.sp) }
                }
            }

            // ---- programme panel
            if (state.satTag != null) {
                Pill(state.satTag, PANEL_X + 4.dp, 9.dp, 96.dp, 15.dp, Color(0xB30F172A), Blue, 8.5.sp)
            }
            FitT(
                listOfNotNull(numText.takeIf { it.isNotBlank() }, state.channelName?.takeIf { it.isNotBlank() })
                    .joinToString("   "),
                PANEL_X + 4.dp, 11.dp, PANEL_TEXT_R - PANEL_X - 4.dp, 12.5.sp, 8.sp, Navy.text, FontWeight.Bold, TextAlign.End
            )
            FitT(state.programmeTitle.orEmpty(), PANEL_X + 4.dp, 36.dp, PANEL_TEXT_R - PANEL_X - 4.dp, 15.sp, 10.sp, Navy.text, FontWeight.Bold, TextAlign.End)
            if (!state.programmeTitleAlt.isNullOrBlank()) {
                T(state.programmeTitleAlt, PANEL_X + 4.dp, 58.dp, 78.dp, 9.sp, Navy.dim, FontWeight.Normal)
            }
            T(state.remaining.orEmpty(), PANEL_X + 86.dp, 58.dp, 56.dp, 8.5.sp, red, FontWeight.Bold, TextAlign.End)
            FitT(state.timeRange.orEmpty(), PANEL_X + 146.dp, 58.dp, PANEL_TEXT_R - PANEL_X - 146.dp, 8.5.sp, 7.sp, Navy.text, FontWeight.Medium, TextAlign.End)
            Canvas(Modifier.offset(PANEL_X + 4.dp, 78.dp).width(PANEL_R - PANEL_X - 8.dp).height(9.dp)) {
                val cy2 = size.height / 2f
                val p = (state.progress ?: 0f).coerceIn(0f, 1f)
                drawLine(Color(0x66334155), Offset(0f, cy2), Offset(size.width, cy2), 3.dp.toPx())
                if (p > 0f) {
                    drawLine(red, Offset(0f, cy2), Offset(size.width * p, cy2), 3.dp.toPx())
                    drawCircle(Color.White, 4.5.dp.toPx(), Offset(size.width * p, cy2))
                    drawCircle(red, 2.6.dp.toPx(), Offset(size.width * p, cy2))
                }
            }
            FitT(state.nextLine.orEmpty(), PANEL_X + 4.dp, 92.dp, PANEL_TEXT_R - PANEL_X - 4.dp, 9.5.sp, 7.sp, Navy.dim, FontWeight.Medium, TextAlign.Center)

            // ---- telemetry, column A: what the IPTV stream itself reports
            T(state.videoLine.orEmpty(), COL_A_X + 18.dp, 11.dp, COL_A_R - COL_A_X - 18.dp, 10.sp, Navy.text, FontWeight.Medium)

            T("AUDIO", COL_A_X + 18.dp, 31.dp, 58.dp, 9.5.sp, Navy.dim, FontWeight.Medium)
            T(state.audioLine.orEmpty(), COL_A_X + 80.dp, 31.dp, COL_A_R - COL_A_X - 80.dp, 10.sp, Navy.text, FontWeight.Medium)

            val bitratePct: Int? = if (state.bitrate.isNullOrBlank()) null else (state.bitrateFraction * 100f).toInt()
            T("BITRATE", COL_A_X + 18.dp, 51.dp, 58.dp, 9.5.sp, Navy.dim, FontWeight.Medium)
            Meter(COL_A_X + 80.dp, 54.dp, 68.dp, bitratePct, red)
            T(state.bitrate.orEmpty(), COL_A_X + 154.dp, 51.dp, COL_A_R - COL_A_X - 154.dp, 9.5.sp, Navy.text, FontWeight.SemiBold, TextAlign.End)

            val bufferPct: Int? = if (state.bufferText.isNullOrBlank()) null else (state.bufferFraction * 100f).toInt()
            T("BUFFER", COL_A_X + 18.dp, 71.dp, 58.dp, 9.5.sp, Navy.dim, FontWeight.Medium)
            Meter(COL_A_X + 80.dp, 74.dp, 68.dp, bufferPct, Green)
            T(state.bufferText.orEmpty(), COL_A_X + 154.dp, 71.dp, COL_A_R - COL_A_X - 154.dp, 9.5.sp, Navy.text, FontWeight.SemiBold, TextAlign.End)

            Box(Modifier.offset(COL_A_X + 18.dp, 92.dp)) { TechIcon(IconKind.CLOCK, Navy.dim, 11.dp) }
            T("UPTIME", COL_A_X + 34.dp, 90.dp, 58.dp, 9.5.sp, Navy.dim, FontWeight.Medium)
            T(state.uptimeText.orEmpty(), COL_A_X + 92.dp, 90.dp, COL_A_R - COL_A_X - 92.dp, 10.sp, Navy.text, FontWeight.Medium)

            // ---- telemetry, column B
            Box(Modifier.offset(COL_B_X + 4.dp, 12.dp)) { TechIcon(IconKind.NET, Green, 11.dp) }
            T(state.ipAddress.orEmpty(), COL_B_X + 20.dp, 11.dp, 96.dp, 10.sp, Navy.text, FontWeight.Medium)
            Box(Modifier.offset(COL_B_X + 118.dp, 10.dp)) { TechIcon(IconKind.CLOCK, Amber, 12.dp) }
            T(state.clock.orEmpty(), COL_B_X + 134.dp, 7.dp, COL_B_R - COL_B_X - 138.dp, 13.sp, Navy.text, FontWeight.Bold, TextAlign.End)

            Box(Modifier.offset(COL_B_X + 6.dp, 33.dp)) { TechIcon(IconKind.THERMO, Navy.dim, 11.dp) }
            T("CPU", COL_B_X + 22.dp, 31.dp, 26.dp, 9.5.sp, Navy.dim, FontWeight.Medium)
            T(state.cpuTempC?.let { "${it.toInt()}°C" } ?: "", COL_B_X + 48.dp, 31.dp, 44.dp, 10.sp, red, FontWeight.Bold)
            if (!state.location.isNullOrBlank()) {
                T(state.location, COL_B_X + 100.dp, 31.dp, COL_B_R - COL_B_X - 124.dp, 10.5.sp, Navy.text, FontWeight.SemiBold, TextAlign.End)
                Box(Modifier.offset(COL_B_R - 20.dp, 32.dp)) { TechIcon(IconKind.PIN, Blue, 11.dp) }
            }

            if (state.weatherCode >= 0) {
                Box(Modifier.offset(COL_B_X + 6.dp, 53.dp)) { TechIcon(weatherIcon(state.weatherCode), Navy.dim, 12.dp) }
            }
            T(state.weatherTempC?.let { "$it°" } ?: "", COL_B_X + 22.dp, 51.dp, 36.dp, 10.5.sp, Navy.text, FontWeight.SemiBold)
            T(state.weatherCondition.orEmpty(), COL_B_X + 62.dp, 51.dp, COL_B_R - COL_B_X - 68.dp, 10.5.sp, Navy.text, FontWeight.Medium, TextAlign.End)

            // ---- badges: his chip family, solid pills in one row family
            val chips = state.chips.take(5)
            Row(
                Modifier.offset(COL_B_X + 6.dp, 70.dp).width(COL_B_R - COL_B_X - 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                chips.forEachIndexed { i, chip ->
                    when {
                        i == 0 -> QualityBadge(chip, ChipBlue, Color.White, 17.dp, 9.5.sp)
                        i == 1 -> QualityBadge(chip, ChipPurple, Color.White, 17.dp, 9.5.sp)
                        else -> QualityBadge(chip, ChipGreyFill, ChipGreyText, 17.dp, 9.5.sp)
                    }
                }
            }
            Row(
                Modifier.offset(COL_B_X + 6.dp, 91.dp).width(COL_B_R - COL_B_X - 30.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QualityBadge("Rec", ChipGreyFill, ChipGreyText, 17.dp, 9.5.sp)
                QualityBadge("TS", ChipGreyFill, ChipGreyText, 17.dp, 9.5.sp)
                QualityBadge(state.protocolLabel ?: "IPTV", ChipCyan, Color.White, 17.dp, 9.5.sp)
            }
            Box(Modifier.offset(COL_B_R - 18.dp, 91.dp)) { TechIcon(IconKind.LOCK, Green, 11.dp) }
        }
    }
}

@Preview(widthDp = 1280, heightDp = 720, backgroundColor = 0xFF101216, showBackground = true)
@Composable
private fun TvOsdPreview() {
    Navy.apply(Themes.black)
    Box(Modifier.fillMaxSize().background(Color(0xFF101216)), contentAlignment = Alignment.BottomCenter) {
        TvOsd(
            TvOsdUiState(
                channelNumber = 97,
                channelName = "MBC 2",
                badge = "HD",
                satTag = "8.0°W",
                programmeTitle = "My Spy",
                programmeTitleAlt = "صنع الأفلام",
                timeRange = "21:00 - 22:35",
                remaining = "1h 13min left",
                progress = 0.42f,
                videoLine = "H.264  ·  1280x720p  ·  50 fps",
                audioLine = "AAC  ·  2.0  ·  48 kHz",
                bitrate = "2.79 Mb/s",
                bitrateFraction = 0.23f,
                bufferText = "2.1 s",
                bufferFraction = 0.52f,
                uptimeText = "2h 14m",
                nextLine = "NEXT  22:35  ·  Al Hayba",
                ipAddress = "192.168.68.100",
                clock = "21:21",
                cpuTempC = 85f,
                location = "الديوانية",
                weatherTempC = 13,
                weatherCondition = "غائم",
                weatherCode = 3,
                chips = listOf("HD", "H.264", "SUB", "5.1", "MPEG")
            )
        )
    }
}

fun sampleProgramme(): Programme = Programme(
    channelId = "mbc2", title = "My Spy", desc = null, startMs = 0L, endMs = 0L,
    icon = null, category = "Film", year = "2020"
)
