package com.github.mytv.box.ui.vod

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import com.github.mytv.box.ui.theme.LocalIsTv

/**
 * 电视上按了「重试」「清除筛选」「加载更多」后焦点去哪：按钮随即被骨架屏或加载圈换掉，没人接住的话焦点会跳到侧边导航。
 * 加载时由 [Holder] 拿着，内容到了给新出来的第一张卡片，又失败就还给按钮。等待时用户自己移走了焦点就不再抢。
 */
@Stable
internal class LoadFocus(private val tv: Boolean, val card: FocusRequester) {
    /** 等着拿焦点的是第几张卡片，-1 表示没有在等。 */
    var target by mutableIntStateOf(-1)
        private set
    var busy = false
    val button = FocusRequester()

    /** 整块内容区，可以不挂：内容到了却没有第一张卡片时（比如站点没有推荐，只剩榜单）落到里面的第一项。 */
    val area = FocusRequester()
    private val holder = FocusRequester()

    fun start(index: Int = 0) {
        if (tv) target = index
    }

    suspend fun settle(failed: Boolean, count: Int) {
        if (target < 0) return
        when {
            busy -> give(holder)
            failed -> give(button)
            target < count -> give(card) || give(area)
        }
        if (!busy) target = -1
    }

    /** 列表里的条目要到测量时才组合出来，等一两帧。 */
    private suspend fun give(to: FocusRequester): Boolean {
        repeat(5) {
            withFrameNanos {}
            if (runCatching { to.requestFocus(FocusDirection.Enter) }.getOrDefault(false)) return true
        }
        return false
    }

    /**
     * 看不见的落脚点，只在等着的时候有，平时加载不会让遥控器走到一个看不见的地方。
     * 做得很小：拿到焦点时列表会滚到它那里，和骨架屏一样高的话上面的内容会被顶出屏幕。
     */
    @Composable
    fun Holder() {
        if (target < 0) return
        val held = remember { booleanArrayOf(false) }
        Box(
            Modifier.size(1.dp).focusRequester(holder).onFocusChanged {
                if (held[0] && !it.isFocused && busy) target = -1
                held[0] = it.isFocused
            }.focusable(),
        )
    }
}

/**
 * @param key 换了它就当作另一页，之前等着的作废
 * @param busy 按钮被骨架屏或加载圈换掉了，此时 [LoadFocus.Holder] 要在页面上
 * @param failed 又回到了有按钮的样子
 * @param count 现在有几张卡片
 */
@Composable
internal fun rememberLoadFocus(
    key: Any?,
    busy: Boolean,
    failed: Boolean,
    count: Int,
    card: FocusRequester = remember { FocusRequester() },
): LoadFocus {
    val tv = LocalIsTv.current
    val focus = remember(key, tv, card) { LoadFocus(tv, card) }
    // 直接在组合时写：落脚点随骨架屏一起拆掉时也会报一次失焦，那时必须已经知道加载完了，否则会当成用户自己移走
    focus.busy = busy
    LaunchedEffect(focus, busy, failed, count) { focus.settle(failed, count) }
    return focus
}
