package com.github.mytv.box

import android.app.Application
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.github.mytv.box.spider.AndroidLocalContentReader
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 直播台标写成本机路径时，图片加载器能把它画出来。 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34])
class LocalImageTest {
    @get:Rule val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val loader = ImageLoader.Builder(context).components {
        add(LocalImage.FromAddress)
        add(LocalImage.CacheKey)
        add(LocalImage.Factory(AndroidLocalContentReader(context)))
    }.build()

    private fun load(address: String) = runBlocking { loader.execute(ImageRequest.Builder(context).data(address).build()) }

    private fun png(name: String): String {
        val file = File(folder.root, name)
        file.outputStream().use { Bitmap.createBitmap(6, 4, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.absolutePath.replace('\\', '/').let { if (it.startsWith("/")) it else "/$it" }
    }

    @Test
    fun loadsFilesByPathWithAnyName() {
        for (name in listOf("CCTV1.png", "央视 一套.png", "CCTV5+ #1 100%.png")) {
            val path = png(name)
            for (address in listOf("file://$path", path)) {
                val result = load(address)
                assertTrue("$address: $result", result is SuccessResult)
                assertEquals(6, (result as SuccessResult).image.width)
            }
        }
    }

    @Test
    fun missingFileIsAnErrorNotACrash() {
        assertTrue(load("file:///storage/emulated/0/TV/none.png") is ErrorResult)
    }
}
