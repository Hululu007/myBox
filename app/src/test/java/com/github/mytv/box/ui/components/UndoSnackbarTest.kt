package com.github.mytv.box.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.github.mytv.box.ui.player.Pill
import com.github.mytv.box.ui.theme.LocalIsTv
import com.github.mytv.box.ui.vod.tvFocus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 电视：列表里删一条以后，「撤销」按得到，焦点也回得到列表；手机的提示条不抢焦点。 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w960dp-h540dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UndoSnackbarTest {
    @get:Rule
    val compose = createComposeRule()

    private var names by mutableStateOf(listOf("甲", "乙", "丙", "丁"))
    private val snackbar = SnackbarHostState()
    private val results = mutableListOf<String>()
    private lateinit var scope: CoroutineScope

    @Test
    fun undoIsFocusedAndBringsTheRowBack() {
        showList()
        delete("乙")
        compose.onNodeWithText("撤销").assertIsFocused()
        press(Key.DirectionCenter)
        compose.onNodeWithText("丙").assertIsFocused()
        assertEquals(listOf("甲", "乙", "丙", "丁"), names)
        assertEquals(listOf("乙 ActionPerformed"), results)
    }

    /** 不想撤销：按方向键就回到列表，接着走；提示自己消失也一样，不会掉到页面开头。 */
    @Test
    fun arrowsAndTimeoutGoBackToTheList() {
        showList()
        delete("乙")
        press(Key.DirectionDown)
        compose.onNodeWithText("丙").assertIsFocused()
        press(Key.DirectionDown)
        compose.onNodeWithText("丁").assertIsFocused()

        delete("丁")
        compose.onNodeWithText("撤销").assertIsFocused()
        compose.runOnIdle { snackbar.currentSnackbarData?.dismiss() }
        compose.waitForIdle()
        compose.onNodeWithText("丙").assertIsFocused()
        assertEquals(listOf("甲", "丙"), names)
    }

    /** 前一条还亮着又删一条：立刻换成后一条，撤销的是后一条。 */
    @Test
    fun theNextOneReplacesTheFirst() {
        showList()
        delete("甲")
        press(Key.DirectionDown)
        delete("乙")
        compose.onNodeWithText("已删除乙").assertExists()
        compose.onNodeWithText("撤销").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf("甲 Dismissed", "乙 ActionPerformed"), results)
        assertEquals(listOf("乙", "丙", "丁"), names)
    }

    @Test
    fun phoneLeavesFocusAlone() {
        showList(tv = false)
        compose.onNodeWithText("丙").requestFocus()
        compose.runOnIdle { remove("乙", tv = false) }
        compose.waitForIdle()
        compose.onNodeWithText("撤销").assertIsNotFocused()
        compose.onNodeWithText("丙").assertIsFocused()
        compose.onNodeWithText("撤销").performClick()
        compose.waitForIdle()
        assertEquals(listOf("乙 ActionPerformed"), results)
    }

    /** 播放页的「已跳过片头」：电视上方向键归画面，写的是按哪个键；手机上还是能点的按钮。 */
    @Test
    fun skipToastNamesTheKeyOnTv() {
        var tv by mutableStateOf(true)
        var undone = 0
        compose.setContent {
            CompositionLocalProvider(LocalIsTv provides tv) { Pill("已跳过片头 1:32", action = "撤销", onAction = { undone++ }) }
        }
        compose.onNodeWithText("▲").assertExists()
        compose.onNodeWithText("撤销").assertHasNoClickAction()
        tv = false
        compose.waitForIdle()
        compose.onNodeWithText("▲").assertDoesNotExist()
        compose.onNodeWithText("撤销").assertHasClickAction().performClick()
        assertEquals(1, undone)
    }

    /** 首页：页面自己会给焦点，看 held 让开；放手时按页面说的落，页面说不出来就落到提示上方最近的一处。 */
    @Test
    fun pageDecidesWhereFocusGoes() {
        val held = mutableStateOf(false)
        val target = FocusRequester()
        var attached by mutableStateOf(false)
        lateinit var input: InputModeManager
        compose.setContent {
            input = LocalInputModeManager.current
            scope = rememberCoroutineScope()
            CompositionLocalProvider(LocalIsTv provides true) {
                Box(Modifier.fillMaxSize()) {
                    TextButton({}) { Text("频道") }
                    if (attached) TextButton({}, Modifier.align(Alignment.TopEnd).focusRequester(target)) { Text("卡片") }
                    UndoSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter), held, restore = { target.requestFocus() })
                }
            }
        }
        compose.runOnIdle { input.requestInputMode(InputMode.Keyboard); remove("甲", tv = true) }
        compose.waitForIdle()
        assertEquals(true, held.value)
        press(Key.DirectionDown)
        assertEquals(false, held.value)
        compose.onNodeWithText("频道").assertIsFocused()

        attached = true
        compose.runOnIdle { remove("乙", tv = true) }
        compose.waitForIdle()
        press(Key.DirectionRight)
        compose.onNodeWithText("卡片").assertIsFocused()
    }

    /** 目标晚一点才出现：请求不抛异常、只返回 false，也要接着试。 */
    @Test
    fun focusWaitsForALateTarget() {
        var attached by mutableStateOf(false)
        lateinit var input: InputModeManager
        compose.setContent {
            input = LocalInputModeManager.current
            val target = remember { FocusRequester() }
            CompositionLocalProvider(LocalIsTv provides true) {
                Box {
                    TextButton({}) { Text("返回") }
                    if (attached) TextButton({}, Modifier.focusRequester(target)) { Text("重试") }
                }
                RequestTvFocus(target)
                LaunchedEffect(Unit) { delay(150); attached = true }
            }
            LaunchedEffect(Unit) { input.requestInputMode(InputMode.Keyboard) }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNodeWithText("重试").assertIsFocused()
    }

    private fun remove(name: String, tv: Boolean) {
        val before = names
        names = names - name
        scope.launch {
            snackbar.makeWay(tv)
            val r = snackbar.showSnackbar("已删除$name", actionLabel = "撤销", duration = SnackbarDuration.Indefinite)
            results += "$name $r"
            if (r == SnackbarResult.ActionPerformed) names = before
        }
    }

    private fun delete(name: String) {
        compose.onNodeWithText(name).requestFocus()
        press(Key.DirectionCenter)
    }

    private fun showList(tv: Boolean = true) {
        lateinit var input: InputModeManager
        compose.setContent {
            input = LocalInputModeManager.current
            scope = rememberCoroutineScope()
            CompositionLocalProvider(LocalIsTv provides tv) {
                val list = remember { FocusRequester() }
                Box(Modifier.fillMaxSize()) {
                    TextButton({}) { Text("返回") }
                    LazyColumn(Modifier.align(Alignment.Center).focusRequester(list)) {
                        itemsIndexed(names, key = { _, n -> n }) { i, name ->
                            val row = rememberRowActionsScope()
                            RowWithActions({}, scope = row) { m, _ ->
                                TextButton({ row.focusNeighbour(i, names.size); remove(name, tv) }, m.tvFocus(RoundedCornerShape(50))) { Text(name) }
                            }
                        }
                    }
                    Box(Modifier.align(Alignment.BottomCenter)) { UndoSnackbarHost(snackbar, list) }
                }
            }
        }
        compose.runOnIdle { input.requestInputMode(InputMode.Keyboard) }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onNode(isFocused()).performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }
}
