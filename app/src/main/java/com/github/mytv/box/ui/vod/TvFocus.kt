package com.github.mytv.box.ui.vod

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSimple
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.mytv.box.ui.navigation.returnSpot
import com.github.mytv.box.ui.theme.LocalIsTv
import com.github.mytv.box.ui.theme.Space
import kotlinx.coroutines.launch

/**
 * 电视焦点三件套（设计稿 tv.html）：放大 1.08 倍、3 dp 白色描边、主色外发光；手机上获得焦点（键盘）时只加描边。
 * 放在可点击元素的外层：先 `tvFocus`，再 clip / glass / clickable / Card；裁剪写在它前面的话，放大的部分会被自己裁掉。
 * 会裁剪的面板（Card、GlassPanel）里的整行用 [rowFocus]，横排卡片用 `ShelfRow` 给两头留出放大的地方。
 *
 * 8% 是给海报定的：整行宽的东西照样放大，两边要各伸出去三四十 dp，盖住旁边的内容、伸出屏幕。
 * 所以每边最多长出 [MaxGrowth]，再大的元素放大倍数自动变小。
 *
 * 电视上外发光下面再垫一层同形状的底色：透明的列表行、文字按钮如果不垫，阴影的本影会从内容底下透出来，
 * 成了焦点框里一块发暗的矩形。海报卡片这类不透明的内容盖住底色，看不出差别。
 *
 * 应用里几乎每个可点的东西（每张海报）都挂着它，所以写成 Modifier.Node：不在组合里存状态，焦点变化不触发重组，
 * 没拿到过焦点的卡片不建图形层、也不建动画对象。
 *
 * 同时登记成 [returnSpot]：从别的页面返回时，焦点还给离开前停着的那一个。
 */
@Composable
fun Modifier.tvFocus(shape: Shape = RoundedCornerShape(12.dp), scale: Float = 1.08f): Modifier =
    this then FocusLiftElement(shape, scale) then FocusFrameElement(shape, row = false, inset = 0.dp) then Modifier.returnSpot()

/**
 * 面板里整行宽的列表项的焦点样式：垫一层淡底色加描边，不放大、不投影，内容不会伸出面板被裁掉。
 * [inset] 是描边离行边缘的距离：行紧贴大圆角面板的边时留一点，首尾两行的描边才不会被面板的圆角切掉。
 */
@Composable
fun Modifier.rowFocus(shape: Shape = RoundedCornerShape(12.dp), inset: Dp = 0.dp): Modifier =
    this then FocusFrameElement(shape, row = true, inset) then Modifier.returnSpot()

/** 玻璃面板（[Space.Panel] 圆角）里一行的 [rowFocus]：描边与面板的圆角同心。 */
@Composable
fun Modifier.panelRowFocus(): Modifier = rowFocus(PanelRowShape, PanelRowInset)

/** 字和开关顶着行两边的 [rowFocus]（面板自己留了边距）：描边往外伸 8 dp，不压在字上。 */
@Composable
internal fun Modifier.looseRowFocus(): Modifier = rowFocus(RoundedCornerShape(16.dp), (-8).dp)

/** [looseRowFocus] 加点击。电视上不要点击自带的那层底色：它只铺到行边，会在框里多出一个小一圈的方块。 */
@Composable
internal fun Modifier.looseRow(onClick: () -> Unit): Modifier =
    looseRowFocus().clickable(null, if (LocalIsTv.current) null else LocalIndication.current, onClick = onClick)

/** 下拉菜单项和页签的 [rowFocus]：它们铺满整行、紧挨着彼此，描边往里收一点，首尾两项才不会贴上菜单的圆角。 */
@Composable
internal fun Modifier.menuFocus(): Modifier = rowFocus(RoundedCornerShape(12.dp), 4.dp)

/**
 * 盖在播放画面上的面板：方向键走到头就停在最后一项，不跳到面板背后被挡住的按钮上（看起来就是焦点没了）。
 * 只拦方向键；面板关掉时代码里转移焦点、返回键都不受影响。
 */
internal fun Modifier.keepFocusInside(): Modifier = focusProperties {
    onExit = {
        when (requestedFocusDirection) {
            FocusDirection.Up, FocusDirection.Down, FocusDirection.Left, FocusDirection.Right -> cancelFocusChange()
        }
    }
}.focusGroup()

/**
 * 电视侧栏旁边的内容区：上下键先在内容里找去处，走到头就停住，不斜着跳进侧栏（「我的」第一张卡片按「上」会跑到「首页」图标上，
 * 再按 OK 就换了页）。进侧栏只按「左」。
 */
internal fun Modifier.keepVerticalFocusInside(): Modifier = focusProperties {
    onExit = {
        when (requestedFocusDirection) {
            FocusDirection.Up, FocusDirection.Down -> cancelFocusChange()
        }
    }
}.focusGroup()

/** 左右还有别的栏的一栏：按「下」走到底就停住，不斜着跳进旁边那栏。按「上」照旧能到标题栏。 */
internal fun Modifier.stopAtBottom(): Modifier = focusProperties {
    onExit = { if (requestedFocusDirection == FocusDirection.Down) cancelFocusChange() }
}.focusGroup()

/**
 * 横贯整页的一排（页签、频道、筛选）：下面的内容按「左」不进来，继续往外找，也就是去侧栏。
 * 下面只有居中的一个按钮时（「重试」「添加服务器」），几何上最近的是这一排里偏左的那个：首页会停在别的频道上，400 ms 后整页换掉。
 */
internal fun Modifier.skipLeftFromBelow(): Modifier = focusProperties {
    onEnter = { if (requestedFocusDirection == FocusDirection.Left) cancelFocusChange() }
}.focusGroup()

/**
 * 表单底下「测试连接 … 取消　连接」这一排：从上面按「下」进来停在主按钮 [primary] 上。
 * 几何上最近的常常是「取消」「忽略」，顺手一按，刚填好的就没了。主按钮还按不了时照旧走最近的。
 */
internal fun Modifier.enterAt(primary: FocusRequester): Modifier = focusProperties {
    onEnter = { if (requestedFocusDirection == FocusDirection.Down) runCatching { primary.requestFocus() } }
}.focusGroup()

/**
 * 按下以后，上面会冒出一行结果、进度或错误（[shown]）的按钮：被挤下去了就跟着滚，
 * 不然焦点还在上面，按钮却被屏幕底边切掉一半。只管电视，而且焦点在这里时才滚。
 */
@Composable
internal fun Modifier.stayInView(vararg shown: Any?): Modifier {
    if (!LocalIsTv.current) return this
    val bring = remember { BringIntoViewRequester() }
    val focused = remember { booleanArrayOf(false) }
    LaunchedEffect(*shown) {
        if (!focused[0]) return@LaunchedEffect
        // 等这一行排好版，位置才是准的
        withFrameNanos {}
        bring.bringIntoView()
    }
    return bringIntoViewRequester(bring).onFocusChanged { focused[0] = it.hasFocus }
}

private val PanelRowInset = 4.dp
private val PanelRowShape = RoundedCornerShape(Space.Panel - PanelRowInset)

/**
 * 电视上让 [content] 里的 Material 控件按画出来的大小占位，手机上不变。
 * 它们默认至少占 48 dp（手指要点得中），比这小的控件（键盘的键、小圆点、筛选标签、34 dp 高的按钮）焦点框会比自己大一圈，压到旁边。
 */
@Composable
internal fun ExactFocusSize(content: @Composable () -> Unit) {
    val min = if (LocalIsTv.current) Dp.Unspecified else LocalMinimumInteractiveComponentSize.current
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides min, content = content)
}

/**
 * 焦点框连片名一起包住的卡片（目录海报、追更）里的文字：电视上离框 8 dp，3 dp 的描边才不会压到字；手机上左右只留 [side]。
 * [last] 是最下面那行，底下也要留。
 */
@Composable
internal fun Modifier.cardText(top: Dp = 0.dp, side: Dp = 0.dp, last: Boolean = false): Modifier {
    val tv = LocalIsTv.current
    val edge = if (tv) 8.dp else side
    return padding(start = edge, end = edge, top = top, bottom = if (tv && last) 8.dp else 0.dp)
}

/** 拿到焦点时叠放的层级。Material 的分段按钮给选中项 5，要比它高，描边才不会被旁边的选中项盖住。 */
private const val FocusZ = 10f

/** 放大时每边最多长出这么多。海报（150 × 225 dp）和横版卡片（260 dp 宽）放大 8% 都在这个范围里。 */
internal val MaxGrowth = 12.dp

/** 长边 [side] px 的元素实际放大到多少倍：不超过 [scale]，每边也不多长出 [limit] px。 */
internal fun cappedScale(scale: Float, side: Int, limit: Float): Float =
    if (side <= 0) scale else minOf(scale, 1f + 2 * limit / side)

/** 焦点卡片在放大倍数为 [scale] 时的样子，不需要真的拿到焦点：给着色器预热画样品用，画法必须和 [tvFocus] 一致。 */
@Composable
internal fun Modifier.tvFocusLook(shape: Shape, scale: Float, glow: Boolean): Modifier {
    val colors = MaterialTheme.colorScheme
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
        if (glow) glow(shape, colors.primary)
    }.drawWithContent { drawFocused(shape, colors.surfaceContainerHighest, Color.White) }
}

private fun GraphicsLayerScope.glow(outline: Shape, color: Color) {
    shadowElevation = 18.dp.toPx()
    shape = outline
    clip = true
    ambientShadowColor = color
    spotShadowColor = color
}

/** 垫一层底色（[base] 为 null 时不垫），画内容，再沿内侧描边；底色和描边都离边缘 [inset] px。 */
private fun ContentDrawScope.drawFocused(shape: Shape, base: Color?, frame: Color, inset: Float = 0f) {
    val area = Size(size.width - inset * 2, size.height - inset * 2)
    if (area.minDimension <= 0f) {
        drawContent()
        return
    }
    val outline = shape.createOutline(area, layoutDirection, this)
    if (base != null) translate(inset, inset) { drawOutline(outline, base) }
    if (inset > 0f) {
        // 点击高亮铺满整行，不裁的话描边外面会露出一圈浅色的直角边
        val inside = Path().apply {
            addOutline(outline)
            translate(Offset(inset, inset))
        }
        clipPath(inside) { this@drawFocused.drawContent() }
    } else {
        drawContent()
    }
    translate(inset, inset) { drawFrame(outline, area, frame, 3.dp.toPx()) }
}

private data class FocusLiftElement(val shape: Shape, val scale: Float) : ModifierNodeElement<FocusLiftNode>() {
    override fun create() = FocusLiftNode(shape, scale)

    override fun update(node: FocusLiftNode) = node.update(shape, scale)

    override fun InspectorInfo.inspectableProperties() {
        name = "tvFocus"
        properties["shape"] = shape
        properties["scale"] = scale
    }
}

private data class FocusFrameElement(val shape: Shape, val row: Boolean, val inset: Dp) : ModifierNodeElement<FocusFrameNode>() {
    override fun create() = FocusFrameNode(shape, row, inset)

    override fun update(node: FocusFrameNode) = node.update(shape, row, inset)

    override fun InspectorInfo.inspectableProperties() {
        name = if (row) "rowFocus" else "tvFocusFrame"
        properties["shape"] = shape
        properties["inset"] = inset
    }
}

/** 放大与外发光（只在电视上）。 */
private class FocusLiftNode(private var shape: Shape, private var scale: Float) :
    Modifier.Node(), FocusEventModifierNode, LayoutModifierNode, CompositionLocalConsumerModifierNode {
    private var focused = false

    // 换主题色时所有读 CompositionLocal 的节点都会被自动标脏重新测量；只有拿着焦点的那张才用得上主题色（外发光）
    override val shouldAutoInvalidate get() = focused

    /** 放大倍数。只有正拿着焦点、或正在缩回去的那一两张卡片才不为 null。 */
    private var lift: Animatable<Float, AnimationVector1D>? = null

    fun update(shape: Shape, scale: Float) {
        this.shape = shape
        this.scale = scale
    }

    override fun onFocusEvent(focusState: FocusState) {
        val now = focusState.hasFocus
        if (now == focused) return
        focused = now
        if (!currentValueOf(LocalIsTv)) return
        val anim = lift ?: Animatable(1f).also { lift = it }
        invalidatePlacement()
        coroutineScope.launch {
            anim.animateTo(if (now) scale else 1f)
            if (!focused) {
                lift = null
                invalidatePlacement()
            }
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            val anim = lift
            if (anim == null) {
                placeable.place(0, 0)
            } else {
                val glow = if (focused) currentValueOf(MaterialTheme.LocalMaterialTheme).colorScheme.primary else null
                val peak = cappedScale(scale, maxOf(placeable.width, placeable.height), MaxGrowth.toPx())
                // 动画走的是 1 → scale，按比例换算到 1 → peak，封了顶的也一样平滑
                val ratio = if (scale > 1f) (peak - 1f) / (scale - 1f) else 1f
                // 间距比放大量小的时候（键盘、标签），后画的邻居会压住描边：拿着焦点的画在最上面
                placeable.placeWithLayer(0, 0, zIndex = if (focused) FocusZ else 0f) {
                    val now = 1f + (anim.value - 1f) * ratio
                    scaleX = now
                    scaleY = now
                    if (glow != null) glow(this@FocusLiftNode.shape, glow)
                }
            }
        }
    }

    override fun onDetach() = clear()

    override fun onReset() = clear()

    private fun clear() {
        focused = false
        lift = null
    }
}

/** 底色与描边。[tvFocus] 的画在放大层里面，跟着一起缩放；[row] 是 [rowFocus] 的样子：底色只是薄薄一层，托住面板自己的颜色。 */
private class FocusFrameNode(private var shape: Shape, private var row: Boolean, private var inset: Dp) :
    Modifier.Node(), FocusEventModifierNode, DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var focused = false

    override val shouldAutoInvalidate get() = focused

    fun update(shape: Shape, row: Boolean, inset: Dp) {
        this.shape = shape
        this.row = row
        this.inset = inset
    }

    override fun onFocusEvent(focusState: FocusState) {
        if (focusState.hasFocus == focused) return
        focused = focusState.hasFocus
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        if (!focused) {
            drawContent()
            return
        }
        val tv = currentValueOf(LocalIsTv)
        val colors = currentValueOf(MaterialTheme.LocalMaterialTheme).colorScheme
        val base = when {
            row -> colors.onSurface.copy(alpha = if (tv) .12f else .08f)
            tv -> colors.surfaceContainerHighest
            else -> null
        }
        drawFocused(shape, base, if (tv) Color.White else colors.primary, inset.toPx())
    }

    override fun onDetach() {
        focused = false
    }

    override fun onReset() {
        focused = false
    }
}

/** 沿 [outline]（大小是 [area]）内侧描一圈 [width] 宽的边（和 `Modifier.border` 一样不超出边界）。 */
private fun DrawScope.drawFrame(outline: Outline, area: Size, color: Color, width: Float) {
    val inset = Offset(width / 2, width / 2)
    val inner = Size(area.width - width, area.height - width)
    if (inner.minDimension <= 0f) return
    when (outline) {
        is Outline.Rectangle -> drawRect(color, inset, inner, style = Stroke(width))
        is Outline.Rounded -> {
            val rect = outline.roundRect
            if (rect.isSimple) {
                val radius = (rect.topLeftCornerRadius.x - width / 2).coerceAtLeast(0f)
                drawRoundRect(color, inset, inner, CornerRadius(radius), Stroke(width))
            } else {
                strokeInside(Path().apply { addRoundRect(rect) }, color, width)
            }
        }
        is Outline.Generic -> strokeInside(outline.path, color, width)
    }
}

private fun DrawScope.strokeInside(path: Path, color: Color, width: Float) =
    clipPath(path) { drawPath(path, color, style = Stroke(width * 2)) }
