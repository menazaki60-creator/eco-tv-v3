package com.navytv.player.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.navytv.player.R

/**
 * The seven colour themes of the Thamer Navy Blue skin, taken from the skin's own builder
 * (NAVY_THEMES / NAVY_BARS in tnbbuilder.py). Every colour below is the skin's exact value.
 */
data class SkinTheme(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val c0: Long,
    val c1: Long,
    val acc: Long,
    val bg0: Long,
    val bg1: Long,
    val edge: Long,
    val panel: Long,
    val snrA: Long,
    val snrB: Long,
    val agcA: Long,
    val agcB: Long,
    val bitA: Long,
    val bitB: Long
)

object Themes {

    val eco = SkinTheme(
        "eco", "ECO Glass - cyan & indigo", "إيكو زجاجي - سماوي ونيلي",
        0xFF0F172A, 0xFF1E293B, 0xFF38BDF8, 0xFF0F172A, 0xFF162033, 0xFF6366F1, 0xFF0B1220,
        0xFF4F46E5, 0xFF38BDF8, 0xFF312E81, 0xFF6366F1, 0xFF0E7490, 0xFF38BDF8
    )
    val black = SkinTheme(
        "black", "Black - red", "أسود وأحمر",
        0xFF000000, 0xFF8E0E18, 0xFFFF4D5A, 0xFF000000, 0xFF141416, 0xFFFF9AA2, 0xFF000000,
        0xFF7A0A12, 0xFFFF3B4A, 0xFF7A5A0C, 0xFFFFD24D, 0xFF1E4FA8, 0xFF7FB0FF
    )
    val navy = SkinTheme(
        "navy", "Navy - indigo to pink", "كحلي - نيلي إلى وردي",
        0xFF2E287A, 0xFFB0306C, 0xFFF0649E, 0xFF0E0D26, 0xFF1B1742, 0xFFFF9CC8, 0xFF15133A,
        0xFF6A1BD0, 0xFFFF2E7E, 0xFF2140D8, 0xFF1FD1FF, 0xFF0A7A6A, 0xFF2EF0C8
    )
    val ocean = SkinTheme(
        "ocean", "Ocean - blue to turquoise", "محيط - أزرق إلى فيروزي",
        0xFF123C7C, 0xFF0E9A9E, 0xFF3FD8E0, 0xFF07142A, 0xFF0E2646, 0xFF9AF0F0, 0xFF0C1C36,
        0xFF0A3FA0, 0xFF00B4FF, 0xFF006B7A, 0xFF00E5C8, 0xFF4A1A9A, 0xFFA070FF
    )
    val sunset = SkinTheme(
        "sunset", "Sunset - purple to orange", "غروب - بنفسجي إلى برتقالي",
        0xFF5A1E6E, 0xFFD9602A, 0xFFFF9A4D, 0xFF170C20, 0xFF2A1232, 0xFFFFC58F, 0xFF1E1026,
        0xFFA0200E, 0xFFFF6A1A, 0xFF9A1E5E, 0xFFFFB020, 0xFF1E4FA8, 0xFF7FB0FF
    )
    val emerald = SkinTheme(
        "emerald", "Emerald - deep green", "زمردي - أخضر عميق",
        0xFF0F4A3E, 0xFF1E9E78, 0xFF45E0A4, 0xFF06180F, 0xFF0B2A22, 0xFFA8F5D8, 0xFF0A211B,
        0xFF07603A, 0xFF00E08A, 0xFF2E6A00, 0xFFA8F000, 0xFF1E4FA8, 0xFF7FB0FF
    )
    val crimson = SkinTheme(
        "crimson", "Crimson - dark red", "قرمزي - أحمر داكن",
        0xFF3A0E22, 0xFFC02838, 0xFFFF5468, 0xFF130A10, 0xFF24101C, 0xFFFFB0BA, 0xFF1C0C14,
        0xFF7A0014, 0xFFFF3355, 0xFF8A0F5A, 0xFFFF3DA0, 0xFF1E4FA8, 0xFF7FB0FF
    )
    val royal = SkinTheme(
        "royal", "Royal - blue to violet", "ملكي - أزرق إلى بنفسجي",
        0xFF1A2A80, 0xFF6A2AB8, 0xFF8FA8FF, 0xFF0A0E26, 0xFF151C46, 0xFFC8D4FF, 0xFF0F172A,
        0xFF2A1AA0, 0xFF6E7BFF, 0xFF5A10A8, 0xFFC46BFF, 0xFF0A7A6A, 0xFF2EF0C8
    )

    /** ECO Glass is the default theme. */
    val all = listOf(eco, black, navy, ocean, sunset, emerald, crimson, royal)

    fun of(id: String?): SkinTheme = all.firstOrNull { it.id == id } ?: eco
}

/** Shared dark glassmorphism tokens matching the ECO TiviMate 6 design system. */
object EcoGlass {
    val bg = Color(0xFF0F172A)
    val bgDeep = Color(0xFF0B1220)
    val rail = Color(0xEE0B1220)
    val surface = Color(0xD91E293B)
    val surfaceSolid = Color(0xFF1E293B)
    val surfaceAlt = Color(0xB8182334)
    val border = Color(0x52334155)
    val borderStrong = Color(0x88475569)
    val cyan = Color(0xFF38BDF8)
    val indigo = Color(0xFF6366F1)
    val halo = Color(0x4738BDF8)
    val text = Color(0xFFE2E8F0)
    val dim = Color(0xFF94A3B8)
    val dimmer = Color(0xFF64748B)
    val live = Color(0xFFEF4444)
    val good = Color(0xFF4ADE80)
}

private fun mix(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f
)

private fun dark(c: Color, f: Float): Color = Color(c.red * f, c.green * f, c.blue * f, 1f)

/**
 * Live palette. Every value is Compose state, so switching the theme recolours the whole app
 * on the next frame without restarting it.
 */
object Navy {
    var themeId by mutableStateOf("eco")
        private set

    var accent by mutableStateOf(Color(Themes.eco.acc))
        private set
    var edge by mutableStateOf(Color(Themes.eco.edge))
        private set
    var c0 by mutableStateOf(Color(Themes.eco.c0))
        private set
    var c1 by mutableStateOf(Color(Themes.eco.c1))
        private set

    var bgTop by mutableStateOf(EcoGlass.bg)
        private set
    var bgBottom by mutableStateOf(EcoGlass.bgDeep)
        private set
    var panel by mutableStateOf(EcoGlass.rail)
        private set
    var card by mutableStateOf(EcoGlass.surface)
        private set
    var cardSoft by mutableStateOf(EcoGlass.surfaceAlt)
        private set
    var row by mutableStateOf(Color(0x991E293B))
        private set
    var rowFocused by mutableStateOf(Color(0xCC24344D))
        private set
    var disc by mutableStateOf(Color(0xFF162033))
        private set
    var hair by mutableStateOf(EcoGlass.border)
        private set
    var text by mutableStateOf(EcoGlass.text)
        private set
    var dim by mutableStateOf(EcoGlass.dim)
        private set
    var dimmer by mutableStateOf(EcoGlass.dimmer)
        private set
    var live by mutableStateOf(EcoGlass.live)
        private set
    var good by mutableStateOf(EcoGlass.good)
        private set

    var snrA by mutableStateOf(Color(Themes.eco.snrA))
        private set
    var snrB by mutableStateOf(Color(Themes.eco.snrB))
        private set
    var agcA by mutableStateOf(Color(Themes.eco.agcA))
        private set
    var agcB by mutableStateOf(Color(Themes.eco.agcB))
        private set
    var bitA by mutableStateOf(Color(Themes.eco.bitA))
        private set
    var bitB by mutableStateOf(Color(Themes.eco.bitB))
        private set

    fun apply(theme: SkinTheme) {
        themeId = theme.id
        accent = Color(theme.acc)
        edge = Color(theme.edge)
        c0 = Color(theme.c0)
        c1 = Color(theme.c1)
        if (theme.id == "eco") {
            panel = EcoGlass.rail
            bgTop = EcoGlass.bg
            bgBottom = EcoGlass.bgDeep
            card = EcoGlass.surface
            cardSoft = EcoGlass.surfaceAlt
            row = Color(0x991E293B)
            rowFocused = Color(0xCC24344D)
            disc = Color(0xFF162033)
            hair = EcoGlass.border
            text = EcoGlass.text
            dim = EcoGlass.dim
            dimmer = EcoGlass.dimmer
            live = EcoGlass.live
            good = EcoGlass.good
        } else {
            panel = Color(theme.panel)
            val b0 = Color(theme.bg0)
            val b1 = Color(theme.bg1)
            bgTop = mix(b0, b1, 0.35f)
            bgBottom = dark(b0, 0.72f)
            card = mix(b0, b1, 0.60f).copy(alpha = 0.90f)
            cardSoft = mix(b0, b1, 0.42f).copy(alpha = 0.80f)
            row = mix(b0, b1, 0.30f).copy(alpha = 0.75f)
            rowFocused = mix(mix(b0, b1, 0.55f), Color(theme.acc), 0.24f)
            disc = mix(b0, b1, 0.35f)
            hair = Color(0x33FFFFFF)
            text = Color(0xFFE2E8F0)
            dim = Color(0xFF94A3B8)
            dimmer = Color(0xFF64748B)
            live = Color(0xFFEF4444)
            good = Color(0xFF4ADE80)
        }
        snrA = Color(theme.snrA); snrB = Color(theme.snrB)
        agcA = Color(theme.agcA); agcB = Color(theme.agcB)
        bitA = Color(theme.bitA); bitB = Color(theme.bitB)
    }
}

/** The name the app shows. One place, so a rename is one edit. */
object Brand {
    const val name = "ECO"
}

/** Fixed helper colours used by small widgets (favourite star, neutral buttons). */
object Accents {
    val red = Color(0xFFEF4444)
    val gold = Color(0xFFFBBF24)
    val silver = Color(0xFF94A3B8)
    val green = Color(0xFF4ADE80)
}

/** Type system: Inter for Latin & numbers, Almarai for Arabic. */
object NavyFonts {
    val latin = FontFamily(
        Font(R.font.inter, FontWeight.Light),
        Font(R.font.inter, FontWeight.Normal),
        Font(R.font.inter, FontWeight.Medium),
        Font(R.font.inter, FontWeight.SemiBold),
        Font(R.font.inter_bold, FontWeight.Bold)
    )
    val arabic = FontFamily(Font(R.font.almarai))
    val clock = FontFamily(Font(R.font.inter_bold))

    fun forText(text: String): FontFamily =
        if (text.any { it.code in 0x0600..0x06FF || it.code in 0xFB50..0xFDFF || it.code in 0xFE70..0xFEFF }) arabic else latin
}
