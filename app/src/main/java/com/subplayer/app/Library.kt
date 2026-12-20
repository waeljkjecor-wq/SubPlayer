package com.subplayer.app

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import java.text.Normalizer

data class Track(val name: String, val audioUri: Uri, val srtUri: Uri?)

val AUDIO_EXT = setOf("mp3", "m4a", "aac", "wav", "ogg", "oga", "opus", "flac", "amr", "wma", "mka", "weba")

private val diacritics = Regex("[\\u064B-\\u0652\\u0670\\u0640\\u200E\\u200F]")
private val separators = Regex("[\\s_\\-.()\\[\\]]+")

/** يوحّد الاسم حتى تتطابق الأسماء رغم اختلاف المسافات والتشكيل والهمزات */
fun normName(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFC)
        .replace(diacritics, "")
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
        .replace('ى', 'ي').replace('ة', 'ه')
        .replace(separators, "")

/** ترتيب طبيعي: درس 2 قبل درس 10 */
object NaturalOrder : Comparator<String> {
    private val chunk = Regex("\\d+|\\D+")
    override fun compare(a: String, b: String): Int {
        val x = chunk.findAll(a).map { it.value }.toList()
        val y = chunk.findAll(b).map { it.value }.toList()
        for (i in 0 until minOf(x.size, y.size)) {
            val p = x[i]
            val q = y[i]
            val r = if (p[0].isDigit() && q[0].isDigit()) {
                val pt = p.trimStart('0')
                val qt = q.trimStart('0')
                if (pt.length != qt.length) pt.length - qt.length else pt.compareTo(qt)
            } else p.compareTo(q, ignoreCase = true)
            if (r != 0) return r
        }
        return x.size - y.size
    }
}

fun scanFolder(ctx: Context, tree: Uri): List<Track> = try {
    val files = DocumentFile.fromTreeUri(ctx, tree)?.listFiles() ?: emptyArray()
    val srts = HashMap<String, Uri>()
    val auds = ArrayList<Pair<Uri, String>>()
    for (f in files) {
        if (!f.isFile) continue
        val n = f.name ?: continue
        val dot = n.lastIndexOf('.')
        if (dot < 1) continue
        val base = n.substring(0, dot)
        val ext = n.substring(dot + 1).lowercase()
        if (ext == "srt") srts[normName(base)] = f.uri
        else if (ext in AUDIO_EXT) auds += f.uri to base
    }
    val used = HashSet<String>()
    val tracks = auds.map { (uri, base) ->
        val k = normName(base)
        val s = srts[k]
        if (s != null) used += k
        Track(base, uri, s)
    }.toMutableList()
    // ملف صوت واحد وملف srt واحد: نربطهما مهما كان الاسم
    val loneS = srts.keys - used
    val loneA = tracks.indices.filter { tracks[it].srtUri == null }
    if (loneS.size == 1 && loneA.size == 1) {
        val i = loneA[0]
        tracks[i] = tracks[i].copy(srtUri = srts[loneS.first()])
    }
    tracks.sortedWith(compareBy(NaturalOrder) { it.name })
} catch (e: Exception) {
    emptyList()
}

fun folderName(ctx: Context, tree: Uri): String? =
    try { DocumentFile.fromTreeUri(ctx, tree)?.name } catch (e: Exception) { null }

/** يحفظ ملف srt بنفس اسم ملف الصوت وفي نفس المجلد، ويستبدل القديم إن وجد */
fun writeSrt(ctx: Context, tree: Uri, track: Track, content: String): Uri? {
    val name = track.name + ".srt"
    val target = track.srtUri ?: run {
        val dir = DocumentFile.fromTreeUri(ctx, tree) ?: return null
        dir.findFile(name)?.uri ?: dir.createFile("application/octet-stream", name)?.uri
    } ?: return null
    val out = ctx.contentResolver.openOutputStream(target, "wt") ?: return null
    out.use { it.write(content.toByteArray(Charsets.UTF_8)) }
    return target
}

fun Track.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(audioUri.toString())
    .setUri(audioUri)
    .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(audioUri).build())
    .setMediaMetadata(MediaMetadata.Builder().setTitle(name).build())
    .build()

class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)
    var folder: Uri?
        get() = p.getString("folder", null)?.let { Uri.parse(it) }
        set(v) = p.edit().putString("folder", v?.toString()).apply()
    var fontSize: Float
        get() = p.getFloat("fs", 22f)
        set(v) = p.edit().putFloat("fs", v).apply()
    var continuous: Boolean
        get() = p.getBoolean("cont", true)
        set(v) = p.edit().putBoolean("cont", v).apply()
    var keepOn: Boolean
        get() = p.getBoolean("keep", true)
        set(v) = p.edit().putBoolean("keep", v).apply()
}
