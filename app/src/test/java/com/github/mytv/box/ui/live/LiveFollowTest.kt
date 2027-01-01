package com.github.mytv.box.ui.live

import android.app.Application
import android.os.Looper
import androidx.lifecycle.ViewModelStore
import com.github.mytv.box.data.LiveChannelKey
import com.github.mytv.box.data.LiveRepository
import com.github.mytv.box.data.MediaHttp
import com.github.mytv.box.data.SourceRepository
import com.github.mytv.box.tvbox.Live
import com.github.mytv.box.tvbox.live.Catchup
import com.github.mytv.box.tvbox.live.EpgProgramme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** 直播页进全屏后换了台：返回时小窗接着放刚才看的，不回到进全屏之前的频道。 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class LiveFollowTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val stores = ViewModelStore()
    private lateinit var repo: LiveRepository
    private val lives = listOf(live("源一", "甲", 5), live("源二", "乙", 3))

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        val http = OkHttpClient()
        repo = LiveRepository(context, MediaHttp(http, SourceRepository(context, http, scope, { true })))
        await { repo.markWatched(LiveChannelKey("源一", "甲组", "甲1")) }
    }

    @After
    fun tearDown() {
        stores.clear()
        scope.cancel()
    }

    @Test
    fun smallWindowFollowsFullscreen() {
        val page = page()
        val full = fullscreen("甲组", "甲3")
        waitFor("小窗跟到全屏打开的频道") { page.playingName == "甲3" }
        full.step(1, reverse = false, crossGroup = true)
        waitFor("小窗跟到全屏里换的频道") { page.playingName == "甲4" }
        page.setCovered(false)
        idle()
        assertEquals("甲4", page.playingName)
        assertEquals("分组栏停在原来那组", "甲组", page.ui.value.groups[page.ui.value.groupIndex].name)
    }

    /** 进全屏的动画里直播页还在屏幕上，这时跟着换会两边同时连一个台。 */
    @Test
    fun staysWhileStillOnScreen() {
        val page = page()
        page.setCovered(false)
        fullscreen("甲组", "甲3")
        waitFor("全屏页记下了频道") { lastChannel() == "甲3" }
        idle()
        assertEquals("甲1", page.playingName)
        page.setCovered(true)
        waitFor("盖住之后才跟") { page.playingName == "甲3" }
    }

    @Test
    fun followsToAnotherSource() {
        val page = page()
        val full = fullscreen("甲组", "甲2")
        waitFor("小窗先跟到甲2") { page.playingName == "甲2" }
        full.selectLive(1)
        waitFor("全屏页换到源二") { full.playingName == "乙1" }
        full.step(1, reverse = false, crossGroup = true)
        waitFor("小窗也换到源二，放刚才看的") { page.ui.value.live?.name == "源二" && page.playingName == "乙2" }
        idle()
        assertEquals("跟着换的小窗不能改写上次频道", "乙2", lastChannel())
    }

    /** 小窗里回看别的频道不算「上次频道」：切去别的页面再回来，还是接着回看。 */
    @Test
    fun keepsCatchupWhenNothingChanged() {
        val page = page()
        val channel = page.ui.value.groups.first { it.name == "甲组" }.channels[4]
        val now = System.currentTimeMillis()
        assertTrue(page.catchup(channel, "甲组", EpgProgramme(now - 7_200_000, now - 3_600_000, "昨天的节目", channel = channel.name)))
        page.setCovered(true)
        idle()
        await { repo.toggleFavourite(LiveChannelKey("源一", "甲组", "甲2")) }
        waitFor("收藏写进去了") { page.ui.value.favourites.isNotEmpty() }
        assertEquals("甲5", page.playingName)
        assertNotNull(page.ui.value.playing?.catchup)
    }

    private val LiveViewModel.playingName get() = ui.value.playing?.channel?.name

    private fun lastChannel() = await { repo.lastChannel.first()?.channel }

    /** 不能在主线程上 runBlocking：存储里排在前面的写入可能正等着主线程，会互相等死。 */
    private fun <T> await(block: suspend () -> T): T {
        val result = scope.async { block() }
        waitFor("存储读写完成") { result.isCompleted }
        return result.getCompleted()
    }

    private fun page(): LiveViewModel {
        val vm = LiveViewModel(repo, flowOf(lives to emptyList()))
        stores.put("page", vm)
        waitFor("直播页接上次的频道") { vm.playingName == "甲1" }
        vm.setCovered(true)
        return vm
    }

    private fun fullscreen(group: String, channel: String): LiveViewModel {
        val vm = LiveViewModel(repo, flowOf(lives to emptyList()), LiveChannelKey("", group, channel), 0)
        stores.put("full", vm)
        waitFor("全屏页放 $channel") { vm.playingName == channel }
        return vm
    }

    private fun live(name: String, prefix: String, count: Int): Live {
        val channels = (1..count).joinToString(",") { """{"name":"$prefix$it","urls":["http://127.0.0.1:1/$prefix$it.m3u8"]}""" }
        return Live(
            name = name, epg = "", groups = Json.parseToJsonElement("""[{"group":"${prefix}组","channels":[$channels]}]"""),
            catchup = Catchup(type = "append", source = "?playseek=\${(b)yyyyMMddHHmmss}-\${(e)yyyyMMddHHmmss}"),
        )
    }

    private fun idle() = repeat(20) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20)); Thread.sleep(5) }

    private fun waitFor(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!done()) {
            assertTrue("等不到：$what", System.currentTimeMillis() < end)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
            Thread.sleep(5)
        }
    }
}
