/*
 * ArchiveTune for Windows - unofficial desktop port
 * GPL-3.0 License. Derived from ArchiveTune (c) Rukamori - github.com/rukamori/ArchiveTune
 */
package moe.rukamori.archivetune.desktop.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
private data class LibraryFile(
    val liked: List<Track> = emptyList(),
    val history: List<Track> = emptyList(),
    val volume: Int = 80,
)

/** Tiny JSON-file store in %APPDATA%\ArchiveTune (falls back to ~/.archivetune). */
class LibraryStore {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val file: File =
        (System.getenv("APPDATA")?.let { File(it, "ArchiveTune") } ?: File(System.getProperty("user.home"), ".archivetune"))
            .also { it.mkdirs() }
            .resolve("library.json")

    private val _liked = MutableStateFlow<List<Track>>(emptyList())
    private val _history = MutableStateFlow<List<Track>>(emptyList())
    val liked: StateFlow<List<Track>> = _liked
    val history: StateFlow<List<Track>> = _history
    var volume: Int = 80
        private set

    init {
        runCatching {
            if (file.isFile) {
                val data = json.decodeFromString<LibraryFile>(file.readText())
                _liked.value = data.liked
                _history.value = data.history
                volume = data.volume
            }
        }
    }

    fun isLiked(id: String): Boolean = _liked.value.any { it.id == id }

    fun toggleLike(track: Track) {
        _liked.value =
            if (isLiked(track.id)) _liked.value.filterNot { it.id == track.id } else listOf(track) + _liked.value
        save()
    }

    fun addToHistory(track: Track) {
        _history.value = (listOf(track) + _history.value.filterNot { it.id == track.id }).take(200)
        save()
    }

    fun saveVolume(value: Int) {
        volume = value
        save()
    }

    @Synchronized
    private fun save() {
        runCatching {
            file.writeText(json.encodeToString(LibraryFile(_liked.value, _history.value, volume)))
        }
    }
}
