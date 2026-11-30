/*
 * ArchiveTune for Windows - unofficial desktop port
 * GPL-3.0 License. Derived from ArchiveTune (c) Rukamori - github.com/rukamori/ArchiveTune
 */
package moe.rukamori.archivetune.desktop.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.rukamori.archivetune.desktop.data.LibraryStore
import moe.rukamori.archivetune.desktop.data.Lyrics
import moe.rukamori.archivetune.desktop.data.Track
import moe.rukamori.archivetune.desktop.data.parseLyrics
import moe.rukamori.archivetune.desktop.data.toTrack
import moe.rukamori.archivetune.innertube.YouTube
import moe.rukamori.archivetune.innertube.models.WatchEndpoint
import moe.rukamori.archivetune.lrclib.LrcLib

enum class RepeatMode { OFF, ALL, ONE }

sealed interface LyricsState {
    data object Idle : LyricsState

    data object Loading : LyricsState

    data object NotFound : LyricsState

    data class Found(
        val lyrics: Lyrics,
    ) : LyricsState
}

/** Owns the queue and ties together stream resolution, the audio engine, lyrics and history. */
class PlayerController(
    private val engine: AudioEngine,
    private val library: LibraryStore,
    private val scope: CoroutineScope,
) {
    private val _queue = MutableStateFlow<List<Track>>(emptyList())
    private val _index = MutableStateFlow(-1)
    private val _current = MutableStateFlow<Track?>(null)
    private val _loading = MutableStateFlow(false)
    private val _message = MutableStateFlow<String?>(null)
    private val _lyrics = MutableStateFlow<LyricsState>(LyricsState.Idle)
    private val _shuffle = MutableStateFlow(false)
    private val _repeat = MutableStateFlow(RepeatMode.OFF)
    private val _volume = MutableStateFlow(library.volume)

    val queue: StateFlow<List<Track>> = _queue
    val index: StateFlow<Int> = _index
    val current: StateFlow<Track?> = _current
    val loading: StateFlow<Boolean> = _loading
    val message: StateFlow<String?> = _message
    val lyrics: StateFlow<LyricsState> = _lyrics
    val shuffle: StateFlow<Boolean> = _shuffle
    val repeat: StateFlow<RepeatMode> = _repeat
    val volume: StateFlow<Int> = _volume

    val isPlaying: StateFlow<Boolean> get() = engine.isPlaying
    val positionMs: StateFlow<Long> get() = engine.positionMs
    val lengthMs: StateFlow<Long> get() = engine.lengthMs

    private var playJob: Job? = null
    private var lyricsJob: Job? = null
    private var radioJob: Job? = null
    private var consecutiveFailures = 0

    init {
        engine.setVolume(_volume.value)
        // vlcj calls these on its own native thread: always hop to our scope before touching the player.
        engine.onFinished = { scope.launch { onTrackEnded() } }
        engine.onError = {
            scope.launch {
                _message.value = "Playback error"
                handleFailureAndSkip()
            }
        }
    }

    /** Play a list (e.g. search results) starting at [start]. */
    fun playList(
        tracks: List<Track>,
        start: Int,
    ) {
        if (tracks.isEmpty()) return
        _queue.value = tracks
        startAt(start.coerceIn(tracks.indices))
    }

    /** Play one track, then fill the queue with YouTube Music radio for that track. */
    fun playWithRadio(track: Track) {
        _queue.value = listOf(track)
        startAt(0)
        loadRadio(track)
    }

    fun playQueueIndex(i: Int) {
        if (i in _queue.value.indices) startAt(i)
    }

    fun enqueue(track: Track) {
        _queue.value = _queue.value + track
        if (_current.value == null) startAt(_queue.value.lastIndex)
    }

    fun playNext(track: Track) {
        val at = (_index.value + 1).coerceIn(0, _queue.value.size)
        _queue.value = _queue.value.toMutableList().apply { add(at, track) }
        if (_current.value == null) startAt(at)
    }

    fun removeFromQueue(i: Int) {
        val list = _queue.value
        if (i !in list.indices || i == _index.value) return
        _queue.value = list.toMutableList().apply { removeAt(i) }
        if (i < _index.value) _index.value = _index.value - 1
    }

    fun togglePlayPause() {
        if (_current.value == null) return
        engine.togglePause()
    }

    fun seekTo(ms: Long) = engine.seekTo(ms)

    fun next() {
        val list = _queue.value
        if (list.isEmpty()) return
        val target =
            when {
                _shuffle.value && list.size > 1 -> (list.indices - _index.value).random()
                _index.value + 1 < list.size -> _index.value + 1
                _repeat.value == RepeatMode.ALL -> 0
                else -> return
            }
        startAt(target)
    }

    fun previous() {
        // Like most players: restart the track if we're past 3 seconds, otherwise go back.
        if (engine.positionMs.value > 3000 || _index.value <= 0) {
            engine.seekTo(0)
        } else {
            startAt(_index.value - 1)
        }
    }

    fun toggleShuffle() {
        _shuffle.value = !_shuffle.value
    }

    fun cycleRepeat() {
        _repeat.value =
            when (_repeat.value) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
    }

    fun setVolume(percent: Int) {
        _volume.value = percent.coerceIn(0, 100)
        engine.setVolume(_volume.value)
        library.saveVolume(_volume.value)
    }

    fun toggleLike(track: Track) = library.toggleLike(track)

    fun shutdown() {
        engine.release()
    }

    // ---------------------------------------------------------------- internals

    private fun startAt(i: Int) {
        val track = _queue.value.getOrNull(i) ?: return
        _index.value = i
        _current.value = track
        _message.value = null
        _loading.value = true
        _lyrics.value = LyricsState.Loading

        playJob?.cancel()
        playJob =
            scope.launch {
                val resolved = withContext(Dispatchers.IO) { StreamResolver.resolve(track.id) }
                resolved
                    .onSuccess { stream ->
                        consecutiveFailures = 0
                        _loading.value = false
                        engine.play(stream.url, stream.userAgent)
                        library.addToHistory(track)
                    }.onFailure { error ->
                        _loading.value = false
                        _message.value = "Can't play \"${track.title}\": ${error.message ?: "unknown error"}"
                        handleFailureAndSkip()
                    }
            }
        loadLyrics(track)
    }

    private fun handleFailureAndSkip() {
        consecutiveFailures++
        // Skip to the next track, but never loop forever on a dead queue.
        if (consecutiveFailures < 3 && _index.value + 1 < _queue.value.size) next()
    }

    private fun onTrackEnded() {
        if (_repeat.value == RepeatMode.ONE) {
            startAt(_index.value)
        } else {
            next()
        }
    }

    private fun loadLyrics(track: Track) {
        lyricsJob?.cancel()
        lyricsJob =
            scope.launch {
                val result =
                    withContext(Dispatchers.IO) {
                        LrcLib.getLyrics(track.title, track.artist, track.durationSec, track.album)
                    }
                _lyrics.value =
                    result.getOrNull()?.takeIf { it.isNotBlank() }?.let { LyricsState.Found(parseLyrics(it)) }
                        ?: LyricsState.NotFound
            }
    }

    private fun loadRadio(seed: Track) {
        radioJob?.cancel()
        radioJob =
            scope.launch {
                val result =
                    withContext(Dispatchers.IO) {
                        YouTube.next(WatchEndpoint(videoId = seed.id, playlistId = "RDAMVM${seed.id}"))
                    }
                val related = result.getOrNull()?.items.orEmpty().map { it.toTrack() }
                if (related.isNotEmpty() && _queue.value.firstOrNull()?.id == seed.id) {
                    val existing = _queue.value
                    val known = existing.map { it.id }.toSet()
                    _queue.value = existing + related.filter { it.id !in known }
                }
            }
    }
}
