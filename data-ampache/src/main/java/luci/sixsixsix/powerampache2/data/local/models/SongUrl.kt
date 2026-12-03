package luci.sixsixsix.powerampache2.data.local.models

import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.domain.models.settings.StreamingQuality

data class SongUrl(
    val authToken: String,
    val serverUrl: String,
    val bitrate: Int = StreamingQuality.VERY_HIGH.bitrate
) {
    companion object {
        private const val KBPS_TO_BPS = 1000
        const val SONG_URL = "%s/json.server.php?action=stream&stats=0&auth=%s&type=song&id=%s%s"
        // the server does not transcode podcast episodes, bitrate would be ignored
        const val EPISODE_URL = "%s/json.server.php?action=stream&stats=0&auth=%s&type=podcast_episode&id=%s"
    }

    fun getUrl(mediaId: String) =
        String.format(SONG_URL, MainNetwork.buildServerUrl(serverUrl), authToken, mediaId,
            if (bitrate < StreamingQuality.VERY_HIGH.bitrate) {
                "&bitrate=${bitrate * KBPS_TO_BPS}"
            } else {
                ""
            }
        )

    fun getEpisodeUrl(episodeId: String) =
        String.format(EPISODE_URL, MainNetwork.buildServerUrl(serverUrl), authToken, episodeId)
}
