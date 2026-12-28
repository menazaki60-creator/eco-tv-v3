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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import com.navytv.player.data.SavedPlaylist

/**
 * Settings → Playlists: the sources he saved, each one can be tested, activated or deleted, and
 * the form that adds a new one. A panel keeps its host, user and password on the device only;
 * the password is never shown back, and a row shows the host and the user.
 */
@Composable
fun PlaylistsScreen(
    playlists: List<SavedPlaylist>,
    activeId: String?,
    busyId: String?,
    message: Pair<String, String>?,
    onTest: (SavedPlaylist) -> Unit,
    onToggle: (SavedPlaylist, Boolean) -> Unit,
    onActivate: (SavedPlaylist) -> Unit,
    onDelete: (SavedPlaylist) -> Unit,
    onSave: (SavedPlaylist) -> Unit,
    onClose: () -> Unit
) {
    val accent = Navy.accent
    var kind by remember { mutableStateOf("xtream") }
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    fun draft(): SavedPlaylist = SavedPlaylist(
        id = "p" + System.currentTimeMillis().toString(36),
        name = name.trim().ifBlank {
            if (kind == "xtream") user.trim().ifBlank { "قائمة" } else "قائمة M3U"
        },
        kind = kind,
        host = host.trim(),
        user = user.trim(),
        pass = pass,
        url = url.trim()
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(Modifier.fillMaxSize().background(Color(0xE60B1220)), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .widthIn(max = 720.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(EcoGlass.surface)
                    .border(1.dp, EcoGlass.borderStrong, RoundedCornerShape(14.dp))
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("القوائم", 18.sp, Navy.text, FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Label("Settings → Playlists", 10.sp, accent, FontWeight.SemiBold)
                }
                Spacer(Modifier.height(4.dp))
                Label("القائمة المفعّلة هي اللي بيشتغل عليها التطبيق. الباسورد بيبقى على التلفزيون.", 9.sp, Navy.dimmer, maxLines = 2)
                Spacer(Modifier.height(12.dp))

                if (playlists.isEmpty()) {
                    Label("ما في قوائم محفوظة بعد.", 11.sp, Navy.dim)
                    Spacer(Modifier.height(8.dp))
                }
                playlists.forEach { entry ->
                    val active = entry.id == activeId
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp)
                            .background(if (active) accent.copy(alpha = 0.10f) else Color(0x0AFFFFFF))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Label(entry.name, 13.sp, Navy.text, FontWeight.SemiBold)
                                    if (active) {
                                        Spacer(Modifier.width(8.dp))
                                        Label("مفعّلة", 9.sp, accent, FontWeight.SemiBold)
                                    }
                                }
                                Label(
                                    (if (entry.kind == "xtream") "Xtream  ·  " else "M3U  ·  ") + entry.detail,
                                    9.sp,
                                    Navy.dim,
                                    maxLines = 1
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ActionButton(
                                    if (entry.enabled) "شغالة ✓" else "مطفية",
                                    if (entry.enabled) accent else Accents.silver,
                                    enabled = true
                                ) { onToggle(entry, !entry.enabled) }
                                ActionButton(if (busyId == entry.id) "جاري الفحص" else "فحص", accent, enabled = busyId == null) {
                                    onTest(entry)
                                }
                                ActionButton("حذف", Accents.red, enabled = true) { onDelete(entry) }
                            }
                        }
                        if (message?.first == entry.id) {
                            Spacer(Modifier.height(4.dp))
                            Label(
                                message.second,
                                9.sp,
                                if (message.second.startsWith("تمام")) Accents.green else Accents.red,
                                maxLines = 2
                            )
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Navy.hair))
                }

                Spacer(Modifier.height(14.dp))
                Label("إضافة قائمة", 12.sp, Navy.text, FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ActionButton(if (kind == "xtream") "Xtream Codes ✓" else "Xtream Codes", accent, enabled = true) {
                        kind = "xtream"
                    }
                    ActionButton(if (kind == "m3u") "رابط M3U ✓" else "رابط M3U", accent, enabled = true) {
                        kind = "m3u"
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Label("اسم القائمة (اختياري)", 9.sp, Navy.dim) },
                    textStyle = TextStyle(fontSize = 10.sp, color = Navy.text),
                    colors = fieldColors(accent),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                if (kind == "xtream") {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        singleLine = true,
                        label = { Label("Host  (مثال: http://host:8080)", 9.sp, Navy.dim) },
                        textStyle = TextStyle(fontSize = 10.sp, color = Navy.text),
                        colors = fieldColors(accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = user,
                            onValueChange = { user = it },
                            singleLine = true,
                            label = { Label("Username", 9.sp, Navy.dim) },
                            textStyle = TextStyle(fontSize = 10.sp, color = Navy.text),
                            colors = fieldColors(accent),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = pass,
                            onValueChange = { pass = it },
                            singleLine = true,
                            label = { Label("Password", 9.sp, Navy.dim) },
                            textStyle = TextStyle(fontSize = 10.sp, color = Navy.text),
                            colors = fieldColors(accent),
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        singleLine = true,
                        label = { Label("Playlist URL (M3U)", 9.sp, Navy.dim) },
                        textStyle = TextStyle(fontSize = 10.sp, color = Navy.text),
                        colors = fieldColors(accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton(if (busyId != null) "جاري الفحص" else "فحص", accent, enabled = busyId == null) {
                        onTest(draft())
                    }
                    ActionButton("حفظ", accent, enabled = true) {
                        onSave(draft())
                        name = ""
                        host = ""
                        user = ""
                        pass = ""
                        url = ""
                    }
                    ActionButton("رجوع", Accents.silver, enabled = true) { onClose() }
                }
                Spacer(Modifier.height(10.dp))
                Label("رجوع للإغلاق  ·  OK على أي زر  ·  ما في لمس", 9.sp, Navy.dimmer)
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
        Label(text, 10.sp, if (enabled) EcoGlass.text else EcoGlass.dimmer, FontWeight.SemiBold)
    }
}
