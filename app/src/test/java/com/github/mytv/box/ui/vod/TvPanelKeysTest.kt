package com.github.mytv.box.ui.vod

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import com.github.mytv.box.data.TvNavLayout
import com.github.mytv.box.ui.TvNavigationRail
import com.github.mytv.box.ui.components.backKeyToHandler
import com.github.mytv.box.ui.library.common.LibTextField
import com.github.mytv.box.ui.navigation.LibraryRoute
import com.github.mytv.box.ui.navigation.MineRoute
import com.github.mytv.box.ui.player.ActionRow
import com.github.mytv.box.ui.player.AutoChangeOverlay
import com.github.mytv.box.ui.player.AutoChangePrompt
import com.github.mytv.box.ui.player.MediaInfoContent
import com.github.mytv.box.ui.player.SidePanel
import com.github.mytv.box.ui.theme.LocalIsTv
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 电视播放页的面板和表单：方向键走到头不丢焦点，输入框走得出来，返回一下就关。 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w960dp-h540dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TvPanelKeysTest {
    @get:Rule
    val compose = createComposeRule()

    private var open by mutableStateOf(true)

    /**
     * 「我的」：第一张卡片按「上」要到右上角的齿轮，原来斜着跳到了侧栏的「首页」上。
     * 进侧栏只按「左」，停在当前页的图标上，原来是几何上最近的那个（设计稿：焦点停在当前页面对应的项上）。
     */
    @Test
    fun onlyLeftEntersTheRail() {
        lateinit var input: InputModeManager
        compose.setContent {
            input = LocalInputModeManager.current
            CompositionLocalProvider(LocalIsTv provides true) {
                Row(Modifier.fillMaxSize()) {
                    TvNavigationRail(TvNavLayout.defaults(), MineRoute, hasUpdate = false, onClick = {}, onLongClick = {})
                    Box(Modifier.weight(1f).fillMaxHeight().keepVerticalFocusInside()) {
                        Box(Modifier.align(Alignment.TopEnd).size(48.dp).testTag("设置").focusable())
                        Box(Modifier.padding(top = 70.dp).size(300.dp, 80.dp).testTag("片源").focusable())
                    }
                }
            }
        }
        compose.runOnIdle { input.requestInputMode(InputMode.Keyboard) }
        fun node(name: String) = compose.onNode(hasTestTag(name) or hasContentDescription(name))
        fun press(from: String, key: Key, to: String) {
            node(from).requestFocus()
            node(from).performKeyInput { pressKey(key) }
            node(to).assertIsFocused()
        }
        press("片源", Key.DirectionUp, "设置")
        press("设置", Key.DirectionUp, "设置")
        press("片源", Key.DirectionDown, "片源")
        press("片源", Key.DirectionLeft, "我的")
        press("我的", Key.DirectionUp, "媒体库")
        press("直播", Key.DirectionRight, "片源")
    }

    /** 页签下面只有居中的一个按钮（「添加服务器」「重试」）：按「左」直接到侧栏，原来先斜着跳到上面的页签。 */
    @Test
    fun leftSkipsTheRowAbove() {
        show {
            Row(Modifier.fillMaxSize()) {
                TvNavigationRail(TvNavLayout.defaults(), LibraryRoute, hasUpdate = false, onClick = {}, onLongClick = {})
                Box(Modifier.weight(1f).fillMaxHeight().keepVerticalFocusInside()) {
                    Column(Modifier.fillMaxSize().focusGroup()) {
                        Row(Modifier.skipLeftFromBelow()) {
                            TextButton({}) { Text("页签一") }
                            TextButton({}) { Text("页签二") }
                        }
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { TextButton({}) { Text("添加") } }
                    }
                }
            }
        }
        compose.onNodeWithText("添加").requestFocus()
        press(Key.DirectionLeft)
        compose.onNode(isFocused()).assert(hasAnyDescendant(hasContentDescription("媒体库")) or hasContentDescription("媒体库"))
        // 页签之间左右走、上下进出照旧
        compose.onNodeWithText("添加").requestFocus()
        press(Key.DirectionUp)
        compose.onNode(isFocused()).assert(hasText("页签二"))
        press(Key.DirectionLeft)
        compose.onNode(isFocused()).assert(hasText("页签一"))
        press(Key.DirectionLeft)
        compose.onNode(isFocused()).assert(hasAnyDescendant(hasContentDescription("媒体库")) or hasContentDescription("媒体库"))
        press(Key.DirectionRight)
        compose.onNode(isFocused()).assert(hasText("页签一"))
        press(Key.DirectionDown)
        compose.onNode(isFocused()).assert(hasText("添加"))
    }

    /** 表单底下那排按钮：按「下」进来停在「连接」，不停在正中间的「取消」；上面冒出一行错误，按钮跟着滚，不被屏幕底边切掉。 */
    @Test
    fun formButtonsStartAtPrimaryAndStayInView() {
        var error by mutableStateOf<String?>(null)
        show {
            val primary = remember { FocusRequester() }
            Column(Modifier.fillMaxWidth().height(300.dp).verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().height(250.dp).testTag("目录").focusable())
                error?.let { Text(it, Modifier.height(40.dp)) }
                Row(Modifier.stayInView(error).enterAt(primary)) {
                    TextButton({}) { Text("测试连接") }
                    Spacer(Modifier.weight(1f))
                    TextButton({}) { Text("取消") }
                    Spacer(Modifier.weight(1f))
                    TextButton({ error = "连不上" }, Modifier.focusRequester(primary)) { Text("连接") }
                }
            }
        }
        compose.onNodeWithTag("目录").requestFocus()
        press(Key.DirectionDown)
        compose.onNode(isFocused()).assert(hasText("连接"))
        press(Key.DirectionLeft)
        compose.onNode(isFocused()).assert(hasText("取消"))
        press(Key.DirectionRight)
        press(Key.DirectionCenter)
        compose.onNodeWithText("连不上").assertExists()
        val button = compose.onNode(isFocused()).assert(hasText("连接")).fetchSemanticsNode()
        assertEquals(button.size.height.toFloat(), button.boundsInRoot.height, 1f)
    }

    /** 播放页：底下是功能行，面板盖在上面。走到最后一项再按「下」，原来焦点跑到被面板挡住的按钮上。 */
    @Test
    fun panelKeepsFocusAtTheEnd() {
        player()
        compose.onNodeWithText("重播").requestFocus()
        for (key in listOf(Key.DirectionDown, Key.DirectionDown, Key.DirectionRight, Key.DirectionLeft)) {
            press(key)
            compose.onNode(isFocused()).assert(hasText("定时关闭"))
        }
        press(Key.DirectionUp)
        press(Key.DirectionUp)
        compose.onNode(isFocused()).assert(hasText("重播"))
    }

    /** 拦的只是方向键：面板关掉后，焦点照样交回画面。 */
    @Test
    fun backClosesPanelAtOnceAndReturnsFocus() {
        player()
        compose.onNodeWithText("定时关闭").requestFocus()
        press(Key.Back)
        assertEquals(false, open)
        compose.onNodeWithTag("page").assertIsFocused()
    }

    @Test
    fun textFieldLetsUpAndDownThrough() {
        show {
            Column {
                TextButton({}) { Text("上面") }
                LibTextField("", {}, Modifier.testTag("field"))
                TextButton({}) { Text("下面") }
            }
        }
        compose.onNodeWithText("上面").requestFocus()
        press(Key.DirectionDown)
        compose.onNodeWithTag("field").assertIsFocused()
        press(Key.DirectionDown)
        compose.onNode(isFocused()).assert(hasText("下面"))
        press(Key.DirectionUp)
        press(Key.DirectionUp)
        compose.onNode(isFocused()).assert(hasText("上面"))
    }

    /** 走进已经有字的输入框，接着往后打；原来光标在最前面，打的字插到「https://」前面去了。 */
    @Test
    fun textFieldStartsAtTheEnd() {
        var url by mutableStateOf("https://")
        show {
            Column {
                TextButton({}) { Text("上面") }
                LibTextField(url, { url = it }, Modifier.testTag("field"), singleLine = true)
            }
        }
        compose.onNodeWithText("上面").requestFocus()
        press(Key.DirectionDown)
        press(Key.A)
        assertEquals("https://a", url)
    }

    /** 换源提示：面板开着时不抢焦点，面板关掉后落在「立即换」，方向键只在三个按钮之间走。 */
    @Test
    fun autoChangePromptWaitsForPanelAndKeepsFocus() {
        show {
            BackHandler(open) { open = false }
            Box(Modifier.fillMaxSize()) {
                AutoChangeOverlay(
                    AutoChangePrompt("这条线路播不了", "", "本站「线路二」线路", auto = true, secondsLeft = 3, nextLine = "线路二"),
                    {}, {}, {}, Modifier.align(Alignment.Center), takeFocus = !open,
                )
                TextButton({}, Modifier.align(Alignment.BottomStart)) { Text("选集") }
                if (open) SidePanel("更多", "", { open = false }, Modifier.align(Alignment.CenterEnd)) { ActionRow("重播", "从头开始", Icons.Rounded.Refresh) {} }
            }
        }
        compose.onNode(isFocused()).assert(hasText("重播"))
        compose.runOnIdle { open = false }
        compose.waitForIdle()
        compose.onNode(isFocused()).assert(hasText("立即换"))
        press(Key.DirectionDown)
        compose.onNode(isFocused()).assert(hasText("立即换"))
        press(Key.DirectionLeft)
        compose.onNode(isFocused()).assert(hasText("重试本线路"))
    }

    /** 「播放信息」没有能点的东西，焦点也得进面板，不能留在背后的按钮上。 */
    @Test
    fun mediaInfoTakesFocus() {
        val video = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264).setWidth(1280).setHeight(720).build()
        val audio = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AAC).setChannelCount(2).build()
        show {
            Box(Modifier.fillMaxSize()) {
                TextButton({}, Modifier.align(Alignment.BottomEnd)) { Text("信息") }
                SidePanel("播放信息", "", {}, Modifier.align(Alignment.CenterEnd)) { MediaInfoContent(Tracks.EMPTY, video, audio, VideoSize(1280, 720)) }
            }
        }
        compose.onNode(isFocused()).assert(hasAnyDescendant(hasText("分辨率")))
        press(Key.DirectionDown)
        compose.onNode(isFocused()).assert(hasAnyDescendant(hasText("声道")))
        press(Key.DirectionDown)
        compose.onNode(isFocused()).assert(hasAnyDescendant(hasText("声道")))
    }

    private fun player() = show {
        val page = remember { FocusRequester() }
        LaunchedEffect(open) { if (!open) page.requestFocus() }
        BackHandler(open) { open = false }
        Box(Modifier.fillMaxSize().testTag("page").focusRequester(page).backKeyToHandler().focusable()) {
            TextButton({}, Modifier.align(Alignment.BottomEnd)) { Text("更多") }
            TextButton({}, Modifier.align(Alignment.BottomStart)) { Text("选集") }
            if (open) {
                SidePanel("更多", "", { open = false }, Modifier.align(Alignment.CenterEnd)) {
                    ActionRow("重播", "从头开始", Icons.Rounded.Refresh) {}
                    ActionRow("定时关闭", "没有设置", Icons.Rounded.Refresh) {}
                }
            }
        }
    }

    private fun show(content: @Composable () -> Unit) {
        lateinit var input: InputModeManager
        compose.setContent {
            input = LocalInputModeManager.current
            CompositionLocalProvider(LocalIsTv provides true, content = content)
        }
        compose.runOnIdle { input.requestInputMode(InputMode.Keyboard) }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onNode(isFocused()).performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }
}
