package luci.sixsixsix.powerampache2.data.utils

import java.net.URI

/**
 * Renews the session token of the links the player opens.
 *
 * A stream link carries the session token of the moment it was built (`auth=`), and the
 * queue keeps its links while the app is away. When the session expired in the meantime
 * the app logs in again, but the links in the queue still name the old token and the
 * server answers 401 for each of them. This replaces the token of such a link with the
 * one that is valid now.
 *
 * Only an http(s) link of the Ampache api on the current server that already carries an
 * `auth` parameter is renewed. Every other link is returned as it is.
 */
object StreamAuth {
    private const val API_SCRIPT = "json.server.php"
    private const val AUTH_PARAMETER = "auth="

    fun withCurrentToken(url: String, serverHost: String?, token: String?): String {
        // the token is written into the query as it is: anything that could break it is refused
        if (token.isNullOrBlank() || serverHost.isNullOrBlank()) return url
        if (token.any { it == '&' || it == '=' || it == '#' || it == '?' || it.isWhitespace() }) return url

        val uri = try {
            URI(url)
        } catch (e: Exception) {
            return url
        }
        val scheme = uri.scheme?.lowercase() ?: return url
        if (scheme != "http" && scheme != "https") return url
        val host = uri.host?.lowercase() ?: return url
        if (host != serverHost.lowercase()) return url
        val path = uri.rawPath ?: return url
        if (!path.contains(API_SCRIPT)) return url
        val query = uri.rawQuery ?: return url

        val valueStart = authValueStart(query) ?: return url
        val valueEnd = query.indexOf('&', valueStart).let { if (it < 0) query.length else it }
        if (query.substring(valueStart, valueEnd) == token) return url

        val renewedQuery = query.substring(0, valueStart) + token + query.substring(valueEnd)
        val queryOffset = url.lastIndexOf(query)
        return url.substring(0, queryOffset) + renewedQuery + url.substring(queryOffset + query.length)
    }

    /** start of the value of the `auth` parameter, null when the query has none */
    private fun authValueStart(query: String): Int? {
        var from = 0
        while (true) {
            val at = query.indexOf(AUTH_PARAMETER, from)
            if (at < 0) return null
            // a parameter of its own, not the tail of another name such as "xauth="
            if (at == 0 || query[at - 1] == '&') return at + AUTH_PARAMETER.length
            from = at + 1
        }
    }
}
