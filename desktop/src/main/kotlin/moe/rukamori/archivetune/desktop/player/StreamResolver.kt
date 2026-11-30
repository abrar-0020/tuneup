/*
 * ArchiveTune for Windows - unofficial desktop port
 * GPL-3.0 License. Derived from ArchiveTune (c) Rukamori - github.com/rukamori/ArchiveTune
 */
package moe.rukamori.archivetune.desktop.player

import moe.rukamori.archivetune.innertube.NewPipeUtils
import moe.rukamori.archivetune.innertube.YouTube
import moe.rukamori.archivetune.innertube.models.YouTubeClient
import moe.rukamori.archivetune.innertube.models.response.PlayerResponse

data class ResolvedStream(
    val url: String,
    val userAgent: String,
    val mimeType: String,
    val bitrate: Int,
)

/**
 * Turns a YouTube video id into a direct audio URL using the same InnerTube + NewPipe signature
 * machinery as the Android app (see utils/YTPlayerUtils.kt there). Clients are tried in order until
 * one returns a playable audio format.
 */
object StreamResolver {
    private val clients: List<YouTubeClient> =
        listOf(
            YouTubeClient.ANDROID_VR_1_65_10,
            YouTubeClient.IOS,
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_REMIX,
        )

    suspend fun resolve(videoId: String): Result<ResolvedStream> {
        val signatureTimestamp = NewPipeUtils.getSignatureTimestamp(videoId).getOrNull()
        var lastFailure: Throwable? = null

        for (client in clients) {
            val response =
                YouTube
                    .player(
                        videoId = videoId,
                        client = client,
                        signatureTimestamp = signatureTimestamp,
                    ).onFailure { lastFailure = it }
                    .getOrNull() ?: continue

            if (response.playabilityStatus.status != "OK") {
                lastFailure = IllegalStateException(response.playabilityStatus.reason ?: response.playabilityStatus.status)
                continue
            }

            for (format in candidates(response)) {
                val url =
                    NewPipeUtils
                        .getStreamUrl(format, videoId, client)
                        .onFailure { lastFailure = it }
                        .getOrNull() ?: continue
                return Result.success(ResolvedStream(url, client.userAgent, format.mimeType, format.bitrate))
            }
        }
        return Result.failure(lastFailure ?: IllegalStateException("No playable audio stream found"))
    }

    /** Best audio first: direct URLs before ciphered ones, then highest bitrate. */
    private fun candidates(response: PlayerResponse): List<PlayerResponse.StreamingData.Format> =
        response.streamingData
            ?.adaptiveFormats
            .orEmpty()
            .filter { it.isAudio && it.bitrate > 0 }
            .filter { it.url != null || it.signatureCipher != null || it.cipher != null }
            .sortedWith(
                compareByDescending<PlayerResponse.StreamingData.Format> { it.url != null }
                    .thenByDescending { it.bitrate },
            )
}
