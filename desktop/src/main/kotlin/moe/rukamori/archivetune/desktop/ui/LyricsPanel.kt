/*
 * ArchiveTune for Windows - unofficial desktop port
 * GPL-3.0 License. Derived from ArchiveTune (c) Rukamori - github.com/rukamori/ArchiveTune
 */
package moe.rukamori.archivetune.desktop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.rukamori.archivetune.desktop.data.activeIndex
import moe.rukamori.archivetune.desktop.player.LyricsState
import moe.rukamori.archivetune.desktop.player.PlayerController

@Composable
fun LyricsPanel(controller: PlayerController) {
    val state by controller.lyrics.collectAsState()
    val position by controller.positionMs.collectAsState()

    Box(Modifier.fillMaxSize()) {
        when (val s = state) {
            LyricsState.Idle -> Text("Play a song to see lyrics", Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.onSurfaceVariant)
            LyricsState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            LyricsState.NotFound -> Text("No lyrics found", Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.onSurfaceVariant)
            is LyricsState.Found -> {
                val lyrics = s.lyrics
                val active = lyrics.activeIndex(position)
                val listState = rememberLazyListState()

                // Keep the active line roughly centred as playback advances.
                LaunchedEffect(active) {
                    if (active >= 0) listState.animateScrollToItem((active - 3).coerceAtLeast(0))
                }

                LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = 20.dp),
                    state = listState,
                ) {
                    itemsIndexed(lyrics.lines) { i, line ->
                        val isActive = lyrics.synced && i == active
                        Text(
                            text = line.text.ifBlank { "♪" },
                            fontSize = if (isActive) 22.sp else 18.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            color =
                                when {
                                    !lyrics.synced -> MaterialTheme.colorScheme.onSurface
                                    isActive -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                                    .then(if (lyrics.synced) Modifier.clickable { controller.seekTo(line.timeMs) } else Modifier),
                        )
                    }
                }
            }
        }
    }
}
