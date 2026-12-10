package luci.sixsixsix.powerampache2.di

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.core.graphics.drawable.toBitmap
import coil3.BitmapImage
import coil3.Image
import coil3.ImageLoader
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import luci.sixsixsix.powerampache2.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * coil3 migration regression tests for the app-level image loader provider:
 * [AppModule.provideImageLoader] must build the injected [ImageLoader.Builder]
 * with the placeholder artwork as its fallback image. The fallback is
 * migration-sensitive: coil2 accepted a drawable resource id, coil3 requires
 * an [coil3.Image] built from the rasterized placeholder.
 */
class AppModuleImageLoaderTest {

    private val context = mockk<Context>(relaxed = true)
    private val builder = mockk<ImageLoader.Builder>()
    private val built = mockk<ImageLoader>()

    @Before
    fun setup() {
        // Drawable.toBitmap rasterizes through android graphics, which is not
        // available on the JVM: stub the androidx extension for these tests
        mockkStatic("androidx.core.graphics.drawable.DrawableKt")
        every { builder.build() } returns built
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun imageLoaderIsBuiltWithThePlaceholderFallback() {
        val drawable = mockk<Drawable>(relaxed = true) // toBitmap() default args read intrinsicWidth/intrinsicHeight on the mock
        val bitmap = mockk<Bitmap>()
        val fallbackSlot = slot<Image>()
        every { context.getDrawable(R.drawable.placeholder_album_transp) } returns drawable
        every { drawable.toBitmap() } returns bitmap
        every { builder.fallback(capture(fallbackSlot)) } returns builder

        val loader = AppModule.provideImageLoader(context, builder)

        assertEquals(built, loader)
        verify(exactly = 1) { builder.build() }
        // the fallback must be the rasterized placeholder as a shareable image
        assertEquals(bitmap, (fallbackSlot.captured as BitmapImage).bitmap)
    }

    @Test
    fun missingPlaceholderFallsBackToNoFallbackImage() {
        every { context.getDrawable(R.drawable.placeholder_album_transp) } returns null
        every { builder.fallback(any<Image>()) } returns builder

        val loader = AppModule.provideImageLoader(context, builder)

        assertEquals(built, loader)
        // a null drawable must not throw: the loader is built without a fallback
        verify { builder.fallback(null) }
    }
}
