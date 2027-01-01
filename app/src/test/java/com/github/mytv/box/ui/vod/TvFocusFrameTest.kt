package com.github.mytv.box.ui.vod

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import com.github.mytv.box.tvbox.Episode
import com.github.mytv.box.ui.live.EpgDateRow
import com.github.mytv.box.ui.player.ActionRow
import com.github.mytv.box.ui.player.AutoNextCard
import com.github.mytv.box.ui.player.EpisodesContent
import com.github.mytv.box.ui.player.StepperRow
import com.github.mytv.box.ui.player.TextButtonChip
import com.github.mytv.box.ui.player.TextButtonIcon
import com.github.mytv.box.ui.player.TrackRow
import com.github.mytv.box.ui.theme.LocalIsTv
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 电视上每个能拿焦点的控件，拿到焦点时都要画出白色描边：只有 Material 自带的那层淡底色，在电视前看起来就是焦点丢了。
 * 真的画出来再数像素：逐个控件要焦点，看它的左边缘上有没有一道白边。
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w960dp-h540dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TvFocusFrameTest {
    @get:Rule
    val compose = createComposeRule()

    /** 先证明这个量法分得出来：没挂 [tvFocus] 的按钮拿到焦点时没有白边。 */
    @Test
    fun plainMaterialButtonHasNoFrame() = assertEquals(listOf(false), framesOnFocus { TextButton({}) { Text("重试") } })

    @Test
    fun episodesPanel() = assertAllFramed {
        EpisodesContent(
            lines = emptyList(), lineFlag = "", episodes = List(3) { Episode("${it + 1}", "u$it") }, current = 1, onEpisode = {}, onLine = {},
            skipInfo = "还没有设置", autoSkip = true, onAutoSkip = {}, autoNext = true, onAutoNext = {},
            onSetOpening = {}, onSetEnding = {}, onClearSkips = null,
        )
    }

    @Test
    fun playerPanelRows() = assertAllFramed {
        StepperRow("字幕偏移", "0.5 秒", {}, {})
        ActionRow("换源", "在其他站点找", Icons.Rounded.Refresh) {}
        TrackRow("国语", "AAC 2.0", selected = true) {}
        TrackRow("粤语", "AAC 2.0", selected = false) {}
        TextButtonChip("清除") {}
        TextButtonIcon("换一个", Icons.Rounded.Refresh) {}
    }

    @Test
    fun nextEpisodeCard() = assertAllFramed { AutoNextCard("第 3 集", 8, {}, {}) }

    @Test
    fun epgDates() {
        val today = LocalDate.of(2027, 1, 1)
        assertAllFramed { EpgDateRow(List(4) { today.plusDays(it.toLong()) }, today, today, {}) }
    }

    /** 下拉菜单项和页签用的收进去一圈的描边。 */
    @Test
    fun menuItemFrame() = assertAllFramed { TextButton({}, Modifier.menuFocus()) { Text("刷新详情") } }

    private fun assertAllFramed(content: @Composable ColumnScope.() -> Unit) {
        val framed = framesOnFocus(content)
        assertTrue("没有可点的控件", framed.isNotEmpty())
        assertTrue("第几个控件拿到焦点时有白边：$framed", framed.all { it })
    }

    private fun framesOnFocus(content: @Composable ColumnScope.() -> Unit): List<Boolean> {
        lateinit var input: InputModeManager
        compose.setContent {
            input = LocalInputModeManager.current
            MaterialTheme(darkColorScheme()) {
                CompositionLocalProvider(LocalIsTv provides true) {
                    Column(
                        Modifier.fillMaxSize().background(Color.Black).padding(40.dp).width(420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp), content = content,
                    )
                }
            }
        }
        compose.runOnIdle { input.requestInputMode(InputMode.Keyboard) }
        val controls = compose.onAllNodes(hasClickAction())
        return List(controls.fetchSemanticsNodes().size) { i ->
            controls[i].requestFocus()
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(1_000)
            compose.waitForIdle()
            hasWhiteEdge()
        }
    }

    /** 沿焦点控件的半高处，从左边缘外 6 px 扫到里面 10 px（这里 1 dp = 1 px），有连着两个像素是白的就算有描边。 */
    private fun hasWhiteEdge(): Boolean {
        val box = compose.onNode(isFocused()).fetchSemanticsNode().boundsInRoot
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        val y = box.center.y.toInt()
        val from = (box.left.toInt() - 6).coerceAtLeast(0)
        return (from until box.left.toInt() + 10).zipWithNext().any { (a, b) -> pixels[a, y].isWhite() && pixels[b, y].isWhite() }
    }

    private fun Color.isWhite() = red > .9f && green > .9f && blue > .9f
}
