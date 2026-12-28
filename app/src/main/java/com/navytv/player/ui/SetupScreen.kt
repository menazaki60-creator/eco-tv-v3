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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** what the setup screen hands back when the user saves */
data class SetupInput(
    val mode: String,
    val host: String,
    val user: String,
    val pass: String,
    val playlistUrl: String,
    val guideUrl: String
)

@Composable
fun SetupScreen(
    mode: String,
    xtHost: String,
    xtUser: String,
    xtPass: String,
    playlistUrl: String,
    guideUrl: String,
    themeId: String,
    epgEnabled: Boolean,
    city: String,
    busy: Boolean,
    error: String?,
    guideBusy: Boolean = false,
    canCancel: Boolean,
    onSave: (SetupInput) -> Unit,
    onPlaylists: () -> Unit = {},
    onRefreshList: () -> Unit = {},
    onCrashLog: () -> Unit = {},
    onSendReport: () -> Unit = {},
    onFeatures: () -> Unit = {},
    onGroups: () -> Unit = {},
    cleanNames: Boolean = true,
    autoLogos: Boolean = true,
    onCleanNames: (Boolean) -> Unit = {},
    onAutoLogos: (Boolean) -> Unit = {},
    version: String = "",
    versionCode: Int = 0,
    updateVersion: String? = null,
    updateBusy: Boolean = false,
    updateLine: String = "",
    updateProgress: Int = 0,
    onCheckUpdate: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onGuideRefresh: () -> Unit = {},
    guideState: String = "",
    hideDead: Boolean = false,
    onHideDead: (Boolean) -> Unit = {},
    deadCount: Int = 0,
    onClearDead: () -> Unit = {},
    onSearch: () -> Unit = {},
    onProfile: () -> Unit = {},
    onSection: (String) -> Unit = {},
    onTheme: (String) -> Unit,
    onEpg: (Boolean) -> Unit,
    onCity: (String) -> Unit,
    onCancel: () -> Unit
) {
    val accent = Navy.accent
    var source by remember { mutableStateOf(mode) }
    var host by remember { mutableStateOf(xtHost) }
    var xuser by remember { mutableStateOf(xtUser) }
    var xpass by remember { mutableStateOf(xtPass) }
    var playlist by remember { mutableStateOf(playlistUrl) }
    var guide by remember { mutableStateOf(guideUrl) }
    var cityText by remember { mutableStateOf(city) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(EcoGlass.bg, EcoGlass.bgDeep)))
        ) {
            EcoRail(
                active = RailSection.Settings,
                accent = accent,
                onSelect = { section ->
                    when (section) {
                        RailSection.Profile -> onProfile()
                        RailSection.Search -> onSearch()
                        RailSection.Live -> onSection("live")
                        RailSection.Guide -> onSection("guide")
                        RailSection.Movies -> onSection("movies")
                        RailSection.Series -> onSection("series")
                        RailSection.Settings -> Unit
                    }
                }
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Box(Modifier.weight(1f).fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) {
                    Column(
                        Modifier
                            .widthIn(max = 760.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(EcoGlass.surface)
                            .border(1.dp, EcoGlass.borderStrong, RoundedCornerShape(14.dp))
                            .padding(20.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(Brand.name, 18.sp, Navy.text, FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Label("الإعداد", 12.sp, accent, FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ActionButton(if (busy) "Loading…" else "Save & load", accent, enabled = !busy) {
                    onSave(
                        SetupInput(
                            mode = source,
                            host = host.trim(),
                            user = xuser.trim(),
                            pass = xpass,
                            playlistUrl = playlist.trim(),
                            guideUrl = guide.trim()
                        )
                    )
                }
                if (canCancel) {
                    Spacer(Modifier.width(10.dp))
                    ActionButton("Cancel", Accents.silver, enabled = true, onClick = onCancel)
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ActionButton("القوائم المحفوظة", accent, enabled = true) { onPlaylists() }
                Spacer(Modifier.width(8.dp))
                Label("إضافة / فحص / تفعيل / حذف", 9.sp, Navy.dimmer)
            }
            Spacer(Modifier.height(4.dp))
            Label(
                "الصق رابط قائمة M3U ورابط دليل XMLTV. القائمة تبقى على تلفزيونك.",
                9.sp,
                Navy.dim,
                maxLines = 3
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                ActionButton(if (source == "xtream") "Xtream panel \u2713" else "Xtream panel", accent, enabled = true) {
                    source = "xtream"
                }
                ActionButton(if (source == "m3u") "M3U link \u2713" else "M3U link", accent, enabled = true) {
                    source = "m3u"
                }
            }
            Spacer(Modifier.height(9.dp))
            if (source == "xtream") {
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    singleLine = true,
                    label = { Label("Panel host  (e.g. http://host:8080)", 9.sp, Navy.dim) },
                    textStyle = TextStyle(fontSize = 10.sp, color = Navy.text),
                    colors = fieldColors(accent),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = xuser,
                        onValueChange = { xuser = it },
                        singleLine = true,
                        label = { Label("Username", 9.sp, Navy.dim) },
                        textStyle = TextStyle(fontSize = 10.sp, color = Navy.text),
                        colors = fieldColors(accent),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = xpass,
                        onValueChange = { xpass = it },
                        singleLine = true,
                        label = { Label("Password", 9.sp, Navy.dim) },
                        textStyle = TextStyle(fontSize = 10.sp, color = Navy.text),
                        colors = fieldColors(accent),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Label("Live channels only - the movies and series stay out so the list opens fast. The login stays on this device.", 8.sp, Navy.dimmer, maxLines = 2)
                Spacer(Modifier.height(8.dp))
            } else {
            OutlinedTextField(
                value = playlist,
                onValueChange = { playlist = it },
                singleLine = true,
                label = { Label("Playlist URL (M3U)", 9.sp, Navy.dim) },
                textStyle = TextStyle(fontSize = 10.sp, color = Navy.text),
                colors = fieldColors(accent),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            }
            OutlinedTextField(
                value = guide,
                onValueChange = { guide = it },
                singleLine = true,
                label = { Label("Guide URL (XMLTV, plain or gzip)", 9.sp, Navy.dim) },
                textStyle = TextStyle(fontSize = 10.sp, color = Navy.text),
                colors = fieldColors(accent),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = cityText,
                onValueChange = { cityText = it; onCity(it) },
                singleLine = true,
                label = { Label("City for the weather (Open-Meteo, no key)", 9.sp, Navy.dim) },
                textStyle = TextStyle(fontSize = 10.sp, color = Navy.text),
                colors = fieldColors(accent),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Label("لون الثيم - سبعة ألوان", 9.sp, Navy.dimmer, FontWeight.SemiBold)
            Spacer(Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                Themes.all.forEach { theme ->
                    ThemeDot(theme, themeId == theme.id) { onTheme(theme.id) }
                }
            }
            Spacer(Modifier.height(4.dp))
            Label(Themes.of(themeId).nameAr + "  ·  " + Themes.of(themeId).nameEn, 9.sp, accent, FontWeight.Medium)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label("أسماء القنوات ولوجوهاتها", 9.sp, Navy.dimmer, FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                ActionButton(if (cleanNames) "تنظيف الأسماء: شغال" else "تنظيف الأسماء: مطفي", if (cleanNames) accent else Accents.silver, enabled = true) {
                    onCleanNames(!cleanNames)
                }
                Spacer(Modifier.width(8.dp))
                ActionButton(if (autoLogos) "اللوجوهات: شغال" else "اللوجوهات: مطفي", if (autoLogos) accent else Accents.silver, enabled = true) {
                    onAutoLogos(!autoLogos)
                }
                Spacer(Modifier.width(8.dp))
                ActionButton(if (hideDead) "إخفاء المتوقفة: شغال" else "إخفاء المتوقفة: مطفي", if (hideDead) accent else Accents.silver, enabled = true) {
                    onHideDead(!hideDead)
                }
            }
            Spacer(Modifier.height(4.dp))
            Label(
                "الاسم الخام محفوظ دايماً للبحث والتشخيص. التغيير بيطبّق فوراً بلا إعادة تحميل القائمة.",
                8.sp, Navy.dimmer, maxLines = 2
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Label("القنوات المتوقفة: $deadCount", 9.sp, if (deadCount > 0) Accents.red else EcoGlass.dim)
                ActionButton("مسح القائمة", if (deadCount > 0) Accents.red else EcoGlass.dimmer, enabled = deadCount > 0) { onClearDead() }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Label("دليل البرامج", 9.sp, Navy.dimmer, FontWeight.SemiBold)
                ActionButton(if (epgEnabled) "EPG: On" else "EPG: Off", if (epgEnabled) accent else Accents.silver, enabled = true) {
                    onEpg(!epgEnabled)
                }
                ActionButton(if (guideBusy) "جاري تحديث الدليل" else "تحديث الدليل", accent, enabled = !guideBusy) {
                    onGuideRefresh()
                }
                ActionButton("تحديث القائمة", accent, enabled = true) { onRefreshList() }
                ActionButton("الجروبات", accent, enabled = true) { onGroups() }
                ActionButton("سجل الأعطال", Accents.silver, enabled = true) { onCrashLog() }
                ActionButton("ابعت الريبورت", accent, enabled = true) { onSendReport() }
            }
            if (guideState.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(EcoGlass.bgDeep)
                        .border(1.dp, EcoGlass.border, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Label(guideState.replace("\n", "  ·  "), 9.sp, EcoGlass.dim, maxLines = 4)
                }
            }
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Label(error, 9.sp, Accents.red, maxLines = 3)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Label("التحديثات", 9.sp, Navy.dimmer, FontWeight.SemiBold)
                ActionButton(if (updateBusy) "جاري..." else "فحص التحديث", accent, enabled = !updateBusy) { onCheckUpdate() }
                if (updateVersion != null) {
                    ActionButton("تحديث إلى $updateVersion", accent, enabled = !updateBusy) { onInstallUpdate() }
                }
            }
            if (updateBusy && updateProgress > 0) {
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50)).background(EcoGlass.bgDeep)
                    ) {
                        Box(
                            Modifier.fillMaxWidth((updateProgress / 100f).coerceIn(0.02f, 1f)).height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Brush.horizontalGradient(listOf(EcoGlass.indigo, EcoGlass.cyan)))
                        )
                    }
                    Label("$updateProgress%", 9.sp, accent, FontWeight.SemiBold)
                }
            }
            if (updateLine.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Label(updateLine, 9.sp, if (updateVersion != null) accent else Navy.dimmer, maxLines = 2)
            }
            Spacer(Modifier.height(12.dp))
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(id = com.navytv.player.R.drawable.eco_logo),
                contentDescription = null,
                modifier = Modifier.height(58.dp),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(3.dp).height(14.dp).background(accent))
                Spacer(Modifier.width(8.dp))
                Label("تم التنفيذ بواسطة Instinct", 11.sp, Navy.text, FontWeight.SemiBold)
                Spacer(Modifier.width(10.dp))
                ActionButton("المميزات", Accents.silver, enabled = true) { onFeatures() }
                Spacer(Modifier.width(8.dp))
                val verText = when {
                    version.isBlank() -> ""
                    versionCode > 0 -> "ECO $version ($versionCode)"
                    else -> "ECO $version"
                }
                if (verText.isNotEmpty()) Label(verText, 10.sp, accent, FontWeight.Medium)
            }
            Spacer(Modifier.height(6.dp))
            Label(
                "Tip: on the TV remote press OK on a field to open the keyboard; the Google TV app or a USB keyboard can paste.",
                8.sp,
                Navy.dimmer,
                maxLines = 3
            )
                    }
                }
            }
        }
    }
}

@Composable
private fun fieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Navy.text,
    unfocusedTextColor = Navy.text,
    focusedBorderColor = accent,
    unfocusedBorderColor = Navy.hair,
    cursorColor = accent,
    focusedLabelColor = accent,
    unfocusedLabelColor = Navy.dim,
    focusedContainerColor = EcoGlass.bgDeep,
    unfocusedContainerColor = EcoGlass.bgDeep
)

@Composable
private fun ThemeDot(theme: SkinTheme, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .size(if (focused) 30.dp else 25.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(theme.c0), Color(theme.c1), Color(theme.acc))))
            .border(if (selected || focused) 2.dp else 1.dp, if (focused) EcoGlass.cyan else if (selected) EcoGlass.indigo else EcoGlass.borderStrong, CircleShape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
    )
}

@Composable
private fun ActionButton(text: String, color: Color, enabled: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) color.copy(alpha = 0.24f) else Color(0x661E293B))
            .ecoFocusHalo(focused = focused, radius = 10.dp, accent = color)
            .onFocusChanged { focused = it.isFocused }
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Label(text, 10.5.sp, if (enabled) EcoGlass.text else EcoGlass.dimmer, FontWeight.SemiBold)
    }
}
