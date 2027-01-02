package com.github.mytv.box.tvbox.live

import com.github.mytv.box.tvbox.Live
import com.github.mytv.box.tvbox.LocalFiles
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** m3u / txt 里的台标写成本机文件、相对路径时，换成哪个地址。 */
class ChannelLogosTest {
    @get:Rule val folder = TemporaryFolder()

    @Before fun setUp() { LocalFiles.sharedRoot = "/storage/emulated/0" }

    @After fun tearDown() { LocalFiles.sharedRoot = null }

    private val local = "file:///storage/emulated/0/TV/live.m3u"
    private val remote = "https://host/list/live.m3u"

    private fun logo(value: String, base: String, template: String? = null): String? {
        val text = "#EXTM3U\n#EXTINF:-1 tvg-id=\"CCTV1\" tvg-logo=\"$value\" group-title=\"央视\",CCTV1\nhttp://a/1.m3u8"
        return LivePlaylistParser.parse(text, Live(name = "源", logo = template), base).channels.single().logo
    }

    private fun path(value: String, base: String = local, template: String? = null) =
        LocalFiles.pathOf(logo(value, base, template)!!)!!.replace('\\', '/')

    @Test
    fun deviceFilesAreKeptWhereverTheListComesFrom() {
        for (base in listOf(local, remote)) {
            assertEquals("/storage/emulated/0/TV/logo/CCTV1.png", path("/storage/emulated/0/TV/logo/CCTV1.png", base))
            assertEquals("/sdcard/TV/CCTV1.png", path("/sdcard/TV/CCTV1.png", base))
            assertEquals("/storage/1A2B-3C4D/logo/CCTV1.png", path("/storage/1A2B-3C4D/logo/CCTV1.png", base))
            assertEquals("/storage/emulated/0/TV/央视 一套.png", path("file:///storage/emulated/0/TV/央视 一套.png", base))
            assertEquals("/storage/emulated/0/TV/CCTV1.png", path("clan://localhost/TV/CCTV1.png", base))
        }
    }

    @Test
    fun specialCharactersInFileNamesSurvive() {
        assertEquals("/sdcard/logo/CCTV5+ #1 100%.png", path("/sdcard/logo/CCTV5+ #1 100%.png"))
    }

    @Test
    fun rootPathFollowsWhereTheListIs() {
        assertEquals("/storage/emulated/0/logo/1.png", path("/logo/1.png", local))
        assertEquals("https://host/logo/1.png", logo("/logo/1.png", remote))
        // 网站上也有叫 /storage、/data 的目录
        assertEquals("https://host/storage/logos/1.png", logo("/storage/logos/1.png", remote))
        assertEquals("https://host/data/logo/1.png", logo("/data/logo/1.png", remote))
        assertEquals("https://cdn/1.png", logo("//cdn/1.png", local))
    }

    @Test
    fun relativePathStartsAtTheList() {
        for (value in listOf("logo/CCTV1.png", "./logo/CCTV1.png", "logo\\CCTV1.png")) {
            assertEquals("/storage/emulated/0/TV/logo/CCTV1.png", path(value))
            assertEquals("https://host/list/logo/CCTV1.png", logo(value, remote))
        }
        assertEquals("/storage/emulated/0/logo/CCTV1.png", path("../logo/CCTV1.png"))
        assertEquals("cctv1", logo("cctv1", local))
        assertEquals("D:/logo/1.png", logo("D:/logo/1.png", local))
        assertNull(ChannelLogos.relative("", "logo/CCTV1.png"))
    }

    @Test
    fun sourceTemplateOnlyFillsInForChannelsWithoutAnAddress() {
        val template = "https://logo/{logo}?n={name}"
        assertEquals("/sdcard/CCTV1.png", path("/sdcard/CCTV1.png", remote, template))
        assertEquals("http://own/1.png", logo("http://own/1.png", remote, template))
        assertEquals("https://logo/cctv1.png?n=CCTV1", logo("cctv1.png", local, template))
    }

    @Test
    fun listReadFromDiskResolvesItsOwnLogos() = runBlocking {
        LocalFiles.sharedRoot = null
        val list = folder.newFile("live.m3u")
        list.writeText("#EXTM3U\n#EXTINF:-1 tvg-logo=\"logo/CCTV1.png\",CCTV1\nhttp://a/1.m3u8")
        val address = "file://" + list.absolutePath.replace('\\', '/').let { if (it.startsWith("/")) it else "/$it" }
        val logo = LiveLoader(OkHttpClient()).load(Live(name = "源", url = address)).channels.single().logo!!
        assertEquals(java.io.File(folder.root, "logo/CCTV1.png").absoluteFile, LocalFiles.fileOf(logo).absoluteFile)
    }

    @Test
    fun pickedDocumentUsesTheBaseTheReaderGives() = runBlocking {
        val reader = object : LiveContentReader {
            override fun read(address: String) = "#EXTM3U\n#EXTINF:-1 tvg-logo=\"logo/1.png\",台\nhttp://a/1.m3u8".toByteArray()
            override fun baseOf(address: String) = local
        }
        val logo = LiveLoader(OkHttpClient(), reader).load(Live(name = "源", url = "content://docs/document/1")).channels.single().logo!!
        assertEquals("/storage/emulated/0/TV/logo/1.png", LocalFiles.pathOf(logo)!!.replace('\\', '/'))
    }
}
