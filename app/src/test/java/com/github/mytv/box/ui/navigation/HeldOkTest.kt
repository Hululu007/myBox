package com.github.mytv.box.ui.navigation

import android.app.Application
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.github.mytv.box.ui.theme.LocalIsTv
import com.github.mytv.box.ui.vod.rowFocus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 电视：长按 OK 弹出菜单时手还没松，松手不能点中菜单里的第一项。 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w960dp-h540dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HeldOkTest {
    @get:Rule
    val compose = createComposeRule()

    private val log = mutableListOf<String>()
    private var menu by mutableStateOf(false)

    @Test
    fun releaseAfterLongPressDoesNotClickMenu() {
        setApp()
        compose.onNodeWithTag("row").performKeyInput {
            keyDown(Key.DirectionCenter)
            advanceEventTime(1_500)
            keyUp(Key.DirectionCenter)
        }
        compose.waitForIdle()
        compose.onNodeWithTag("first").assertIsFocused()
        assertEquals(listOf("长按"), log)
        // 松开再按才算
        compose.onNodeWithTag("first").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        assertEquals(listOf("长按", "第一项"), log)
    }

    /** 普通按一下、按得久一点但没有长按菜单的，照常算一次点击。 */
    @Test
    fun ownPressStillClicks() {
        setApp()
        compose.onNodeWithTag("row").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.onNodeWithTag("plain").requestFocus()
        compose.onNodeWithTag("plain").performKeyInput {
            keyDown(Key.DirectionCenter)
            advanceEventTime(1_500)
            keyUp(Key.DirectionCenter)
        }
        compose.waitForIdle()
        assertEquals(listOf("点击", "普通"), log)
    }

    private fun setApp() {
        lateinit var input: InputModeManager
        compose.setContent {
            input = LocalInputModeManager.current
            CompositionLocalProvider(LocalIsTv provides true) {
                Column {
                    Text("片子", Modifier.rowFocus().testTag("row").combinedClickable(onLongClick = { log += "长按"; menu = true }) { log += "点击" })
                    Text("普通", Modifier.rowFocus().testTag("plain").combinedClickable { log += "普通" })
                    if (menu) {
                        val first = remember { FocusRequester() }
                        LaunchedEffect(Unit) { first.requestFocus() }
                        Text("第一项", Modifier.focusRequester(first).rowFocus().testTag("first").combinedClickable { log += "第一项" })
                    }
                }
            }
        }
        compose.runOnIdle { input.requestInputMode(InputMode.Keyboard) }
        compose.onNodeWithTag("row").requestFocus()
        compose.onNodeWithTag("row").assertIsFocused()
    }
}
