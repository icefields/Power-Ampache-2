package luci.sixsixsix.powerampache2.data.remote

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.utils.StreamAuth
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Renews the session token of Ampache links when the player opens them.
 *
 * [StreamAuth] explains why: a queued link can outlive the session it was built with.
 * The token and the server are read when the link is opened, so the link is renewed with
 * the session that is valid at that moment. Local files and links of other hosts never
 * reach the database.
 */
@OptIn(UnstableApi::class)
class StreamAuthResolver(private val musicDatabase: MusicDatabase) : ResolvingDataSource.Resolver {

    override fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
        val scheme = dataSpec.uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return dataSpec
        val url = dataSpec.uri.toString()
        if (!url.contains(API_SCRIPT) || !url.contains(AUTH_PARAMETER)) return dataSpec

        // runs on the loading thread of the player, like the API interceptor blocks for a request
        val songUrl = runBlocking { musicDatabase.dao.getSongUrlData().firstOrNull() }
        val serverHost = songUrl?.serverUrl?.let { MainNetwork.buildServerUrl(it).toHttpUrlOrNull()?.host }
        val renewed = StreamAuth.withCurrentToken(url, serverHost = serverHost, token = songUrl?.authToken)
        return if (renewed == url) dataSpec else dataSpec.withUri(Uri.parse(renewed))
    }

    private companion object {
        const val API_SCRIPT = "json.server.php"
        const val AUTH_PARAMETER = "auth="
    }
}
