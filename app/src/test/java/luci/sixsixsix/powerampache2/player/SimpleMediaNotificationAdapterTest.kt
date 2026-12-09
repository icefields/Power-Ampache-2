package luci.sixsixsix.powerampache2.player

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerNotificationManager
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.request.ImageRequest
import coil3.target.Target
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * coil3 migration regression tests for the media notification artwork:
 * [SimpleMediaNotificationAdapter.getCurrentLargeIcon] must enqueue an
 * image request through the coil3 singleton for the track's artwork and
 * unwrap the loaded coil3 [coil3.Image] to its bitmap for the notification
 * callback. The unwrapping cast is the migration-sensitive part: coil2
 * delivered a BitmapDrawable, coil3 delivers an Image.
 */
@OptIn(UnstableApi::class)
class SimpleMediaNotificationAdapterTest {

    private val context = mockk<Context>(relaxed = true)
    private val pendingIntent = mockk<PendingIntent>(relaxed = true)
    private val loader = mockk<ImageLoader>(relaxed = true)
    private lateinit var adapter: SimpleMediaNotificationAdapter

    @Before
    fun setup() {
        mockkObject(SingletonImageLoader)
        every { SingletonImageLoader.get(any()) } returns loader
        adapter = SimpleMediaNotificationAdapter(context, pendingIntent)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun artworkRequestIsEnqueuedForTheTracksArtworkUri() {
        val artworkUri = mockk<Uri>()
        val player = playerWith(artworkUri)
        val callback = mockk<PlayerNotificationManager.BitmapCallback>(relaxed = true)

        adapter.getCurrentLargeIcon(player, callback)

        val requestSlot = slot<ImageRequest>()
        verify { loader.enqueue(capture(requestSlot)) }
        assertEquals(artworkUri, requestSlot.captured.data)
    }

    @Test
    fun loadedImageIsUnwrappedToTheBitmapForTheNotification() {
        val artworkUri = mockk<Uri>()
        val player = playerWith(artworkUri)
        val callback = mockk<PlayerNotificationManager.BitmapCallback>(relaxed = true)
        val bitmap = mockk<Bitmap>()

        val result = adapter.getCurrentLargeIcon(player, callback)

        assertNull("large icon is always delivered asynchronously", result)
        val requestSlot = slot<ImageRequest>()
        verify { loader.enqueue(capture(requestSlot)) }

        // coil3 delivers the loaded image to the request target: the adapter
        // must unwrap it and hand the raw bitmap to the notification callback
        (requestSlot.captured.target as Target).onSuccess(bitmap.asImage(shareable = true))

        verify(exactly = 1) { callback.onBitmap(bitmap) }
    }

    private fun playerWith(artworkUri: Uri?): Player {
        val player = mockk<Player>()
        every { player.mediaMetadata } returns MediaMetadata.Builder()
            .setArtworkUri(artworkUri)
            .build()
        return player
    }
}
