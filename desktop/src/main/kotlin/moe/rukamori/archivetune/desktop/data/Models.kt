/*
 * ArchiveTune for Windows - unofficial desktop port
 * GPL-3.0 License. Derived from ArchiveTune (c) Rukamori - github.com/rukamori/ArchiveTune
 */
package moe.rukamori.archivetune.desktop.data

import kotlinx.serialization.Serializable
import moe.rukamori.archivetune.innertube.models.SongItem

@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    /** Duration in seconds, or -1 if unknown. */
    val durationSec: Int = -1,
    val thumbnail: String? = null,
)

fun SongItem.toTrack(): Track =
    Track(
        id = id,
        title = title,
        artist = artists.joinToString(", ") { it.name }.ifBlank { "Unknown artist" },
        album = album?.name,
        durationSec = duration ?: -1,
        thumbnail = thumbnail,
    )

fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
