/*
 * ArchiveTune for Windows - unofficial desktop port
 * GPL-3.0 License. Derived from ArchiveTune (c) Rukamori - github.com/rukamori/ArchiveTune
 */
package moe.rukamori.archivetune.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.rukamori.archivetune.desktop.data.LibraryStore
import moe.rukamori.archivetune.desktop.data.Track
import moe.rukamori.archivetune.desktop.data.toTrack
import moe.rukamori.archivetune.desktop.player.PlayerController
import moe.rukamori.archivetune.innertube.YouTube
import moe.rukamori.archivetune.innertube.YouTube.SearchFilter
import moe.rukamori.archivetune.innertube.models.SongItem

@Composable
fun SearchScreen(
    controller: PlayerController,
    library: LibraryStore,
) {
    val scope = rememberCoroutineScope()
    val liked by library.liked.collectAsState()
    val current by controller.current.collectAsState()

    var query by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var results by remember { mutableStateOf<List<Track>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var searched by remember { mutableStateOf(false) }

    fun runSearch(text: String) {
        if (text.isBlank()) return
        query = text
        suggestions = emptyList()
        loading = true
        error = null
        scope.launch {
            val result = withContext(Dispatchers.IO) { YouTube.search(text, SearchFilter.FILTER_SONG) }
            loading = false
            searched = true
            result
                .onSuccess { page -> results = page.items.filterIsInstance<SongItem>().map { it.toTrack() } }
                .onFailure { error = it.message ?: "Search failed" }
        }
    }

    // Debounced suggestions while typing.
    LaunchedEffect(query) {
        if (query.length < 2) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(250)
        suggestions =
            withContext(Dispatchers.IO) { YouTube.searchSuggestions(query) }
                .getOrNull()
                ?.queries
                .orEmpty()
                .take(6)
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search songs, artists, albums") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = {
                        query = ""
                        results = emptyList()
                        searched = false
                    }) { Icon(Icons.Rounded.Close, contentDescription = "Clear") }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { runSearch(query) }),
        )

        if (suggestions.isNotEmpty() && !loading) {
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.take(4).forEach { s ->
                    AssistChip(onClick = { runSearch(s) }, label = { Text(s) })
                }
            }
        }

        Box(Modifier.fillMaxSize().padding(top = 8.dp)) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                error != null -> Text(error!!, Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.error)
                searched && results.isEmpty() -> Text("No songs found", Modifier.align(Alignment.Center))
                !searched ->
                    Text(
                        "Search YouTube Music.\nClick a song to play it with radio, or use the buttons to queue it.",
                        Modifier.align(Alignment.Center),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                else ->
                    LazyColumn(Modifier.fillMaxSize()) {
                        itemsIndexed(results, key = { _, t -> t.id }) { _, track ->
                            TrackRow(
                                track = track,
                                isCurrent = current?.id == track.id,
                                isLiked = liked.any { it.id == track.id },
                                onClick = { controller.playWithRadio(track) },
                                onToggleLike = { controller.toggleLike(track) },
                                onPlayNext = { controller.playNext(track) },
                                onAddToQueue = { controller.enqueue(track) },
                            )
                        }
                    }
            }
        }
    }
}

@Composable
fun LibraryScreen(
    controller: PlayerController,
    library: LibraryStore,
) {
    val liked by library.liked.collectAsState()
    val history by library.history.collectAsState()
    val current by controller.current.collectAsState()
    var tab by remember { mutableStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Liked (${liked.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("History (${history.size})") })
        }
        val list = if (tab == 0) liked else history
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (tab == 0) "Songs you like will appear here" else "Songs you play will appear here",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
                itemsIndexed(list, key = { _, t -> t.id }) { index, track ->
                    TrackRow(
                        track = track,
                        isCurrent = current?.id == track.id,
                        isLiked = liked.any { it.id == track.id },
                        onClick = { controller.playList(list, index) },
                        onToggleLike = { controller.toggleLike(track) },
                        onPlayNext = { controller.playNext(track) },
                        onAddToQueue = { controller.enqueue(track) },
                    )
                }
            }
        }
    }
}

@Composable
fun QueueScreen(
    controller: PlayerController,
    library: LibraryStore,
) {
    val queue by controller.queue.collectAsState()
    val index by controller.index.collectAsState()
    val liked by library.liked.collectAsState()
    val listState = rememberLazyListState()

    LaunchedEffect(index) {
        if (index in queue.indices) listState.animateScrollToItem(index)
    }

    if (queue.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("The queue is empty", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), state = listState) {
        itemsIndexed(queue) { i, track ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    TrackRow(
                        track = track,
                        isCurrent = i == index,
                        isLiked = liked.any { it.id == track.id },
                        onClick = { controller.playQueueIndex(i) },
                        onToggleLike = { controller.toggleLike(track) },
                    )
                }
                if (i != index) {
                    IconButton(onClick = { controller.removeFromQueue(i) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove from queue")
                    }
                }
            }
        }
    }
}
