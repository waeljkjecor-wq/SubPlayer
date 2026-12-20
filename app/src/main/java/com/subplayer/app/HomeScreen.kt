package com.subplayer.app

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeScreen(
    folderTitle: String?,
    tracks: List<Track>,
    loading: Boolean,
    nowPlaying: String?,
    onPickFolder: () -> Unit,
    onBrowse: () -> Unit,
    onResume: () -> Unit,
    onSync: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Text("مشغل الترجمة", fontFamily = Amiri, fontWeight = FontWeight.Bold, fontSize = 40.sp, color = Accent)
        Text("استمع واقرأ النص مع الصوت", color = Muted, fontSize = 15.sp)
        Spacer(Modifier.height(4.dp))

        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CardBg).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(AppIcons.Folder, null, tint = Highlight, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    folderTitle ?: "لم يتم اختيار مجلد",
                    fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    when {
                        folderTitle == null -> "اختر المجلد الذي فيه الصوت وملفات srt"
                        loading -> "جاري القراءة…"
                        else -> "${tracks.size} ملف صوتي · ${tracks.count { it.srtUri != null }} مع نص"
                    },
                    color = Muted, fontSize = 13.sp
                )
            }
            TextButton(onClick = onPickFolder) { Text(if (folderTitle == null) "اختيار" else "تغيير") }
        }

        HomeTile(AppIcons.Headphones, "متابعة الاستماع", nowPlaying ?: "لا يوجد تشغيل حالي", nowPlaying != null, onResume)
        HomeTile(AppIcons.ListIc, "تصفح والبحث", "كل ملفات المجلد مع البحث", folderTitle != null, onBrowse)
        HomeTile(AppIcons.Sync, "المزامنة وصنع ملف srt", "اضغط مع بداية كل جملة واحفظ بجانب الصوت", folderTitle != null, onSync)
    }
}

@Composable
private fun HomeTile(icon: ImageVector, title: String, sub: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CardBg)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(Accent), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = OnAccent, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(sub, color = Muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
