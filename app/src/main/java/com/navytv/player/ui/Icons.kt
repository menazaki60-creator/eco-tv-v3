package com.navytv.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class IconKind {
    SCREEN, GAUGE, FILM, SPEAKER, BARS, STACK, SIGNAL, CLOCK,
    STAR, GEAR, LIST, SUN, CLOUD, RAIN, SNOW, BOLT, FOG,
    NET, THERMO, PIN, LOCK, KEY
}

/** Small monochrome line icons drawn in code, so nothing is fetched. */
@Composable
fun TechIcon(kind: IconKind, tint: Color, size: Dp = 10.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = (w * 0.13f).coerceAtLeast(1f)
        val stroke = Stroke(width = sw, cap = StrokeCap.Round)
        when (kind) {
            IconKind.SCREEN -> {
                drawRoundRect(tint, Offset(w * 0.08f, h * 0.16f), Size(w * 0.84f, h * 0.58f), CornerRadius(1.5f, 1.5f), style = stroke)
                drawLine(tint, Offset(w * 0.5f, h * 0.74f), Offset(w * 0.5f, h * 0.9f), sw)
                drawLine(tint, Offset(w * 0.3f, h * 0.9f), Offset(w * 0.7f, h * 0.9f), sw)
            }
            IconKind.NET -> {
                drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.15f, h * 0.2f), sw)
                drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.85f, h * 0.2f), sw)
                drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.88f), sw)
                drawCircle(tint, w * 0.07f, Offset(w * 0.15f, h * 0.2f))
                drawCircle(tint, w * 0.07f, Offset(w * 0.85f, h * 0.2f))
                drawCircle(tint, w * 0.09f, Offset(w * 0.5f, h * 0.88f))
            }
            IconKind.THERMO -> {
                drawLine(tint, Offset(w * 0.45f, h * 0.15f), Offset(w * 0.45f, h * 0.62f), sw)
                drawCircle(tint, w * 0.2f, Offset(w * 0.45f, h * 0.74f), style = stroke)
                drawLine(tint, Offset(w * 0.65f, h * 0.2f), Offset(w * 0.65f, h * 0.45f), sw)
            }
            IconKind.PIN -> {
                drawCircle(tint, w * 0.26f, Offset(w * 0.5f, h * 0.36f), style = stroke)
                drawLine(tint, Offset(w * 0.33f, h * 0.56f), Offset(w * 0.5f, h * 0.9f), sw)
                drawLine(tint, Offset(w * 0.67f, h * 0.56f), Offset(w * 0.5f, h * 0.9f), sw)
            }
            IconKind.LOCK -> {
                drawRoundRect(tint, Offset(w * 0.2f, h * 0.45f), Size(w * 0.6f, h * 0.45f), CornerRadius(1.5f, 1.5f), style = stroke)
                drawArc(tint, 180f, 180f, false, Offset(w * 0.3f, h * 0.14f), Size(w * 0.4f, h * 0.5f), style = stroke)
            }
            IconKind.KEY -> {
                drawCircle(tint, w * 0.18f, Offset(w * 0.24f, h * 0.5f), style = stroke)
                drawLine(tint, Offset(w * 0.42f, h * 0.5f), Offset(w * 0.88f, h * 0.5f), sw)
                drawLine(tint, Offset(w * 0.72f, h * 0.5f), Offset(w * 0.72f, h * 0.72f), sw)
            }
            IconKind.GAUGE -> {
                drawArc(tint, 180f, 180f, false, Offset(w * 0.1f, h * 0.25f), Size(w * 0.8f, h * 0.8f), style = stroke)
                drawLine(tint, Offset(w * 0.5f, h * 0.65f), Offset(w * 0.72f, h * 0.4f), sw)
            }
            IconKind.FILM -> {
                drawRoundRect(tint, Offset(w * 0.1f, h * 0.2f), Size(w * 0.8f, h * 0.6f), CornerRadius(1.5f, 1.5f), style = stroke)
                drawLine(tint, Offset(w * 0.35f, h * 0.2f), Offset(w * 0.35f, h * 0.8f), sw)
                drawLine(tint, Offset(w * 0.65f, h * 0.2f), Offset(w * 0.65f, h * 0.8f), sw)
            }
            IconKind.SPEAKER -> {
                val p = Path().apply {
                    moveTo(w * 0.12f, h * 0.38f); lineTo(w * 0.32f, h * 0.38f); lineTo(w * 0.5f, h * 0.2f)
                    lineTo(w * 0.5f, h * 0.8f); lineTo(w * 0.32f, h * 0.62f); lineTo(w * 0.12f, h * 0.62f); close()
                }
                drawPath(p, tint, style = stroke)
                drawArc(tint, -50f, 100f, false, Offset(w * 0.45f, h * 0.3f), Size(w * 0.4f, h * 0.4f), style = stroke)
            }
            IconKind.BARS -> {
                drawLine(tint, Offset(w * 0.2f, h * 0.85f), Offset(w * 0.2f, h * 0.6f), sw)
                drawLine(tint, Offset(w * 0.5f, h * 0.85f), Offset(w * 0.5f, h * 0.35f), sw)
                drawLine(tint, Offset(w * 0.8f, h * 0.85f), Offset(w * 0.8f, h * 0.15f), sw)
            }
            IconKind.STACK -> {
                drawLine(tint, Offset(w * 0.15f, h * 0.28f), Offset(w * 0.85f, h * 0.28f), sw)
                drawLine(tint, Offset(w * 0.15f, h * 0.5f), Offset(w * 0.85f, h * 0.5f), sw)
                drawLine(tint, Offset(w * 0.15f, h * 0.72f), Offset(w * 0.6f, h * 0.72f), sw)
            }
            IconKind.SIGNAL -> {
                drawCircle(tint, radius = w * 0.1f, center = Offset(w * 0.5f, h * 0.6f))
                drawArc(tint, 200f, 140f, false, Offset(w * 0.2f, h * 0.15f), Size(w * 0.6f, h * 0.6f), style = stroke)
            }
            IconKind.CLOCK -> {
                drawCircle(tint, radius = w * 0.4f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.26f), sw)
                drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.68f, h * 0.58f), sw)
            }
            IconKind.STAR -> {
                val p = Path()
                for (i in 0 until 10) {
                    val angle = Math.toRadians((i * 36 - 90).toDouble())
                    val r = if (i % 2 == 0) w * 0.45f else w * 0.19f
                    val x = w * 0.5f + (Math.cos(angle) * r).toFloat()
                    val y = h * 0.5f + (Math.sin(angle) * r).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                drawPath(p, tint)
            }
            IconKind.GEAR -> {
                drawCircle(tint, radius = w * 0.22f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                for (i in 0 until 6) {
                    val a = Math.toRadians((i * 60).toDouble())
                    val x1 = w * 0.5f + (Math.cos(a) * w * 0.3f).toFloat()
                    val y1 = h * 0.5f + (Math.sin(a) * h * 0.3f).toFloat()
                    val x2 = w * 0.5f + (Math.cos(a) * w * 0.45f).toFloat()
                    val y2 = h * 0.5f + (Math.sin(a) * h * 0.45f).toFloat()
                    drawLine(tint, Offset(x1, y1), Offset(x2, y2), sw)
                }
            }
            IconKind.LIST -> {
                for (i in 0 until 3) {
                    val y = h * (0.25f + i * 0.25f)
                    drawCircle(tint, radius = w * 0.07f, center = Offset(w * 0.2f, y))
                    drawLine(tint, Offset(w * 0.4f, y), Offset(w * 0.85f, y), sw)
                }
            }
            IconKind.SUN -> {
                drawCircle(tint, radius = w * 0.22f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                for (i in 0 until 8) {
                    val a = Math.toRadians((i * 45).toDouble())
                    val x1 = w * 0.5f + (Math.cos(a) * w * 0.3f).toFloat()
                    val y1 = h * 0.5f + (Math.sin(a) * h * 0.3f).toFloat()
                    val x2 = w * 0.5f + (Math.cos(a) * w * 0.45f).toFloat()
                    val y2 = h * 0.5f + (Math.sin(a) * h * 0.45f).toFloat()
                    drawLine(tint, Offset(x1, y1), Offset(x2, y2), sw)
                }
            }
            IconKind.CLOUD -> {
                drawCircle(tint, radius = w * 0.18f, center = Offset(w * 0.36f, h * 0.52f), style = stroke)
                drawCircle(tint, radius = w * 0.24f, center = Offset(w * 0.58f, h * 0.48f), style = stroke)
                drawLine(tint, Offset(w * 0.18f, h * 0.68f), Offset(w * 0.82f, h * 0.68f), sw)
            }
            IconKind.RAIN -> {
                drawCircle(tint, radius = w * 0.22f, center = Offset(w * 0.5f, h * 0.4f), style = stroke)
                for (i in 0 until 3) {
                    val x = w * (0.3f + i * 0.2f)
                    drawLine(tint, Offset(x, h * 0.62f), Offset(x - w * 0.05f, h * 0.85f), sw)
                }
            }
            IconKind.SNOW -> {
                for (i in 0 until 3) {
                    val a = Math.toRadians((i * 60).toDouble())
                    val dx = (Math.cos(a) * w * 0.35f).toFloat()
                    val dy = (Math.sin(a) * h * 0.35f).toFloat()
                    drawLine(tint, Offset(w * 0.5f - dx, h * 0.5f - dy), Offset(w * 0.5f + dx, h * 0.5f + dy), sw)
                }
            }
            IconKind.BOLT -> {
                val p = Path().apply {
                    moveTo(w * 0.58f, h * 0.1f); lineTo(w * 0.3f, h * 0.55f); lineTo(w * 0.48f, h * 0.55f)
                    lineTo(w * 0.4f, h * 0.9f); lineTo(w * 0.72f, h * 0.42f); lineTo(w * 0.52f, h * 0.42f); close()
                }
                drawPath(p, tint)
            }
            IconKind.FOG -> {
                for (i in 0 until 3) {
                    val y = h * (0.3f + i * 0.2f)
                    drawLine(tint, Offset(w * 0.12f, y), Offset(w * 0.88f, y), sw)
                }
            }
        }
    }
}

fun weatherIcon(code: Int): IconKind = when (code) {
    0 -> IconKind.SUN
    1, 2, 3 -> IconKind.CLOUD
    45, 48 -> IconKind.FOG
    in 51..67 -> IconKind.RAIN
    in 71..77, 85, 86 -> IconKind.SNOW
    in 80..82 -> IconKind.RAIN
    in 95..99 -> IconKind.BOLT
    else -> IconKind.CLOUD
}
