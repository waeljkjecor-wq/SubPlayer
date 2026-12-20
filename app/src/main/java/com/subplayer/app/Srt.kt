package com.subplayer.app

import android.content.Context
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

data class Cue(val start: Long, val end: Long, val text: String)

private val timeRe = Regex("""(\d+):(\d{1,2}):(\d{1,2})[,.](\d{1,3})""")
private val tagRe = Regex("""<[^>]*>|\{[^}]*\}""")
private val blockSplit = Regex("""\n\s*\n""")

fun parseSrt(content: String): List<Cue> {
    val text = content.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
    val out = ArrayList<Cue>()
    for (block in text.split(blockSplit)) {
        val lines = block.trim().lines()
        val ti = lines.indexOfFirst { it.contains("-->") }
        if (ti < 0) continue
        val times = timeRe.findAll(lines[ti]).toList()
        if (times.size < 2) continue
        val body = lines.drop(ti + 1)
            .joinToString("\n") { it.trim() }
            .replace(tagRe, "")
            .trim()
        if (body.isEmpty()) continue
        out += Cue(toMs(times[0]), toMs(times[1]), body)
    }
    return out.sortedBy { it.start }
}

private fun toMs(m: MatchResult): Long {
    val (h, mi, s, ms) = m.destructured
    return h.toLong() * 3_600_000 + mi.toLong() * 60_000 + s.toLong() * 1_000 + ms.padEnd(3, '0').toLong()
}

/** UTF-8 أولاً، وإن فشل نستخدم ترميز Windows-1256 الشائع في ملفات الترجمة العربية */
fun decodeText(bytes: ByteArray): String {
    if (bytes.size >= 2 &&
        ((bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) ||
         (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()))
    ) return String(bytes, Charsets.UTF_16)
    return try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    } catch (e: CharacterCodingException) {
        String(bytes, Charset.forName("windows-1256"))
    }
}

fun readSrt(ctx: Context, uri: Uri): List<Cue> = try {
    ctx.contentResolver.openInputStream(uri)?.use { parseSrt(decodeText(it.readBytes())) } ?: emptyList()
} catch (e: Exception) {
    emptyList()
}

/** يبني أسطر الترجمة من النص وأوقات الضغط */
fun buildCues(lines: List<String>, marks: List<Long>): List<Cue> =
    (0 until minOf(marks.size, lines.size)).map { i ->
        val s = marks[i]
        val e = if (i + 1 < marks.size) marks[i + 1] else s + 4000
        Cue(s, maxOf(e, s + 200), lines[i])
    }

private fun ts(ms: Long): String = String.format(
    java.util.Locale.US, "%02d:%02d:%02d,%03d",
    ms / 3_600_000, (ms / 60_000) % 60, (ms / 1000) % 60, ms % 1000
)

fun toSrt(cues: List<Cue>): String =
    cues.mapIndexed { i, c -> "${i + 1}\n${ts(c.start)} --> ${ts(c.end)}\n${c.text}" }
        .joinToString("\n\n") + "\n"

fun fmtTime(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) String.format(java.util.Locale.US, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
    else String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60)
}

/** آخر سطر بدأ قبل الموضع الحالي (بحث ثنائي) */
fun findCue(cues: List<Cue>, pos: Long): Int {
    var lo = 0
    var hi = cues.size - 1
    var ans = -1
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (cues[mid].start <= pos) { ans = mid; lo = mid + 1 } else hi = mid - 1
    }
    return ans
}
