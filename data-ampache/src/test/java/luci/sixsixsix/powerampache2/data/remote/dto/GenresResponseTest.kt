package luci.sixsixsix.powerampache2.data.remote.dto

import com.google.gson.Gson
import luci.sixsixsix.powerampache2.domain.errors.MusicException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class GenresResponseTest {
    private val gson = Gson()

    @Test
    fun theGenresOfAServerFiveOrNewerAreReadUnderGenre() {
        val response = gson.fromJson("""{"genre": [{"id": "1", "name": "Rock"}, {"id": "2", "name": "Jazz"}]}""", GenresResponse::class.java)
        assertEquals(listOf("Rock", "Jazz"), response.genreList().map { it.name })
    }

    @Test
    fun theGenresOfAnOldServerAreReadUnderTag() {
        val response = gson.fromJson("""{"tag": [{"id": "3", "name": "Metal"}]}""", GenresResponse::class.java)
        assertEquals(listOf("Metal"), response.genreList().map { it.name })
    }

    @Test
    fun aServerThatAnswersWithoutAListHasNoGenre() {
        assertTrue(GenresResponse(genres = null, tags = null).genreList().isEmpty())
        assertTrue(gson.fromJson("{}", GenresResponse::class.java).genreList().isEmpty())
        // an empty list is an empty list, not a missing one
        assertTrue(GenresResponse(genres = listOf(), tags = null).genreList().isEmpty())
    }

    @Test
    fun genreWinsOverTagWhenAServerSendsBoth() {
        val response = GenresResponse(
            genres = listOf(GenreDto(id = "1", name = "Rock")),
            tags = listOf(GenreDto(id = "9", name = "Old"))
        )
        assertEquals(listOf("Rock"), response.genreList().map { it.name })
    }

    @Test
    fun aRefusedAnswerIsReadAsAnErrorBeforeTheList() {
        val response = gson.fromJson(
            """{"error": {"errorAction": "genres", "errorCode": "4701", "errorMessage": "Invalid Login - session expired", "errorType": "account"}}""",
            GenresResponse::class.java
        )
        assertTrue(response.genreList().isEmpty())
        try {
            response.validated()
            fail("a refused answer must not pass")
        } catch (e: MusicException) {
            assertEquals("Invalid Login - session expired", e.musicError.errorMessage)
            assertEquals("4701", e.musicError.errorCode)
        }
    }

    @Test
    fun anAnswerWithoutErrorPasses() {
        val response = GenresResponse(genres = listOf(GenreDto(id = "1", name = "Rock")), tags = null)
        assertEquals(response, response.validated())
    }
}
