package luci.sixsixsix.powerampache2.data.mapping

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

/**
 * The dates of the server are kept in UTC: the same instant gives the same value whatever the
 * zone of the server that wrote the date and the zone of the phone that reads it.
 */
class AmpacheDateMapperTest {

    private val mapper = AmpacheDateMapper()
    private val sevenPastEvening = LocalDateTime.of(2022, 2, 25, 19, 5)

    @Test
    fun aDateWrittenInUTCGivesItsWallClock() {
        assertEquals(sevenPastEvening, mapper("2022-02-25T19:05:00+00:00"))
    }

    @Test
    fun aDateEndingWithTheLetterZIsADateInUTC() {
        assertEquals(sevenPastEvening, mapper("2022-02-25T19:05:00Z"))
    }

    @Test
    fun aDateWrittenEastOfUTCGivesTheSameInstantInUTC() {
        // 03:05 in Taipei is 19:05 in UTC the day before
        assertEquals(sevenPastEvening, mapper("2022-02-26T03:05:00+08:00"))
    }

    @Test
    fun aDateWrittenWestOfUTCGivesTheSameInstantInUTC() {
        // 14:05 in New York is 19:05 in UTC
        assertEquals(sevenPastEvening, mapper("2022-02-25T14:05:00-05:00"))
    }

    @Test
    fun twoServersInDifferentZonesWritingTheSameInstantGiveTheSameValue() {
        val taipei = mapper("2022-02-26T03:05:00+08:00")
        val newYork = mapper("2022-02-25T14:05:00-05:00")
        assertEquals(taipei, newYork)
    }

    @Test
    fun aDateWithFractionsOfASecondKeepsThem() {
        // the fractions are kept: they never change the instant of a date of the server
        assertEquals(LocalDateTime.of(2022, 2, 25, 19, 5, 0, 123_000_000), mapper("2022-02-25T19:05:00.123+00:00"))
    }

    @Test
    fun aDateWithoutOffsetGivesTheSmallestDate() {
        // the parser refuses it before and after the change: the token is then taken as expired
        assertEquals(LocalDateTime.MIN, mapper("2022-02-25 19:05:00"))
        assertEquals(LocalDateTime.MIN, mapper(""))
    }

    @Test
    fun aDateSurvivesItsRoundTripThroughTheDatabase() {
        assertEquals(sevenPastEvening, mapper.toDate(mapper.toDateString(sevenPastEvening)))
        assertNull(mapper.toDate(null))
        assertNull(mapper.toDateString(null))
    }
}
