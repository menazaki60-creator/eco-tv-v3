package com.navytv.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.navytv.player.data.GuideMatcher

@Composable
fun GuidePickerDialog(
    channelName: String,
    options: List<Pair<String, String>>,
    accent: Color,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, options) {
        val q = GuideMatcher.normalize(query)
        if (q.isEmpty()) options.take(120)
        else options.filter { GuideMatcher.normalize(it.second).contains(q) || it.first.lowercase().contains(q) }.take(120)
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .width(520.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(EcoGlass.surfaceSolid)
                .border(1.dp, EcoGlass.borderStrong, RoundedCornerShape(14.dp))
                .padding(16.dp)
        ) {
            Label("ربط دليل القناة", 13.sp, Navy.text, FontWeight.Bold)
            Label(channelName, 9.sp, accent, maxLines = 1)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Label("Search the guide", 9.sp, Navy.dim) },
                textStyle = TextStyle(fontSize = 10.sp, color = Navy.text),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Navy.text,
                    unfocusedTextColor = Navy.text,
                    focusedBorderColor = accent,
                    unfocusedBorderColor = Navy.hair,
                    cursorColor = accent,
                    focusedLabelColor = accent,
                    unfocusedLabelColor = Navy.dim,
                    focusedContainerColor = EcoGlass.bgDeep,
                    unfocusedContainerColor = EcoGlass.bgDeep
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                items(filtered) { option ->
                    PickerRow(option.second, option.first, accent) { onPick(option.first) }
                }
            }
            Spacer(Modifier.height(8.dp))
            PickerRow("Clear the manual mapping", "—", Accents.silver) { onPick("") }
        }
    }
}

@Composable
private fun PickerRow(title: String, subtitle: String, accent: Color, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) Color(0xCC24344D) else Color(0x66162033))
            .ecoFocusHalo(focused = focused, radius = 10.dp, accent = accent)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Label(title, 10.sp, Navy.text, FontWeight.Medium, maxLines = 1)
        Spacer(Modifier.weight(1f))
        Label(subtitle, 8.sp, Navy.dimmer, maxLines = 1)
    }
}
