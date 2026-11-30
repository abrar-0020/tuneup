/*
 * ArchiveTune for Windows - unofficial desktop port
 * GPL-3.0 License. Derived from ArchiveTune (c) Rukamori - github.com/rukamori/ArchiveTune
 */
package moe.rukamori.archivetune.desktop.data

data class LyricLine(
    val timeMs: Long,
    val text: String,
)

data class Lyrics(
    val lines: List<LyricLine>,
    /** True when timestamps are real (LRC); false for plain, unsynced text. */
    val synced: Boolean,
)

private val LRC_TIME = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

/** Parses LRC text ("[mm:ss.xx] words"). Falls back to plain lines when no timestamps exist. */
fun parseLyrics(raw: String): Lyrics {
    val synced = mutableListOf<LyricLine>()
    raw.lineSequence().forEach { line ->
        val stamps = LRC_TIME.findAll(line).toList()
        if (stamps.isEmpty()) return@forEach
        val text = line.substring(stamps.last().range.last + 1).trim()
        stamps.forEach { m ->
            val minutes = m.groupValues[1].toLong()
            val seconds = m.groupValues[2].toLong()
            val fraction = m.groupValues[3]
            val millis =
                when (fraction.length) {
                    0 -> 0L
                    1 -> fraction.toLong() * 100
                    2 -> fraction.toLong() * 10
                    else -> fraction.take(3).toLong()
                }
            synced += LyricLine(minutes * 60_000 + seconds * 1000 + millis, text)
        }
    }
    if (synced.isNotEmpty()) return Lyrics(synced.sortedBy { it.timeMs }, synced = true)

    val plain = raw.lines().map { LyricLine(0L, it.trim()) }
    return Lyrics(plain, synced = false)
}

/** Index of the line that should be highlighted at [positionMs], or -1 before the first line. */
fun Lyrics.activeIndex(positionMs: Long): Int {
    if (!synced) return -1
    var result = -1
    for (i in lines.indices) {
        if (lines[i].timeMs <= positionMs) result = i else break
    }
    return result
}
