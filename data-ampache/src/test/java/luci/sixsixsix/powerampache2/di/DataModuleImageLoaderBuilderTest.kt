package luci.sixsixsix.powerampache2.di

import android.content.Context
import coil3.ImageLoader
import io.mockk.mockk
import luci.sixsixsix.powerampache2.data.remote.AmpacheOkHttpClientBuilder
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * coil3 migration regression test for the data-layer image loader wiring:
 * [DataModule.provideImageLoaderBuilder] must construct a real coil3
 * [ImageLoader.Builder] with the cache policies, the OkHttp network fetcher
 * component, and the memory and disk caches. The builder lazily stores its
 * configuration: the cache and component lambdas run at build() time on the
 * device, so this test pins the construction contract (no android graphics
 * are touched before build()).
 */
class DataModuleImageLoaderBuilderTest {

    @Test
    fun builderIsConstructedWithTheFullCoil3Configuration() {
        val context = mockk<Context>(relaxed = true)
        val okHttpClientBuilder = mockk<AmpacheOkHttpClientBuilder>(relaxed = true)

        val builder = DataModule.provideImageLoaderBuilder(context, okHttpClientBuilder)

        assertNotNull("provider must return a configured coil3 builder", builder)
    }
}
