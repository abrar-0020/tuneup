/*
 * ArchiveTune for Windows - unofficial desktop port
 * GPL-3.0 License. Derived from ArchiveTune (c) Rukamori - github.com/rukamori/ArchiveTune
 */
package moe.rukamori.archivetune.desktop.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter

/**
 * Audio output built on VLC (via vlcj). VLC decodes everything YouTube serves (Opus/WebM, AAC/M4A),
 * which the JDK cannot. Requires a 64-bit VLC 3.x installation matching the 64-bit JVM.
 *
 * IMPORTANT: vlcj callbacks run on a native thread. Never call back into the player from inside
 * them; [onFinished]/[onError] must hop to another thread (PlayerController does this).
 */
class AudioEngine {
    private var factory: MediaPlayerFactory? = null
    private var player: MediaPlayer? = null

    val isAvailable: Boolean

    private val _isPlaying = MutableStateFlow(false)
    private val _positionMs = MutableStateFlow(0L)
    private val _lengthMs = MutableStateFlow(0L)
    val isPlaying: StateFlow<Boolean> = _isPlaying
    val positionMs: StateFlow<Long> = _positionMs
    val lengthMs: StateFlow<Long> = _lengthMs

    var onFinished: (() -> Unit)? = null
    var onError: (() -> Unit)? = null

    init {
        isAvailable =
            runCatching {
                val found = NativeDiscovery().discover()
                if (!found) {
                    false
                } else {
                    val f = MediaPlayerFactory("--no-video", "--quiet")
                    val p = f.mediaPlayers().newMediaPlayer()
                    p.events().addMediaPlayerEventListener(
                        object : MediaPlayerEventAdapter() {
                            override fun playing(mediaPlayer: MediaPlayer) {
                                _isPlaying.value = true
                            }

                            override fun paused(mediaPlayer: MediaPlayer) {
                                _isPlaying.value = false
                            }

                            override fun stopped(mediaPlayer: MediaPlayer) {
                                _isPlaying.value = false
                            }

                            override fun finished(mediaPlayer: MediaPlayer) {
                                _isPlaying.value = false
                                onFinished?.invoke()
                            }

                            override fun error(mediaPlayer: MediaPlayer) {
                                _isPlaying.value = false
                                onError?.invoke()
                            }

                            override fun timeChanged(
                                mediaPlayer: MediaPlayer,
                                newTime: Long,
                            ) {
                                _positionMs.value = newTime
                            }

                            override fun lengthChanged(
                                mediaPlayer: MediaPlayer,
                                newLength: Long,
                            ) {
                                _lengthMs.value = newLength
                            }
                        },
                    )
                    factory = f
                    player = p
                    true
                }
            }.getOrDefault(false)
    }

    fun play(
        url: String,
        userAgent: String,
    ) {
        _positionMs.value = 0L
        _lengthMs.value = 0L
        player?.media()?.play(url, ":http-user-agent=$userAgent", ":http-referrer=https://music.youtube.com/")
    }

    fun togglePause() {
        player?.controls()?.pause()
    }

    fun pause() {
        player?.controls()?.setPause(true)
    }

    fun resume() {
        player?.controls()?.setPause(false)
    }

    fun stop() {
        player?.controls()?.stop()
    }

    fun seekTo(ms: Long) {
        player?.controls()?.setTime(ms)
        _positionMs.value = ms
    }

    /** [percent] in 0..100. */
    fun setVolume(percent: Int) {
        player?.audio()?.setVolume(percent.coerceIn(0, 100))
    }

    fun release() {
        runCatching { player?.release() }
        runCatching { factory?.release() }
        player = null
        factory = null
    }
}
