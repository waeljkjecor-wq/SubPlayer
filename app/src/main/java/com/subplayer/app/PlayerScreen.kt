package com.subplayer.app

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.session.MediaController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.pow

@Composable
fun PlayerScreen(
    controller: MediaController?,
    tracks: List<Track>,
    prefs: Prefs,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val view = LocalView.current

    var fs by remember { mutableFloatStateOf(prefs.fontSize) }
    var continuous by remember { mutableStateOf(prefs.continuous) }
    var keepOn by remember { mutableStateOf(prefs.keepOn) }

    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }

    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }
    var currentId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(controller) {
        val c = controller ?: return@LaunchedEffect
        while (true) {
            pos = c.currentPosition
            dur = c.duration.coerceAtLeast(0L)
            playing = c.isPlaying
            currentId = c.currentMediaItem?.mediaId
            title = c.currentMediaItem?.mediaMetadata?.title?.toString() ?: ""
            delay(200)
        }
    }

    val track = tracks.firstOrNull { it.audioUri.toString() == currentId }
    val srt = track?.srtUri
    var cues by remember(srt) { mutableStateOf<List<Cue>?>(null) }
    LaunchedEffect(srt) {
        cues = withContext(Dispatchers.IO) { srt?.let { readSrt(ctx, it) } ?: emptyList() }
    }

    Column(Modifier.fillMaxSize()) {
        // الشريط العلوي
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع") }
            Text(
                title, Modifier.weight(1f), fontFamily = Amiri, fontSize = 18.sp, color = Muted,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            TextButton(onClick = { fs = (fs - 2f).coerceAtLeast(14f); prefs.fontSize = fs }) { Text("A-", fontSize = 15.sp) }
            TextButton(onClick = { fs = (fs + 2f).coerceAtMost(40f); prefs.fontSize = fs }) { Text("A+", fontSize = 17.sp) }
            TextButton(onClick = {
                continuous = !continuous
                prefs.continuous = continuous
            }) { Text(if (continuous) "مستمر" else "سطري", fontSize = 13.sp) }
            IconButton(onClick = {
                keepOn = !keepOn
                prefs.keepOn = keepOn
                Toast.makeText(
                    ctx,
                    if (keepOn) "الشاشة تبقى مضاءة" else "الشاشة تنطفئ تلقائياً",
                    Toast.LENGTH_SHORT
                ).show()
            }) {
                Icon(
                    AppIcons.Bulb, "إبقاء الشاشة مضاءة",
                    tint = if (keepOn) Highlight else Color.White.copy(alpha = 0.35f)
                )
            }
        }

        // منطقة النص
        val list = cues
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                list == null -> {}
                list.isEmpty() -> Text(
                    if (track == null) "" else "لا يوجد ملف srt لهذا الصوت",
                    Modifier.align(Alignment.Center), color = Muted
                )
                else -> SubtitleView(
                    cues = list,
                    position = { controller?.currentPosition ?: 0L },
                    continuous = continuous,
                    fontSize = fs,
                    onTap = { start -> controller?.seekTo(start); controller?.play() },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // أدوات التحكم (من اليسار لليمين كما في كل المشغلات)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Slider(
                    value = if (dragging) dragValue else if (dur > 0) pos.toFloat() / dur else 0f,
                    onValueChange = { dragging = true; dragValue = it },
                    onValueChangeFinished = {
                        controller?.seekTo((dragValue * dur).toLong())
                        dragging = false
                    },
                    colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(fmtTime(if (dragging) (dragValue * dur).toLong() else pos), color = Muted, fontSize = 13.sp)
                    Text(fmtTime(dur), color = Muted, fontSize = 13.sp)
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoundButton(48.dp, onClick = {
                        controller?.let {
                            if (it.currentPosition > 3000 || !it.hasPreviousMediaItem()) it.seekTo(0)
                            else it.seekToPreviousMediaItem()
                        }
                    }) { Icon(AppIcons.Prev, "السابق", tint = Color.White) }
                    RoundButton(48.dp, onClick = {
                        controller?.let { it.seekTo((it.currentPosition - 5000).coerceAtLeast(0)) }
                    }) { Text("−5", color = Color.White, fontSize = 15.sp) }
                    RoundButton(72.dp, color = Accent, onClick = {
                        controller?.let { if (it.isPlaying) it.pause() else it.play() }
                    }) {
                        Icon(
                            if (playing) AppIcons.Pause else AppIcons.Play,
                            if (playing) "إيقاف" else "تشغيل",
                            tint = OnAccent, modifier = Modifier.size(36.dp)
                        )
                    }
                    RoundButton(48.dp, onClick = {
                        controller?.let { it.seekTo(it.currentPosition + 5000) }
                    }) { Text("+5", color = Color.White, fontSize = 15.sp) }
                    RoundButton(48.dp, onClick = {
                        controller?.let { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }
                    }) { Icon(AppIcons.Next, "التالي", tint = Color.White) }
                }
            }
        }
    }
}

/**
 * عرض النص بحركة ناعمة:
 * مستمر: النص يصعد طول الوقت حسب توقيت كل سطر
 * سطري: ثابت، ثم ينزلق بنعومة عند بداية السطر التالي
 */
@Composable
fun SubtitleView(
    cues: List<Cue>,
    position: () -> Long,
    continuous: Boolean,
    fontSize: Float,
    onTap: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val centers = remember(cues) { FloatArray(cues.size) }
    var boxH by remember { mutableIntStateOf(0) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var active by remember { mutableIntStateOf(-1) }

    LaunchedEffect(cues, continuous) {
        var last = 0L
        var first = true
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceAtMost(0.1f)
                last = now
                val t = position()
                val i = findCue(cues, t)
                active = i
                if (cues.isNotEmpty() && boxH > 0) {
                    val c = when {
                        i < 0 -> centers[0]
                        continuous && i + 1 < cues.size -> {
                            val a = cues[i].start
                            val b = cues[i + 1].start
                            val p = ((t - a).toFloat() / (b - a).coerceAtLeast(1L)).coerceIn(0f, 1f)
                            centers[i] + (centers[i + 1] - centers[i]) * p
                        }
                        else -> centers[i]
                    }
                    val target = boxH / 2f - c
                    if (first) {
                        offsetY = target
                        first = false
                    } else {
                        val k = 1f - (1f - if (continuous) 0.2f else 0.1f).pow(dt * 60f)
                        offsetY += (target - offsetY) * k
                    }
                }
            }
        }
    }

    Box(modifier.clipToBounds().onSizeChanged { boxH = it.height }) {
        Column(
            Modifier
                .fillMaxWidth()
                // يسمح للعمود بأن يكون أطول من الشاشة حتى تُرسم كل الأسطر
                .wrapContentHeight(align = Alignment.Top, unbounded = true)
                .graphicsLayer { translationY = offsetY }
        ) {
            cues.forEachIndexed { i, cue ->
                val on = i == active
                val scale by animateFloatAsState(if (on) 1.1f else 1f, tween(350), label = "s")
                val color by animateColorAsState(
                    if (on) Highlight else Color.White.copy(alpha = 0.42f), tween(350), label = "c"
                )
                Text(
                    cue.text,
                    Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { centers[i] = it.positionInParent().y + it.size.height / 2f }
                        .clickable { onTap(cue.start) }
                        .padding(horizontal = 28.dp, vertical = 10.dp)
                        .graphicsLayer { scaleX = scale; scaleY = scale },
                    textAlign = TextAlign.Center,
                    fontFamily = Amiri,
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize * 1.8f).sp,
                    color = color
                )
            }
        }
    }
}
