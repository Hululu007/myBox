package com.github.mytv.box.ui.navigation

import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositeKeyHashCode
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.currentCompositeKeyHashCode
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyInputModifierNode
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireView
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.github.mytv.box.ui.theme.LocalIsTv
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/** 当前页面的 [PageFocus]；手机、平板上，以及不在导航容器里时为 null。 */
internal val LocalPageFocus = staticCompositionLocalOf<PageFocus?> { null }

/**
 * 电视：一页里遥控器焦点最近停过的地方，离开时随页面状态一起存，返回时还给它。
 *
 * 页面离开后整页都拆掉了，返回时重新搭，没有人要焦点的话系统会给屏幕上的第一项，也就是侧边导航的「首页」，
 * 遥控器得重新走一遍。焦点停过的每一处由 [returnSpot] 报上来，`tvFocus`、`rowFocus` 都带着它，页面不用自己写。
 *
 * 页面自己给焦点的听页面的（看完一集回到详情页，落在正在看的那一集）；只想管第一次进来的，用 [rememberReturned] 让开。
 *
 * 人还在这一页、焦点所在的控件却没了（删掉一行、按钮变灰），也由它接住，见 [rescue]。对话框、底部面板里的用 [WindowFocus]。
 */
@Stable
internal class PageFocus(left: List<CompositeKeyHashCode> = emptyList(), private val leaving: () -> Boolean) {
    /** 最近的在最前。刚才那一处可能不在了（删掉的那行、随面板一起关掉的按钮），所以多记几处。 */
    private val trail = ArrayDeque(left)
    private val spots = mutableSetOf<ReturnSpotNode>()
    private val holder = FocusRequester()

    /** 页面所在的窗口。对话框、下拉菜单在自己的窗口里，关掉就没了，里面的按钮不记。 */
    private var view: View? = null

    /** 最近一次停在哪。页面自己换内容（首页换站点）前记下来，换回来时用 [giveBack] 还给它。 */
    val last: CompositeKeyHashCode? get() = trail.firstOrNull()

    /** 刚丢掉焦点的那一处。用户走开时也会先记下来，只有窗口的焦点随后也没了才算数。 */
    private var lost: Lost? = null

    /** 这一页是返回来的，焦点还没有着落。 */
    var returning by mutableStateOf(left.isNotEmpty())
        private set

    fun owns(node: DelegatableNode): Boolean = node.requireView() === view

    fun focused(spot: CompositeKeyHashCode) {
        // 切换动画里，正在退场的这一页有时会被系统再给一次焦点（新页面还没有能拿焦点的东西），不是用户走过去的
        if (leaving()) return
        returning = false
        lost = null
        trail.remove(spot)
        trail.addFirst(spot)
        if (trail.size > TRAIL) trail.removeLast()
    }

    fun appeared(node: ReturnSpotNode) {
        spots += node
    }

    fun gone(node: ReturnSpotNode) {
        spots -= node
    }

    fun lost(node: ReturnSpotNode) {
        if (!leaving()) lost = Lost(node, node.spot, node.bounds(), SystemClock.uptimeMillis())
    }

    /**
     * 焦点所在的控件没了（删掉一行、按钮变灰），Compose 就放掉整个窗口的焦点，系统转手给屏幕上的第一项，
     * 也就是侧栏的「首页」。这里把它接到旁边：原来那一处还在就还给它，不在就给顶上来占了它位置的、离它最近的，一样近时给后面的。
     *
     * 比页面自己给焦点早一步，页面有安排的（重试后落到第一张卡片，删掉后落到「撤销」）仍以页面的为准。
     */
    private fun rescue(from: Lost) {
        if (leaving() || give(from.spot)) return
        // 只是变灰的还在页面上，可能刚换了位置（「上移」到顶），按它现在的位置找；删掉的按它原来的位置
        val at = from.node.takeIf { it.spot == from.spot }?.bounds() ?: from.bounds ?: return
        spots.mapNotNull { node -> node.bounds()?.let { node to it } }
            .sortedWith(compareBy({ gap(at, it.second) }, { -overlap(at, it.second) }, { !follows(at, it.second) }, { (it.second.center - at.center).getDistance() }))
            .any { give(it.first) }
    }

    /**
     * 放在页面内容之前。等目标出现时由一个看不见的落脚点拿着焦点，侧栏不会先亮一下；
     * 这时按了方向键，焦点从落脚点走到别处，就不再等了。
     */
    @Composable
    fun Return() {
        val view = LocalView.current
        this.view = view
        DisposableEffect(this, view) {
            // 用户走开时焦点直接从一处到另一处，只有放掉过才会先变成没有
            val listener = ViewTreeObserver.OnGlobalFocusChangeListener { old, _ ->
                val from = lost.takeIf { old == null } ?: return@OnGlobalFocusChangeListener
                lost = null
                // 等这一轮界面更新做完再找，位置才是新的；排在最前，页面自己安排的焦点（LaunchedEffect）随后再给
                if (SystemClock.uptimeMillis() - from.time < LOST_MS) view.handler?.postAtFrontOfQueue { rescue(from) }
            }
            view.viewTreeObserver.addOnGlobalFocusChangeListener(listener)
            onDispose { view.viewTreeObserver.removeOnGlobalFocusChangeListener(listener) }
        }
        if (!returning) return
        val held = remember { booleanArrayOf(false) }
        Box(
            Modifier.wrapContentSize(Alignment.TopStart).size(1.dp).focusRequester(holder).onFocusChanged {
                if (held[0] && !it.isFocused) returning = false
                held[0] = it.isFocused
            }.focusable(),
        )
        LaunchedEffect(this) {
            // 触屏、飞鼠点过之后普通控件拿不到焦点，等遥控器按一下再说（见 RequestTvFocus）
            while (view.isInTouchMode) delay(100)
            runCatching { holder.requestFocus() }
            val start = withFrameNanos { it }
            var waited = 0L
            while (returning && waited < GIVE_UP_MS && !give(trail.first())) {
                if (waited > OTHERS_AFTER_MS && trail.any(::give)) break
                waited = (withFrameNanos { it } - start) / 1_000_000
            }
            // 记得的几处都没了：落到页面里的第一项，总比侧栏近
            if (returning && !trail.any(::give)) spots.any(::give)
            returning = false
        }
    }

    /** 把焦点还给 [last] 记下的那一处；它不在页面上时返回 false。 */
    fun giveBack(spot: CompositeKeyHashCode): Boolean = give(spot)

    private fun give(spot: CompositeKeyHashCode): Boolean = spots.any { it.spot == spot && give(it) }

    private fun give(node: ReturnSpotNode): Boolean = runCatching { node.requestFocus() }.getOrDefault(false)

    companion object {
        private const val TRAIL = 8

        /** 刚才那一处过了这么久还没出来，就给它之前停过的地方。 */
        private const val OTHERS_AFTER_MS = 500L
        private const val GIVE_UP_MS = 2_000L

        /** 控件没了和窗口放掉焦点是同一件事，隔得久的不是。 */
        private const val LOST_MS = 200L

        fun saver(leaving: () -> Boolean) = Saver<PageFocus, LongArray>(
            save = { page -> LongArray(page.trail.size) { page.trail[it] } },
            restore = { PageFocus(it.toList(), leaving) },
        )
    }
}

/**
 * 电视：对话框、底部面板在自己的窗口里，页面的 [PageFocus] 管不到。里面会删东西、按钮会变灰的，内容用它包起来，
 * 焦点所在的控件没了时接到旁边（见 [PageFocus.rescue]），不会跳回面板的第一项。
 */
@Composable
internal fun WindowFocus(content: @Composable () -> Unit) {
    if (!LocalIsTv.current) return content()
    val focus = remember { PageFocus { false } }
    CompositionLocalProvider(LocalPageFocus provides focus) {
        focus.Return()
        content()
    }
}

private class Lost(val node: ReturnSpotNode, val spot: CompositeKeyHashCode, val bounds: Rect?, val time: Long)

/** 两块之间空着多少像素，挨着、叠着都是 0。 */
private fun gap(a: Rect, b: Rect): Int = hypot(
    max(0f, max(a.left - b.right, b.left - a.right)),
    max(0f, max(a.top - b.bottom, b.top - a.bottom)),
).roundToInt()

/** 两块叠着的面积。 */
private fun overlap(a: Rect, b: Rect): Float = a.intersect(b).run { max(0f, width) * max(0f, height) }

/** [b] 在 [a] 下面，或者同一行的右边。 */
private fun follows(a: Rect, b: Rect): Boolean = b.top >= a.bottom || (b.bottom > a.top && b.left >= a.right)

/** 这一页是不是返回来的。进页面就放好焦点的地方，返回时要让开，让 [PageFocus] 把焦点还给离开前停着的那一处。 */
@Composable
internal fun rememberReturned(): Boolean {
    val page = LocalPageFocus.current
    return remember { page?.returning == true }
}

/**
 * 登记成「返回时可以还给它焦点」的地方。自己画焦点样式、没有用 `tvFocus` / `rowFocus` 的可点控件要挂上它，
 * 放在 clickable（或 Surface）的外层。
 *
 * 靠它在界面里的位置认人：列表里按条目的 key，别处按第几个。所以是 Composable。
 *
 * 顺带挡住不是在它上面开始按的 OK：长按弹出菜单时手还没松，按键接着发到菜单里，松手会直接点中第一项。
 */
@Composable
internal fun Modifier.returnSpot(): Modifier =
    if (LocalIsTv.current) this then ReturnSpotElement(currentCompositeKeyHashCode) else this

private data class ReturnSpotElement(val spot: CompositeKeyHashCode) : ModifierNodeElement<ReturnSpotNode>() {
    override fun create() = ReturnSpotNode(spot)

    override fun update(node: ReturnSpotNode) {
        node.spot = spot
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "returnSpot"
    }
}

internal class ReturnSpotNode(var spot: CompositeKeyHashCode) :
    Modifier.Node(), FocusEventModifierNode, FocusRequesterModifierNode, LayoutAwareModifierNode, KeyInputModifierNode, CompositionLocalConsumerModifierNode {
    private var page: PageFocus? = null
    private var focused = false
    private var placed: LayoutCoordinates? = null

    /** 在窗口里的位置；还没摆上去的（列表提前备好的下一行）为 null。 */
    fun bounds(): Rect? = placed?.takeIf { it.isAttached }?.let { Rect(it.positionInRoot(), it.size.toSize()) }

    override fun onAttach() {
        page = currentValueOf(LocalPageFocus)?.takeIf { it.owns(this) }
        page?.appeared(this)
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        placed = coordinates
    }

    override fun onDetach() {
        if (focused) page?.lost(this)
        page?.gone(this)
        page = null
        placed = null
        focused = false
    }

    /** 整行可点、行里还有按钮时，只认真正拿着焦点的那个。 */
    override fun onFocusEvent(focusState: FocusState) {
        if (focusState.isFocused == focused) return
        focused = focusState.isFocused
        if (focused) page?.focused(spot) else page?.lost(this)
    }

    /** 按住时系统不停地重发「按下」。头一下之后的都拦掉，在这里开始的那次按下照样算数，长按是 clickable 自己计时的。 */
    override fun onPreKeyEvent(event: KeyEvent): Boolean =
        event.type == KeyEventType.KeyDown && event.key in OK_KEYS && event.nativeKeyEvent.repeatCount > 0

    override fun onKeyEvent(event: KeyEvent): Boolean = false
}

private val OK_KEYS = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)
