package com.github.mytv.box.ui.navigation

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.github.mytv.box.ui.theme.LocalIsTv
import com.github.mytv.box.ui.vod.rowFocus
import com.github.mytv.box.ui.vod.tvFocus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 电视：从二级页面返回，焦点回到离开前停着的那一处，不落到侧边导航的第一项上。侧栏和 MyBoxApp 一样只在一级页面显示。 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w960dp-h540dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PageFocusTest {
    @get:Rule
    val compose = createComposeRule()

    private data object Top : NavKey
    private data object Sub : NavKey
    private data object Before : NavKey

    private val stack = mutableStateListOf<NavKey>(Top)
    private val rows = mutableStateListOf(*Array(30) { "row $it" })
    private var loaded by mutableStateOf(true)
    private var dialog by mutableStateOf(false)
    private var tv = true
    private var selfFocus = false
    private var page: PageFocus? = null

    /** 滚到下面的一行：列表按原来的位置重建，焦点还在那一行。 */
    @Test
    fun returnsToListRow() {
        setApp()
        focus("row 0")
        repeat(20) {
            compose.onNode(isFocused()).performKeyInput { pressKey(Key.DirectionDown) }
            compose.waitForIdle()
        }
        compose.onNodeWithTag("row 20").assertIsFocused()
        leaveAndReturn()
        compose.onNodeWithTag("row 20").assertIsFocused().assertIsDisplayed()
    }

    /** 循环里写出来的几个按钮在代码里是同一处，要认得出是第几个。 */
    @Test
    fun returnsToSameButtonInLoop() {
        setApp()
        focus("tab 1")
        leaveAndReturn()
        compose.onNodeWithTag("tab 1").assertIsFocused()
    }

    /** 每次离开都重新记，不是只记第一次。 */
    @Test
    fun returnsAgainToAnotherPlace() {
        setApp()
        focus("row 3")
        leaveAndReturn()
        focus("tab 2")
        leaveAndReturn()
        compose.onNodeWithTag("tab 2").assertIsFocused()
    }

    /** 切换动画里，正在退场的页面又被给了一次焦点：不算用户停过的地方。 */
    @Test
    fun ignoresFocusWhileLeaving() {
        setApp()
        focus("row 3")
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread {
            stack.add(Sub)
            Snapshot.sendApplyNotifications()
        }
        compose.mainClock.advanceTimeBy(50)
        focus("tab 2")
        compose.mainClock.autoAdvance = true
        settle()
        compose.onNodeWithTag("tab 2").assertDoesNotExist()
        back()
        compose.onNodeWithTag("row 3").assertIsFocused()
    }

    /** 内容从数据库里读，比页面晚一点出来；等的时候侧栏不能先亮。 */
    @Test
    fun waitsForLateContent() {
        setApp()
        focus("row 3")
        leave()
        loaded = false
        back()
        compose.onNodeWithTag("rail").assertIsNotFocused()
        show()
        compose.onNodeWithTag("row 3").assertIsFocused()
    }

    /** 在二级页面里把那一行删了：给之前停过的那一行。 */
    @Test
    fun fallsBackToEarlierPlace() {
        setApp()
        focus("row 2")
        focus("row 3")
        leave()
        rows.remove("row 3")
        back()
        compose.onNodeWithTag("row 2").assertIsFocused()
    }

    /** 停过的地方都没了：落到页面里的第一项，不是侧栏。 */
    @Test
    fun fallsBackToFirstItemOfPage() {
        setApp()
        focus("row 3")
        leave()
        rows.clear()
        back()
        compose.onNodeWithTag("tab 0").assertIsFocused()
    }

    /** 对话框里的按钮随对话框一起没了，不能等它。 */
    @Test
    fun ignoresDialogButtons() {
        setApp()
        focus("row 3")
        compose.runOnUiThread { dialog = true }
        settle()
        focus("confirm")
        compose.runOnUiThread {
            stack.add(Sub)
            dialog = false
        }
        settle()
        compose.runOnUiThread { stack.removeAt(stack.lastIndex) }
        settle(300)
        compose.onNodeWithTag("row 3").assertIsFocused()
    }

    /** 等内容的时候用户已经走开了，内容出来后不抢回来。 */
    @Test
    fun doesNotStealFocusBack() {
        setApp()
        focus("row 3")
        leave()
        loaded = false
        back()
        focus("rail")
        show()
        compose.onNodeWithTag("rail").assertIsFocused()
    }

    /** 进页面就放好焦点的页面：第一次照旧，返回时让开。 */
    @Test
    fun pageOwnFocusOnlyOnFirstEntry() {
        selfFocus = true
        stack[0] = Before
        setApp()
        compose.runOnUiThread { stack.add(Top) }
        settle()
        compose.onNodeWithTag("tab 0").assertIsFocused()
        focus("row 3")
        leaveAndReturn()
        compose.onNodeWithTag("row 3").assertIsFocused()
    }

    @Test
    fun phoneDoesNotMoveFocus() {
        tv = false
        setApp()
        focus("row 3")
        leaveAndReturn()
        compose.onNodeWithTag("row 3").assertIsNotFocused()
    }

    /** 页面没离开，只是换了内容（首页换站点）：换回来时能还给记下的那一处；那一处没了就说没有，由页面另找地方。 */
    @Test
    fun givesBackAfterContentIsSwapped() {
        setApp()
        focus("row 3")
        val spot = page!!.last!!
        loaded = false
        settle()
        compose.runOnIdle { assertFalse(page!!.giveBack(spot)) }
        loaded = true
        settle()
        compose.runOnIdle { assertTrue(page!!.giveBack(spot)) }
        compose.onNodeWithTag("row 3").assertIsFocused()
        rows.remove("row 3")
        settle()
        compose.runOnIdle { assertFalse(page!!.giveBack(spot)) }
    }

    private fun focus(tag: String) {
        compose.onNodeWithTag(tag).requestFocus()
        compose.onNodeWithTag(tag).assertIsFocused()
    }

    private fun leaveAndReturn() {
        leave()
        back()
    }

    private fun leave() {
        compose.runOnUiThread { stack.add(Sub) }
        settle()
        compose.onNodeWithTag("sub").assertIsDisplayed()
    }

    /** 内容还没出来时只走 300 ms，停在还在等的时候（等的那一步每帧都看一次，时钟自己走的话会一直走到不等了为止）。 */
    private fun back() {
        if (!loaded) compose.mainClock.autoAdvance = false
        compose.runOnUiThread {
            stack.removeAt(stack.lastIndex)
            Snapshot.sendApplyNotifications()
        }
        if (loaded) settle(2_500) else compose.mainClock.advanceTimeBy(300)
    }

    private fun show() {
        compose.runOnUiThread { loaded = true }
        compose.mainClock.autoAdvance = true
        settle()
    }

    private fun settle(ms: Long = 1_000) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
    }

    private fun setApp() {
        lateinit var input: InputModeManager
        compose.setContent {
            input = LocalInputModeManager.current
            CompositionLocalProvider(LocalIsTv provides tv) {
                Row(Modifier.fillMaxSize()) {
                    if (stack.last() == Top) Surface(onClick = {}, modifier = Modifier.testTag("rail")) { Text("首页") }
                    NavDisplay(
                        backStack = stack,
                        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberSteadyPages(stack, 0.dp, listOf(Top))),
                        entryProvider = { key ->
                            NavEntry(key) {
                                if (key == Top) TopPage() else Surface(onClick = {}, modifier = Modifier.testTag("sub")) { Text("二级页面") }
                            }
                        },
                    )
                }
            }
        }
        compose.runOnIdle { input.requestInputMode(InputMode.Keyboard) }
        settle()
    }

    @Composable
    private fun TopPage() {
        val first = remember { FocusRequester() }
        val returned = rememberReturned()
        page = LocalPageFocus.current
        LaunchedEffect(Unit) { if (selfFocus && !returned) first.requestFocus() }
        Column {
            Row {
                repeat(3) { i ->
                    Surface(onClick = {}, modifier = (if (i == 0) Modifier.focusRequester(first) else Modifier).tvFocus().testTag("tab $i")) { Text("标签") }
                }
            }
            if (loaded) {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(rows, key = { it }) { row ->
                        Surface(onClick = {}, modifier = Modifier.rowFocus().fillMaxWidth().height(60.dp).testTag(row)) { Text(row) }
                    }
                }
            }
        }
        if (dialog) {
            Dialog(onDismissRequest = {}) {
                Surface(onClick = {}, modifier = Modifier.tvFocus().testTag("confirm")) { Text("确定") }
            }
        }
    }
}
