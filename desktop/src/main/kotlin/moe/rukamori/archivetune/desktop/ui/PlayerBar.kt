/*
 * ArchiveTune for Windows - unofficial desktop port
 * GPL-3.0 License. Derived from ArchiveTune (c) Rukamori - github.com/rukamori/ArchiveTune
 */
package moe.rukamori.archivetune.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.rukamori.archivetune.desktop.data.LibraryStore
import moe.rukamori.archivetune.desktop.data.formatTime
import moe.rukamori.archivetune.desktop.player.PlayerController
import moe.rukamori.archivetune.desktop.player.RepeatMode

@Composable
fun PlayerBar(
    controller: PlayerController,
    library: LibraryStore,
    lyricsVisible: Boolean,
    onToggleLyrics: () -> Unit,
) {
    val track by controller.current.collectAsState()
    val isPlaying by controller.isPlaying.collectAsState()
    val loading by controller.loading.collectAsState()
    val position by controller.positionMs.collectAsState()
    val length by controller.lengthMs.collectAsState()
    val shuffle by controller.shuffle.collectAsState()
    val repeat by controller.repeat.collectAsState()
    val volume by controller.volume.collectAsState()
    val liked by library.liked.collectAsState()
    val message by controller.message.collectAsState()

    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }

    // Prefer the engine's length; fall back to the catalogue duration until VLC reports it.
    val totalMs = if (length > 0) length else (track?.durationSec ?: 0).coerceAtLeast(0) * 1000L
    val sliderValue = if (dragging) dragValue else if (totalMs > 0) position.toFloat() / totalMs else 0f

    Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            message?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Now playing
                Row(Modifier.width(300.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Thumbnail(track?.thumbnail, 56.dp)
                    Column(Modifier.weight(1f)) {
                        Text(track?.title ?: "Nothing playing", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                        Text(track?.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    track?.let { t ->
                        val isLiked = liked.any { it.id == t.id }
                        IconButton(onClick = { controller.toggleLike(t) }) {
                            Icon(
                                if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Transport + seek
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = controller::toggleShuffle) {
                            Icon(Icons.Rounded.Shuffle, "Shuffle", tint = if (shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = controller::previous) { Icon(Icons.Rounded.SkipPrevious, "Previous") }
                        IconButton(onClick = controller::togglePlayPause, modifier = Modifier.size(48.dp)) {
                            if (loading) {
                                CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                            } else {
                                Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (isPlaying) "Pause" else "Play", modifier = Modifier.size(32.dp))
                            }
                        }
                        IconButton(onClick = controller::next) { Icon(Icons.Rounded.SkipNext, "Next") }
                        IconButton(onClick = controller::cycleRepeat) {
                            Icon(
                                if (repeat == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                "Repeat",
                                tint = if (repeat != RepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatTime(if (dragging) (dragValue * totalMs).toLong() else position), style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = sliderValue.coerceIn(0f, 1f),
                            onValueChange = {
                                dragging = true
                                dragValue = it
                            },
                            onValueChangeFinished = {
                                if (totalMs > 0) controller.seekTo((dragValue * totalMs).toLong())
                                dragging = false
                            },
                            enabled = totalMs > 0,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        )
                        Text(formatTime(totalMs), style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Lyrics toggle + volume
                Row(Modifier.width(240.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                    IconButton(onClick = onToggleLyrics) {
                        Icon(Icons.Rounded.Lyrics, "Lyrics", tint = if (lyricsVisible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = volume / 100f,
                        onValueChange = { controller.setVolume((it * 100).toInt()) },
                        modifier = Modifier.width(120.dp).padding(start = 8.dp),
                    )
                }
            }
        }
    }
}
