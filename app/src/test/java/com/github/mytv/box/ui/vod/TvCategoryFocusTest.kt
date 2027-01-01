package com.github.mytv.box.ui.vod

import android.app.Application
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import com.github.mytv.box.tvbox.VodFilter
import com.github.mytv.box.tvbox.VodFilterValue
import com.github.mytv.box.tvbox.VodItem
import com.github.mytv.box.ui.home.CategoryState
import com.github.mytv.box.ui.theme.LocalIsTv
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 电视分类页的焦点：换分类后一路按「下」列表跟着滚，焦点卡片一直在屏幕里；按了「重试」焦点不丢。 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w960dp-h540dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TvCategoryFocusTest {
    @get:Rule
    val compose = createComposeRule()

    private val groups = listOf(VodFilter("area", "地区", values = listOf(VodFilterValue("全部", ""), VodFilterValue("大陆", "cn"))))
    private val grids = List(2) { LazyGridState() }
    private var selected by mutableStateOf(0)
    private var category by mutableStateOf(loaded(0))
    private var onRetry = {}
    private var onLoadMore = {}

    @Test
    fun cachedCategory() = switchAndWalkDown(loadMillis = 0)

    /** 骨架屏还在淡入，内容就到了。 */
    @Test
    fun loadedWhileSkeletonFadesIn() = switchAndWalkDown(loadMillis = 100)

    @Test
    fun loadedJustBeforeFadeEnds() = switchAndWalkDown(loadMillis = 290)

    @Test
    fun loadedLongAfterFade() = switchAndWalkDown(loadMillis = 2_000)

    /** 按「重试」后按钮就没了：焦点要留在内容区，海报到了落在第一张上，不能跳到别处。 */
    @Test
    fun retryHandsFocusToFirstCard() {
        retry()
        update { category = loaded(1) }
        settle()
        assertCardFocused("影片 0")
    }

    @Test
    fun retryFailedAgainReturnsFocusToButton() {
        retry()
        update { category = CategoryState(error = "还是不行") }
        settle()
        compose.onNode(isFocused()).assert(hasText("重试"))
    }

    /** 等的时候用户自己走开了，海报到了也不抢。 */
    @Test
    fun retryDoesNotStealFocusBack() {
        retry()
        compose.onNodeWithTag("channel").requestFocus()
        update { category = loaded(1) }
        settle()
        compose.onNodeWithTag("channel").assertIsFocused()
    }

    @Test
    fun nextPageRetryHandsFocusToFirstNewCard() {
        category = CategoryState(items = items(1, 4), page = 1, pageCount = 3, moreError = "断网了")
        onLoadMore = { category = category.copy(loadingMore = true, moreError = null) }
        setHome()
        compose.onNode(hasText("重试")).requestFocus().performKeyInput { pressKey(Key.DirectionCenter) }
        settle()
        update { category = CategoryState(items = items(1, 20), page = 2, pageCount = 3) }
        settle()
        assertCardFocused("影片 4")
    }

    /** 片名排在焦点框下面，不在拿焦点的节点里：按位置认。 */
    private fun assertCardFocused(title: String) {
        val card = compose.onNode(isFocused()).getUnclippedBoundsInRoot()
        val text = compose.onNode(hasText(title), useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("焦点在 $card，「$title」在 $text", text.left in card.left..card.right && text.top in card.top..card.bottom + 24.dp)
    }

    private fun retry() {
        category = CategoryState(error = "断网了")
        onRetry = { category = CategoryState(loading = true) }
        setHome()
        compose.onNode(hasText("重试")).requestFocus().performKeyInput { pressKey(Key.DirectionCenter) }
        settle()
        compose.onNode(hasText("重试")).assertDoesNotExist()
        compose.onNodeWithTag("channel").assertIsNotFocused()
    }

    private fun switchAndWalkDown(loadMillis: Long) {
        setHome()
        compose.mainClock.autoAdvance = false
        update {
            selected = 1
            category = if (loadMillis == 0L) loaded(1) else CategoryState(loading = true)
        }
        if (loadMillis > 0) {
            compose.mainClock.advanceTimeBy(loadMillis)
            // 骨架屏真的出来过，不然后面测的不是这回事
            assertTrue(grids[1].layoutInfo.visibleItemsInfo.any { it.key == "#skeleton" })
            update { category = loaded(1) }
        }
        compose.mainClock.autoAdvance = true
        settle()

        // 筛选条 → 第一排 → 再往下五排
        compose.onNodeWithTag("channel").performKeyInput { pressKey(Key.DirectionDown) }
        settle()
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        repeat(6) { row ->
            compose.onNode(isFocused()).performKeyInput { pressKey(Key.DirectionDown) }
            settle()
            val card = compose.onNode(isFocused()).getUnclippedBoundsInRoot()
            assertTrue("第 ${row + 1} 排的焦点卡片在屏幕外：$card，屏幕 $screen", card.top >= 0.dp && card.bottom <= screen.bottom)
        }
        assertTrue("列表应该跟着滚下来", grids[1].firstVisibleItemIndex > 0)
    }

    /** 时钟停着时改状态，要自己通知重组。 */
    private fun update(block: () -> Unit) = compose.runOnUiThread {
        block()
        Snapshot.sendApplyNotifications()
    }

    private fun settle() {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
    }

    private fun setHome() {
        val first = FocusRequester()
        lateinit var input: InputModeManager
        compose.setContent {
            input = LocalInputModeManager.current
            val spec = with(LocalDensity.current) { TvBringIntoViewSpec(MaxGrowth.toPx()) }
            CompositionLocalProvider(LocalIsTv provides true, LocalBringIntoViewSpec provides spec) {
                // 真实页面在共享元素作用域里，列表每次都先预排一遍
                LookaheadScope {
                    Column {
                        Surface(onClick = {}, modifier = Modifier.testTag("channel").focusRequester(first)) { Text("频道") }
                        CategoryPane(
                            state = category, groups = groups, filterable = true,
                            onFilter = { _, _ -> }, onReset = {}, onLoadMore = { onLoadMore() }, onRetry = { onRetry() }, onItem = {},
                            gridState = grids[selected], filtersExpanded = false, onFiltersToggle = {},
                        )
                    }
                }
            }
        }
        compose.runOnIdle {
            input.requestInputMode(InputMode.Keyboard)
            first.requestFocus()
        }
        settle()
    }

    private fun loaded(channel: Int) = CategoryState(items = items(channel, 60), page = 1)

    private fun items(channel: Int, count: Int) = List(count) { VodItem("$channel-$it", "影片 $it") }
}
