package luci.sixsixsix.powerampache2.data

import com.google.gson.Gson
import luci.sixsixsix.powerampache2.data.remote.dto.SongDto
import luci.sixsixsix.powerampache2.data.remote.dto.toSong
import org.junit.Assert.assertEquals
import org.junit.Test

class SongDtoTest {
    private fun parsedSizeOrNull(json: String): String? = runCatching {
        Gson().fromJson(json, SongDto::class.java).toSong().size.toString()
    }.getOrNull()

    @Test
    fun songSizeSupportsValuesBeyondIntRange() {
        assertEquals(
            "2147483648",
            parsedSizeOrNull("""{"id":"123","size":2147483648}""")
        )
    }

    @Test
    fun songSizeSupportsStringValuesBeyondIntRange() {
        assertEquals(
            "2147483648",
            parsedSizeOrNull("""{"id":"123","size":"2147483648"}""")
        )
    }
}
