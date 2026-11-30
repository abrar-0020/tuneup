/*
 * ArchiveTune for Windows - unofficial desktop port
 * GPL-3.0 License. Derived from ArchiveTune (c) Rukamori - github.com/rukamori/ArchiveTune
 */
package moe.rukamori.archivetune.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import moe.rukamori.archivetune.desktop.data.LibraryStore
import moe.rukamori.archivetune.desktop.player.AudioEngine
import moe.rukamori.archivetune.desktop.player.PlayerController
import moe.rukamori.archivetune.desktop.ui.LibraryScreen
import moe.rukamori.archivetune.desktop.ui.LyricsPanel
import moe.rukamori.archivetune.desktop.ui.PlayerBar
import moe.rukamori.archivetune.desktop.ui.QueueScreen
import moe.rukamori.archivetune.desktop.ui.SearchScreen
import moe.rukamori.archivetune.innertube.YouTube
import moe.rukamori.archivetune.innertube.models.YouTubeLocale

private enum class Page { SEARCH, LIBRARY, QUEUE }

private val ArchiveColors =
    darkColorScheme(
        primary = Color(0xFF8B8DF8),
        background = Color(0xFF12121A),
        surface = Color(0xFF1B1B26),
        surfaceVariant = Color(0xFF2A2A38),
    )

fun main() {
    val library = LibraryStore()
    val engine = AudioEngine()
    // Main dispatcher = Compose/Swing event thread (provided by kotlinx-coroutines-swing).
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val controller = PlayerController(engine, library, scope)

    // Warm up InnerTube in the background so the first search is fast.
    scope.launch(Dispatchers.IO) {
        YouTube.locale = YouTubeLocale(gl = "US", hl = "en")
        YouTube.visitorData().getOrNull()?.let { YouTube.visitorData = it }
    }

    application {
        Window(
            onCloseRequest = {
                controller.shutdown()
                exitApplication()
            },
            title = "ArchiveTune",
            state = rememberWindowState(width = 1200.dp, height = 780.dp),
        ) {
            App(controller, library, engine.isAvailable)
        }
    }
}

@Composable
private fun App(
    controller: PlayerController,
    library: LibraryStore,
    vlcAvailable: Boolean,
) {
    MaterialTheme(colorScheme = ArchiveColors) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            var page by remember { mutableStateOf(Page.SEARCH) }
            var lyricsVisible by remember { mutableStateOf(true) }

            Column(Modifier.fillMaxSize()) {
                if (!vlcAvailable) {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "VLC was not found, so audio is disabled. Install 64-bit VLC from videolan.org, then restart ArchiveTune.",
                            modifier = Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    NavigationRail {
                        NavigationRailItem(page == Page.SEARCH, { page = Page.SEARCH }, { Icon(Icons.Rounded.Search, null) }, label = { Text("Search") })
                        NavigationRailItem(page == Page.LIBRARY, { page = Page.LIBRARY }, { Icon(Icons.Rounded.LibraryMusic, null) }, label = { Text("Library") })
                        NavigationRailItem(page == Page.QUEUE, { page = Page.QUEUE }, { Icon(Icons.Rounded.QueueMusic, null) }, label = { Text("Queue") })
                    }
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        when (page) {
                            Page.SEARCH -> SearchScreen(controller, library)
                            Page.LIBRARY -> LibraryScreen(controller, library)
                            Page.QUEUE -> QueueScreen(controller, library)
                        }
                    }
                    if (lyricsVisible) {
                        VerticalDivider()
                        Box(Modifier.width(380.dp).fillMaxHeight()) { LyricsPanel(controller) }
                    }
                }
                PlayerBar(controller, library, lyricsVisible) { lyricsVisible = !lyricsVisible }
            }
        }
    }
}
