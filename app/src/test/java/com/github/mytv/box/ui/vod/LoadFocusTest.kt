package com.github.mytv.box.ui.vod

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import com.github.mytv.box.ui.theme.LocalIsTv
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 电视首页那样的页面：按「重试」后整个列表被骨架屏换掉，加载完再换回来，焦点不能掉到侧边导航上。 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w960dp-h540dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LoadFocusTest {
    @get:Rule
    val compose = createComposeRule()

    private enum class Phase { Loading, Failed, Loaded }

    private var phase by mutableStateOf(Phase.Failed)
    private var hasItems by mutableStateOf(true)
    private var fullPage = false

    @Test
    fun loadedHandsFocusToFirstCard() {
        retry()
        show(Phase.Loaded)
        compose.onNodeWithTag("site 0").assertIsFocused()
    }

    /** 站点没有推荐：第一张卡片不存在，落到列表里的第一项。 */
    @Test
    fun loadedWithoutSiteItemsFallsBackToList() {
        hasItems = false
        retry()
        show(Phase.Loaded)
        compose.onNodeWithTag("board 0").assertIsFocused()
    }

    @Test
    fun failedAgainReturnsFocusToButton() {
        retry()
        show(Phase.Failed)
        compose.onNode(isFocused()).assert(hasText("重试"))
        press()
        show(Phase.Loaded)
        compose.onNodeWithTag("site 0").assertIsFocused()
    }

    /** 整页错误有两个按钮：又失败时焦点回到「重试」，不是下面更宽的次要按钮。 */
    @Test
    fun failedAgainReturnsFocusToPrimaryButton() {
        fullPage = true
        retry()
        show(Phase.Failed)
        compose.onNode(isFocused()).assert(hasText("重试"))
        press()
        show(Phase.Loaded)
        compose.onNodeWithTag("site 0").assertIsFocused()
    }

    @Test
    fun doesNotStealFocusBack() {
        retry()
        compose.onNodeWithTag("rail").requestFocus()
        show(Phase.Loaded)
        compose.onNodeWithTag("rail").assertIsFocused()
    }

    /** 没按过「重试」的普通加载：不抢焦点，骨架屏里也没有看不见的落脚点。 */
    @Test
    fun plainLoadLeavesFocusAlone() {
        phase = Phase.Loading
        setPage()
        compose.onNodeWithTag("rail").requestFocus()
        compose.onAllNodes(isFocusable()).assertCountEquals(1)
        show(Phase.Loaded)
        compose.onNodeWithTag("rail").assertIsFocused()
    }

    private fun retry() {
        setPage()
        compose.onNode(hasText("重试")).requestFocus()
        press()
        compose.onNode(hasText("重试")).assertDoesNotExist()
        compose.onNodeWithTag("rail").assertIsNotFocused()
    }

    private fun press() {
        compose.onNode(hasText("重试")).performKeyInput { pressKey(Key.DirectionCenter) }
        settle()
    }

    private fun show(next: Phase) {
        compose.runOnUiThread { phase = next }
        settle()
    }

    private fun settle() {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
    }

    private fun setPage() {
        lateinit var input: InputModeManager
        compose.setContent {
            input = LocalInputModeManager.current
            CompositionLocalProvider(LocalIsTv provides true) {
                Row {
                    Surface(onClick = {}, modifier = Modifier.testTag("rail")) { Text("首页") }
                    val follow = rememberLoadFocus("site", busy = phase == Phase.Loading, failed = phase == Phase.Failed, count = 1)
                    if (phase == Phase.Loading) {
                        Box(Modifier.fillMaxSize()) { follow.Holder() }
                    } else if (phase == Phase.Failed && fullPage) {
                        EmptyState(
                            Icons.Rounded.CloudOff, "没加载出来", primary = "重试" to { follow.start(); phase = Phase.Loading },
                            secondary = "试试其他站点" to {}, primaryModifier = Modifier.focusRequester(follow.button),
                        )
                    } else {
                        LazyColumn(Modifier.focusRequester(follow.area).fillMaxSize()) {
                            if (phase == Phase.Failed) item {
                                InlineError("没加载出来", null, { follow.start(); phase = Phase.Loading }, Modifier.focusRequester(follow.button))
                            }
                            if (phase == Phase.Loaded && hasItems) item { Shelf("site", Modifier.focusRequester(follow.card)) }
                            item { Shelf("board", Modifier) }
                        }
                    }
                }
            }
        }
        compose.runOnIdle { input.requestInputMode(InputMode.Keyboard) }
        settle()
    }

    @Composable
    private fun Shelf(name: String, first: Modifier) {
        Column {
            Text(name)
            Row {
                repeat(3) { i ->
                    Box(if (i == 0) first else Modifier) {
                        Surface(onClick = {}, modifier = Modifier.size(150.dp, 200.dp).testTag("$name $i")) {}
                    }
                }
            }
        }
    }
}
