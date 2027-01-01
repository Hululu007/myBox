package com.github.mytv.box.ui.vod

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.github.mytv.box.conflux.ConfluxField
import com.github.mytv.box.remote.dlna.DlnaDevice
import com.github.mytv.box.tvbox.live.EpgProgramme
import com.github.mytv.box.ui.cast.CastMiniBar
import com.github.mytv.box.ui.cast.DlnaCast
import com.github.mytv.box.ui.components.GlassPanel
import com.github.mytv.box.ui.components.PanelRow
import com.github.mytv.box.ui.components.RevealButton
import com.github.mytv.box.ui.extensions.ConfluxFieldPanel
import com.github.mytv.box.ui.library.common.FocusListRow
import com.github.mytv.box.ui.library.common.LibTextField
import com.github.mytv.box.ui.live.ProgrammeRow
import com.github.mytv.box.ui.mine.GlassSearchField
import com.github.mytv.box.ui.player.AutoNextCard
import com.github.mytv.box.ui.settings.SearchField
import com.github.mytv.box.ui.theme.LocalIsTv
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 电视：可点的行、输入框里带的按钮，方向键走得到、OK 按得下；手机上按钮还在原来的位置。 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w960dp-h540dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TvRowActionsTest {
    @get:Rule
    val compose = createComposeRule()

    private val done = mutableListOf<String>()
    private var names by mutableStateOf(listOf("甲", "乙", "丙"))
    private var text by mutableStateOf("")

    @Test
    fun panelRowActions() {
        show { GlassPanel { PanelRows() } }
        rowActions()
    }

    @Test
    fun listRowActions() {
        show { Column { ListRows() } }
        rowActions()
    }

    private fun rowActions() {
        row("甲").requestFocus()
        press(Key.DirectionRight)
        focusedIs("刷新甲")
        press(Key.DirectionCenter)
        press(Key.DirectionRight)
        focusedIs("删除甲")
        press(Key.DirectionLeft)
        press(Key.DirectionLeft)
        row("甲").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf("刷新甲", "打开甲"), done)
        press(Key.DirectionDown)
        row("乙").assertIsFocused()
    }

    /** 删掉一行，焦点落在顶上来的那一行；删的是最后一行，落在它上面那一行。不落在删除按钮上，连按不会多删。 */
    @Test
    fun deletingARowKeepsFocusNearby() {
        show { GlassPanel { PanelRows() } }
        delete("甲")
        row("乙").assertIsFocused()
        delete("丙")
        row("乙").assertIsFocused()
        assertEquals(listOf("乙"), names)
    }

    private fun delete(name: String) {
        compose.onNodeWithContentDescription("删除$name").requestFocus()
        press(Key.DirectionCenter)
    }

    /** 手机：按钮画在行里面，排在标题后面；整行和按钮各点各的。 */
    @Test
    fun phoneKeepsActionsInsideTheRow() {
        show(tv = false) { Column { GlassPanel { PanelRows(listOf("甲")) }; ListRows(listOf("乙")) } }
        for (name in listOf("甲", "乙")) {
            val whole = row(name).getBoundsInRoot()
            val button = compose.onNodeWithContentDescription("删除$name").getBoundsInRoot()
            assertTrue("$button 不在 $whole 里", button.left > whole.left && button.right <= whole.right && button.top >= whole.top && button.bottom <= whole.bottom)
            assertEquals(960f, whole.right.value - whole.left.value, .5f)
        }
        compose.onNodeWithContentDescription("刷新乙").performClick()
        row("乙").performClick()
        assertEquals(listOf("刷新乙", "打开乙"), done)
    }

    @Test
    fun passwordCanBeRevealed() {
        var visible by mutableStateOf(false)
        show {
            Column {
                LibTextField("abc", {}, label = { Text("密码") }, actions = { RevealButton(visible, { visible = !visible }, "密码") })
                TextButton({}) { Text("登录") }
            }
        }
        field().requestFocus()
        press(Key.DirectionRight)
        focusedIs("显示密码")
        press(Key.DirectionCenter)
        focusedIs("隐藏密码")
        press(Key.DirectionLeft)
        field().assertIsFocused()
        press(Key.DirectionDown)
        compose.onNode(isFocused()).assert(hasText("登录"))
    }

    @Test
    fun glassSearchCanBeCleared() = searchCanBeCleared("清除") { GlassSearchField(text, { text = it }, "片名") }

    @Test
    fun settingsSearchCanBeCleared() = searchCanBeCleared("清空") { SearchField(text, { text = it }) }

    private fun searchCanBeCleared(label: String, search: @Composable () -> Unit) {
        show { Column { search(); TextButton({}) { Text("结果") } } }
        field().requestFocus()
        // 打第一个字时「清空」才出现，输入框不能因此重建、丢掉焦点
        field().performTextInput("超时")
        field().assertIsFocused()
        press(Key.DirectionRight)
        focusedIs(label)
        press(Key.DirectionCenter)
        assertEquals("", text)
        field().assertIsFocused()
        press(Key.DirectionDown)
        compose.onNode(isFocused()).assert(hasText("结果"))
    }

    /** 手机的搜索框同样：打第一个字时输入框不重建，「清除」在框里。 */
    @Test
    fun phoneSearchKeepsFocusWhileTyping() {
        show(tv = false) { GlassSearchField(text, { text = it }, "片名") }
        field().requestFocus()
        field().performTextInput("a")
        field().assertIsFocused()
        val box = field().getBoundsInRoot()
        val clear = compose.onNodeWithContentDescription("清除").getBoundsInRoot()
        assertTrue("$clear 不在 $box 里", clear.right <= box.right && clear.left > box.left)
    }

    /** 未开播的节目：电视上整行的 OK 就是预约，焦点停在上面时写明；回看中的、没开回看的行照旧。 */
    @Test
    fun okTogglesTheReminder() {
        var set by mutableStateOf(false)
        val now = 10 * 3_600_000L
        show {
            ProgrammeRow(
                EpgProgramme(now + 3_600_000, now + 7_200_000, "晚间新闻"), ZoneOffset.UTC, now, canCatchup = false, catchupPlaying = false,
                onClick = { done += "点了行" }, reminderSet = set, onRemind = { set = !set },
            )
        }
        row("晚间新闻").requestFocus()
        compose.onNode(isFocused()).assert(hasText("确认 提醒我"))
        press(Key.DirectionCenter)
        assertEquals(true, set)
        compose.onNode(isFocused()).assert(hasText("确认 取消提醒"))
        press(Key.DirectionCenter)
        assertEquals(false, set)
        assertEquals(emptyList<String>(), done)
    }

    @Test
    fun phoneReminderIsItsOwnButton() {
        show(tv = false) {
            ProgrammeRow(
                EpgProgramme(2_000, 3_000, "晚间新闻"), ZoneOffset.UTC, 1_000, canCatchup = false, catchupPlaying = false,
                onClick = { done += "点了行" }, onRemind = { done += "提醒" },
            )
        }
        compose.onNodeWithContentDescription("提醒我").performClick()
        assertEquals(listOf("提醒"), done)
    }

    @Test
    fun castBarButtons() {
        show { Column { CastBar(); TextButton({}) { Text("下面") } } }
        compose.onNodeWithContentDescription("暂停").requestFocus()
        for (name in listOf("停止投放", "展开")) {
            press(Key.DirectionRight)
            focusedIs(name)
            press(Key.DirectionCenter)
        }
        // 走到头不跑到别处去
        press(Key.DirectionRight)
        press(Key.DirectionDown)
        focusedIs("展开")
        assertEquals(listOf("停止", "展开"), done)
    }

    /** 手机：整条可点，三个按钮在里面。 */
    @Test
    fun phoneCastBarOpensOnTap() {
        show(tv = false) { CastBar() }
        compose.onNodeWithText("正在 客厅电视 上播放").performClick()
        compose.onNodeWithContentDescription("停止投放").performClick()
        assertEquals(listOf("展开", "停止"), done)
    }

    /** 片尾「接下来」：面板关掉后接焦点，落在「立即播放」，方向键只在两个按钮之间走。 */
    @Test
    fun autoNextCardTakesFocusWhenAllowed() {
        var busy by mutableStateOf(true)
        show {
            Box(Modifier.fillMaxSize()) {
                TextButton({}) { Text("画面") }
                AutoNextCard("第 3 集", 8, { done += "播放" }, { done += "取消" }, Modifier.align(Alignment.BottomEnd), takeFocus = !busy)
            }
        }
        compose.onNodeWithText("画面").requestFocus()
        compose.onNode(isFocused()).assert(hasText("画面"))
        compose.runOnIdle { busy = false }
        compose.waitForIdle()
        compose.onNode(isFocused()).assert(hasText("立即播放"))
        press(Key.DirectionUp)
        press(Key.DirectionRight)
        press(Key.DirectionCenter)
        press(Key.DirectionLeft)
        compose.onNode(isFocused()).assert(hasText("取消"))
        press(Key.DirectionCenter)
        assertEquals(listOf("播放", "取消"), done)
    }

    /** 单行输入框：按「下」走到下一个，按「上」能回来。 */
    @Test
    fun moduleParamFieldsCanBeLeft() {
        show { ConfluxFieldPanel(moduleFields, emptyMap(), {}) }
        field("地区").requestFocus()
        press(Key.DirectionDown)
        field("语言").assertIsFocused()
        press(Key.DirectionUp)
        field("地区").assertIsFocused()
    }

    /** 手机上接了实体键盘：「下」还是输入框自己的键，焦点不动。 */
    @Test
    fun phoneFieldsKeepArrowKeys() {
        show(tv = false) { ConfluxFieldPanel(moduleFields, emptyMap(), {}) }
        field("地区").requestFocus()
        press(Key.DirectionDown)
        field("地区").assertIsFocused()
    }

    private val moduleFields = listOf(ConfluxField("region", "地区"), ConfluxField("lang", "语言"))

    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    @Composable
    private fun PanelRows(list: List<String> = names) = list.forEachIndexed { i, name ->
        key(name) {
            PanelRow(name, chevron = false, onClick = { done += "打开$name" }, actions = {
                Act("刷新$name", Icons.Rounded.Refresh) { done += "刷新$name" }
                Act("删除$name", Icons.Rounded.Delete) { focusNeighbour(i, list.size); names = names - name }
            })
        }
    }

    @Composable
    private fun ListRows(list: List<String> = names) = list.forEach { name ->
        FocusListRow(name, onClick = { done += "打开$name" }, trailing = { Text("箭头") }, actions = {
            Act("刷新$name", Icons.Rounded.Refresh) { done += "刷新$name" }
            Act("删除$name", Icons.Rounded.Delete) {}
        })
    }

    @Composable
    private fun Act(name: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) =
        IconButton(onClick, Modifier.tvFocus(CircleShape)) { Icon(icon, name) }

    @Composable
    private fun CastBar() = CastMiniBar(
        DlnaCast(DlnaDevice("uuid:1", "客厅电视", "", "http://127.0.0.1/"), "片名", null, state = "PLAYING"),
        onToggle = { done += "暂停" }, onStop = { done += "停止" }, onExpand = { done += "展开" },
    )

    private fun row(title: String) = compose.onNode(hasText(title) and androidx.compose.ui.test.hasClickAction())

    private fun field() = compose.onNode(hasSetTextAction())

    private fun focusedIs(description: String) {
        compose.onNode(isFocused()).assert(hasContentDescription(description))
    }

    private fun show(tv: Boolean = true, content: @Composable () -> Unit) {
        lateinit var input: InputModeManager
        compose.setContent {
            input = LocalInputModeManager.current
            CompositionLocalProvider(LocalIsTv provides tv, content = content)
        }
        compose.runOnIdle { input.requestInputMode(InputMode.Keyboard) }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onNode(isFocused()).performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }
}
