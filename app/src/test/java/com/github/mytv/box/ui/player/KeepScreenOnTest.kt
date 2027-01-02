package com.github.mytv.box.ui.player

import android.app.Application
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 直播列表的小窗和全屏页都要屏幕常亮；两页之间来回切换，屏幕一直不能自己熄。 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class KeepScreenOnTest {
    @get:Rule val compose = createComposeRule()

    private data object Live : NavKey
    private data object Fullscreen : NavKey
    private data object Settings : NavKey

    @Test
    fun staysOnAcrossPagesThatBothNeedIt() {
        val stack = mutableStateListOf<NavKey>(Live)
        lateinit var view: View
        compose.setContent {
            view = LocalView.current
            NavDisplay(backStack = stack, onBack = { stack.removeLastOrNull() }, entryProvider = { key ->
                NavEntry(key) {
                    if (key != Settings) KeepScreenOn(true)
                    Box(Modifier.fillMaxSize())
                }
            })
        }
        compose.waitForIdle()
        assertTrue("小窗在播", view.keepScreenOn)

        compose.runOnIdle { stack.add(Fullscreen) }
        compose.waitForIdle()
        assertTrue("进全屏", view.keepScreenOn)

        compose.runOnIdle { stack.removeLastOrNull() }
        compose.waitForIdle()
        assertTrue("退回小窗", view.keepScreenOn)

        compose.runOnIdle { stack.add(Settings) }
        compose.waitForIdle()
        assertFalse("到了不放视频的页面，交还给系统", view.keepScreenOn)
    }

    @Test
    fun pausingLetsTheScreenSleep() {
        val playing = mutableStateOf(true)
        lateinit var view: View
        compose.setContent {
            view = LocalView.current
            KeepScreenOn(playing.value)
        }
        compose.runOnIdle { assertTrue(view.keepScreenOn) }
        playing.value = false
        compose.waitForIdle()
        assertFalse(view.keepScreenOn)
    }
}
