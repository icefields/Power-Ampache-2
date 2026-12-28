package luci.sixsixsix.powerampache2.domain.models

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.TimeZone

/**
 * The end of the session is kept in UTC. The expiry is right whatever the zone of the phone:
 * before the change the phone compared the hour of its own clock with the hour of UTC.
 */
class SessionTest {

    private fun session(expires: LocalDateTime) = Session(
        add = LocalDateTime.MIN, albums = 0, api = "6.6.1", artists = 0, auth = "token",
        catalogs = 1, clean = LocalDateTime.MIN, genres = 0, labels = 0, licenses = 0,
        liveStreams = 0, playlists = 0, playlistsSearches = 0, podcastEpisodes = 0, podcasts = 0,
        searches = 0, sessionExpire = expires, shares = 0, songs = 0, update = LocalDateTime.MIN,
        users = 1, videos = 0
    )

    /** the clock of the phone in the given zone, as a phone of that country would have it */
    private fun inZone(zone: String, check: () -> Unit) {
        val zoneOfTheMachine = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            check()
        } finally {
            TimeZone.setDefault(zoneOfTheMachine)
        }
    }

    @Test
    fun aTokenThatEndsInTwoHoursIsValidOnAPhoneEastOfUTC() = inZone("Asia/Taipei") {
        assertFalse(session(LocalDateTime.now(ZoneOffset.UTC).plusHours(2)).isTokenExpired())
    }

    @Test
    fun aTokenThatEndedAnHourAgoIsExpiredOnAPhoneWestOfUTC() = inZone("Pacific/Honolulu") {
        assertTrue(session(LocalDateTime.now(ZoneOffset.UTC).minusHours(1)).isTokenExpired())
    }

    @Test
    fun theAnswerDoesNotDependOnTheZoneOfThePhone() {
        for (zone in listOf("UTC", "Asia/Taipei", "America/Toronto", "Pacific/Honolulu")) {
            inZone(zone) {
                assertFalse(zone, session(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(30)).isTokenExpired())
                assertTrue(zone, session(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(30)).isTokenExpired())
            }
        }
    }

    @Test
    fun aSessionWithoutEndOfSessionIsExpired() {
        assertTrue(session(LocalDateTime.MIN).isTokenExpired())
    }
}
