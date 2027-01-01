package com.github.mytv.box.ui.navigation

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import com.github.mytv.box.ui.components.notBusy
import com.github.mytv.box.ui.theme.LocalIsTv
import com.github.mytv.box.ui.vod.rowFocus
import com.github.mytv.box.ui.vod.tvFocus
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 电视：人还在这一页，焦点所在的控件没了（删掉一行、按钮变灰），焦点接到旁边，不跳到侧栏的第一项。 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w960dp-h540dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FocusRescueTest {
    @get:Rule
    val compose = createComposeRule()

    private data object Page : NavKey

    private val rows = mutableStateListOf(*Array(20) { "row $it" })
    private val cards = mutableStateListOf(*Array(4) { "card $it" })
    private var dialog by mutableStateOf(false)
    private var buttonEnabled by mutableStateOf(true)
    private var busy by mutableStateOf(false)
    private var ownChoice by mutableStateOf(false)

    /** 删掉列表中间的一行：落到顶上来的下一行。 */
    @Test
    fun deletedRowGoesToNextRow() {
        setApp()
        focus("row 2")
        change { rows.remove("row 2") }
        compose.onNodeWithTag("row 3").assertIsFocused()
    }

    /** 接着删：每次都留在原地。 */
    @Test
    fun keepsDeletingInPlace() {
        setApp()
        focus("row 1")
        repeat(3) { change { rows.removeAt(1) } }
        compose.onNodeWithTag("row 4").assertIsFocused()
    }

    /** 删掉最后一行：落到它上面那一行。 */
    @Test
    fun deletedLastRowGoesToPreviousRow() {
        setApp()
        change { rows.removeRange(4, rows.size) }
        focus("row 3")
        change { rows.remove("row 3") }
        compose.onNodeWithTag("row 2").assertIsFocused()
    }

    /** 横排的卡片：给右边那一个。 */
    @Test
    fun deletedCardGoesToNeighbour() {
        setApp()
        focus("card 2")
        change { cards.remove("card 2") }
        compose.onNodeWithTag("card 3").assertIsFocused()
        change { cards.remove("card 3") }
        compose.onNodeWithTag("button").assertIsFocused()
    }

    /** 列表清空：给页面里离得最近的。 */
    @Test
    fun clearedListGoesToNearestInPage() {
        setApp()
        focus("row 0")
        change { rows.clear() }
        compose.onNodeWithTag("rail").assertIsNotFocused()
        compose.onNode(isFocused()).assertExists()
    }

    /** 按钮自己变灰：给后面的一个。 */
    @Test
    fun disabledButtonGoesToNeighbour() {
        setApp()
        focus("button")
        change { buttonEnabled = false }
        compose.onNodeWithTag("busy").assertIsFocused()
    }

    /** 忙的时候电视上不变灰，焦点根本不动。 */
    @Test
    fun busyButtonKeepsFocus() {
        setApp()
        focus("busy")
        change { busy = true }
        compose.onNodeWithTag("busy").assertIsFocused()
        change { busy = false }
        compose.onNodeWithTag("busy").assertIsFocused()
    }

    /** 页面自己安排了去处的，听页面的。 */
    @Test
    fun pageChoiceWins() {
        setApp()
        focus("row 2")
        change {
            rows.remove("row 2")
            ownChoice = true
        }
        compose.onNodeWithTag("undo").assertIsFocused()
    }

    /** 用户走到别处以后，原来那一行没了，不能把焦点拽回来。 */
    @Test
    fun doesNotPullFocusAfterMovingAway() {
        setApp()
        focus("row 2")
        focus("rail")
        change { rows.remove("row 2") }
        compose.onNodeWithTag("rail").assertIsFocused()
    }

    /** 对话框、底部面板在自己的窗口里，也一样。 */
    @Test
    fun worksInsideDialog() {
        setApp()
        change { dialog = true }
        focus("dialog row 2")
        change { rows.remove("row 2") }
        compose.onNodeWithTag("dialog row 3").assertIsFocused()
    }

    private fun focus(tag: String) {
        compose.onNodeWithTag(tag).requestFocus()
        compose.onNodeWithTag(tag).assertIsFocused()
    }

    private fun change(block: () -> Unit) {
        compose.runOnUiThread(block)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
    }

    private fun setApp() {
        lateinit var input: InputModeManager
        val stack = mutableStateListOf<NavKey>(Page)
        compose.setContent {
            input = LocalInputModeManager.current
            CompositionLocalProvider(LocalIsTv provides true) {
                Row(Modifier.fillMaxSize()) {
                    Surface(onClick = {}, modifier = Modifier.testTag("rail")) { Text("首页") }
                    NavDisplay(
                        backStack = stack,
                        entryDecorators = listOf(rememberSteadyPages(stack, 0.dp, listOf(Page))),
                        entryProvider = { key -> NavEntry(key) { Content() } },
                    )
                }
            }
        }
        compose.runOnIdle { input.requestInputMode(InputMode.Keyboard) }
        change {}
    }

    @Composable
    private fun Content() {
        Column {
            Row {
                cards.forEach { key(it) { Surface(onClick = {}, modifier = Modifier.tvFocus().width(80.dp).testTag(it)) { Text(it) } } }
                Surface(onClick = {}, enabled = buttonEnabled, modifier = Modifier.tvFocus().testTag("button")) { Text("清空") }
                Surface(onClick = {}, enabled = notBusy(busy), modifier = Modifier.tvFocus().testTag("busy")) { Text("连接") }
                if (ownChoice) {
                    val undo = remember { FocusRequester() }
                    // 真机上 LaunchedEffect 排在主线程的下一条消息里，测试里当场就跑，这里补成和真机一样的次序
                    val view = LocalView.current
                    LaunchedEffect(Unit) { view.post { undo.requestFocus() } }
                    Surface(onClick = {}, modifier = Modifier.focusRequester(undo).tvFocus().testTag("undo")) { Text("撤销") }
                }
            }
            Rows("")
        }
        if (dialog) Dialog(onDismissRequest = {}) { WindowFocus { Rows("dialog ") } }
    }

    @Composable
    private fun Rows(prefix: String) {
        LazyColumn(Modifier.fillMaxSize()) {
            items(rows, key = { it }) { row ->
                Surface(onClick = {}, modifier = Modifier.rowFocus().fillMaxWidth().height(60.dp).testTag(prefix + row)) { Text(row) }
            }
        }
    }
}
