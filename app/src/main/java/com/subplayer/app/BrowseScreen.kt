package com.subplayer.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun BrowseScreen(
    tracks: List<Track>,
    loading: Boolean,
    hasFolder: Boolean,
    forSync: Boolean,
    onBack: () -> Unit,
    onPickFolder: () -> Unit,
    onOpen: (Int) -> Unit,
    onSync: (Track) -> Unit
) {
    var q by remember { mutableStateOf("") }
    var filter by remember { mutableIntStateOf(0) }
    val nq = remember(q) { normName(q) }
    val shown = remember(tracks, nq, filter) {
        tracks.withIndex().filter { (_, t) ->
            (nq.isEmpty() || normName(t.name).contains(nq)) && when (filter) {
                1 -> t.srtUri != null
                2 -> t.srtUri == null
                else -> true
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع") }
            Text(
                if (forSync) "اختر ملفاً للمزامنة" else "تصفح الملفات",
                fontSize = 20.sp, fontWeight = FontWeight.Bold
            )
        }
        OutlinedTextField(
            value = q,
            onValueChange = { q = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            placeholder = { Text("ابحث بالاسم") }
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Chip("الكل", filter == 0) { filter = 0 }
            Chip("مع نص", filter == 1) { filter = 1 }
            Chip("بدون نص", filter == 2) { filter = 2 }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                !hasFolder -> Column(
                    Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("لم يتم اختيار مجلد", color = Muted)
                    Button(onClick = onPickFolder) { Text("اختيار المجلد") }
                }
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                shown.isEmpty() -> Text(
                    "لا توجد نتائج", color = Muted,
                    modifier = Modifier.align(Alignment.Center), textAlign = TextAlign.Center
                )
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(shown, key = { it.value.audioUri.toString() }) { iv ->
                        val t = iv.value
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { if (forSync) onSync(t) else onOpen(iv.index) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                t.name, Modifier.weight(1f), fontSize = 17.sp,
                                maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (t.srtUri != null) "نص ✓" else "بدون نص",
                                color = if (t.srtUri != null) Highlight else Muted, fontSize = 12.sp
                            )
                            if (!forSync) {
                                IconButton(onClick = { onSync(t) }) {
                                    Icon(AppIcons.Sync, "مزامنة", tint = Color.White.copy(alpha = 0.7f))
                                }
                            }
                        }
                        HorizontalDivider(color = Color(0xFF2A2A2A))
                    }
                }
            }
        }
    }
}
