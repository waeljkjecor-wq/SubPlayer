package com.subplayer.app

import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.session.MediaController
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SyncScreen(
    track: Track,
    controller: MediaController?,
    folder: Uri?,
    onSaved: () -> Unit,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current

    var text by remember { mutableStateOf("") }
    var syncing by remember { mutableStateOf(false) }
    val marks = remember { mutableStateListOf<Long>() }
    var msg by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    var pos by remember { mutableLongStateOf(0L) }

    val lines = remember(text) { text.lines().map { it.trim() }.filter { it.isNotEmpty() } }

    // إذا كان للصوت ملف srt سابق نضع نصه جاهزاً
    LaunchedEffect(track) {
        val uri = track.srtUri ?: return@LaunchedEffect
        val c = withContext(Dispatchers.IO) { readSrt(ctx, uri) }
        if (c.isNotEmpty() && text.isEmpty()) text = c.joinToString("\n") { it.text.replace('\n', ' ') }
    }

    LaunchedEffect(controller) {
        val c = controller ?: return@LaunchedEffect
        while (true) {
            playing = c.isPlaying
            pos = c.currentPosition
            delay(200)
        }
    }

    DisposableEffect(syncing) {
        view.keepScreenOn = syncing
        onDispose { view.keepScreenOn = false }
    }

    fun stop() {
        syncing = false
        controller?.pause()
    }

    BackHandler(enabled = syncing) { stop() }

    fun save() {
        val f = folder
        if (f == null) { msg = "لم يتم اختيار مجلد"; return }
        if (marks.isEmpty()) { msg = "لم تضغط أي جملة بعد"; return }
        val content = toSrt(buildCues(lines, marks))
        msg = "جاري الحفظ…"
        scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { writeSrt(ctx, f, track, content) }.getOrNull() }
            msg = if (ok != null) {
                onSaved()
                "تم الحفظ: ${track.name}.srt في نفس مجلد الصوت"
            } else {
                "تعذر الحفظ. ارجع للشاشة الرئيسية واضغط \"تغيير\" واختر المجلد من جديد لمنح صلاحية الكتابة"
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (syncing) stop() else onBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع")
            }
            Text(
                "مزامنة: " + track.name, Modifier.weight(1f),
                fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }

        if (!syncing) {
            Text("الصق نص الدعاء، وكل جملة في سطر مستقل.", color = Muted, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                textStyle = TextStyle(fontFamily = Amiri, fontSize = 20.sp, lineHeight = 34.sp, color = Color.White),
                placeholder = { Text("اللهم إني أسألك\nباسمك العظيم\nأن تغفر لي", fontFamily = Amiri, fontSize = 20.sp) }
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("عدد الجمل: ${lines.size}", color = Highlight, fontSize = 15.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { clipboard.getText()?.text?.let { text = it } }) { Text("لصق") }
                TextButton(onClick = { text = "" }) { Text("مسح") }
            }
            Button(
                onClick = {
                    if (lines.isEmpty()) { msg = "اكتب أو الصق النص أولاً"; return@Button }
                    val c = controller ?: run { msg = "المشغل غير جاهز، حاول مرة أخرى"; return@Button }
                    marks.clear()
                    msg = ""
                    c.setMediaItem(track.toMediaItem())
                    c.prepare()
                    c.seekTo(0)
                    c.play()
                    syncing = true
                },
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(bottom = 0.dp)
            ) { Text("ابدأ المزامنة من أول الصوت", fontSize = 17.sp) }
            if (msg.isNotEmpty()) Text(msg, color = Highlight, modifier = Modifier.padding(vertical = 6.dp))
            Spacer(Modifier.height(12.dp))
        } else {
            val k = marks.size
            val done = k > lines.size

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${minOf(k, lines.size)} من ${lines.size}", color = Muted, modifier = Modifier.weight(1f))
                Text(fmtTime(pos), color = Muted)
                Spacer(Modifier.width(12.dp))
                RoundButton(44.dp, onClick = {
                    controller?.let { it.seekTo((it.currentPosition - 3000).coerceAtLeast(0)) }
                }) { Text("−3", color = Color.White, fontSize = 14.sp) }
                Spacer(Modifier.width(8.dp))
                RoundButton(44.dp, onClick = {
                    controller?.let { if (it.isPlaying) it.pause() else it.play() }
                }) {
                    Icon(if (playing) AppIcons.Pause else AppIcons.Play, null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
            }
            Spacer(Modifier.height(10.dp))

            // الزر الكبير
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (done) DoneGreen else Accent)
                    .clickable(enabled = !done) {
                        controller?.let { c ->
                            if (!c.isPlaying) c.play()
                            marks.add(c.currentPosition)
                        }
                    }
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val ink = if (done) Color.White else OnAccent
                    if (k in 1..lines.size) {
                        Text(
                            lines[k - 1], fontFamily = Amiri, fontWeight = FontWeight.Bold,
                            fontSize = 28.sp, lineHeight = 46.sp, color = ink, textAlign = TextAlign.Center
                        )
                        Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.25f)))
                    }
                    when {
                        k < lines.size -> {
                            Text("اضغط مع أول كلمة من:", fontSize = 13.sp, color = ink.copy(alpha = 0.75f))
                            Text(
                                lines[k], fontFamily = Amiri, fontWeight = FontWeight.Bold,
                                fontSize = 22.sp, lineHeight = 36.sp, color = ink.copy(alpha = 0.85f), textAlign = TextAlign.Center
                            )
                            for (j in k + 1 until minOf(k + 3, lines.size)) {
                                Text(
                                    lines[j], fontFamily = Amiri, fontSize = 17.sp, lineHeight = 28.sp,
                                    color = ink.copy(alpha = 0.5f), textAlign = TextAlign.Center
                                )
                            }
                        }
                        k == lines.size -> Text("اضغط عند نهاية آخر جملة", fontSize = 18.sp, color = ink)
                        else -> {
                            Text("انتهت المزامنة ✓", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = ink)
                            Text("اضغط حفظ", fontSize = 15.sp, color = ink)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        if (marks.isNotEmpty()) {
                            val t = marks.removeAt(marks.lastIndex)
                            controller?.seekTo((t - 3000).coerceAtLeast(0))
                        }
                    },
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Icon(AppIcons.Undo, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تراجع")
                }
                Button(onClick = { save() }, modifier = Modifier.weight(1f).height(52.dp)) {
                    Icon(AppIcons.Save, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("حفظ srt")
                }
            }
            Text(
                msg, color = Highlight, fontSize = 14.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            )
        }
    }
}
