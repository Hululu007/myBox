package com.github.mytv.box.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.github.mytv.box.ui.theme.LocalIsTv
import com.github.mytv.box.ui.vod.tvFocus

/**
 * 一行主体加几个能单独点的按钮：整行可点的列表行，或者尾部有图标按钮的输入框。
 *
 * 手机上按钮画在主体里面（[row] 的第二个参数），和直接写在里面一样；电视上放到主体右边当兄弟节点，那个参数是 null。
 * 套在可点的行或输入框里的按钮，方向键进不去：焦点在行上时只会找它的兄弟，不会找它的孩子。
 * 放到外面以后，行上按「右」到按钮，按钮上按「左」回到行。
 *
 * 按钮自己要挂焦点框（`tvFocus`）；按完会消失的按钮见 [RowActionsScope]。
 * 有时有按钮、有时没有的（搜索框的「清空」），电视上 [actions] 要一直传，在里面判断：
 * 在 null 和非 null 之间换，这一行会重建、丢掉焦点。
 *
 * 行还有菜单（菜单键、长按 OK）能删掉它的，[scope] 在外面 [rememberRowActionsScope]，菜单里也调它的 `focusNeighbour`。
 */
@Composable
fun RowWithActions(
    actions: (@Composable RowActionsScope.() -> Unit)?,
    modifier: Modifier = Modifier,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    actionsModifier: Modifier = Modifier.padding(start = 4.dp, end = 8.dp),
    scope: RowActionsScope = rememberRowActionsScope(),
    row: @Composable (modifier: Modifier, inside: (@Composable () -> Unit)?) -> Unit,
) {
    if (!scope.tv || actions == null) {
        row(modifier, actions?.let { { scope.it() } })
        return
    }
    Row(modifier, verticalAlignment = verticalAlignment) {
        row(Modifier.weight(1f).focusRequester(scope.row), null)
        Row(actionsModifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { scope.actions() }
    }
}

@Composable
fun rememberRowActionsScope(): RowActionsScope {
    val tv = LocalIsTv.current
    val manager = LocalFocusManager.current
    return remember(tv, manager) { RowActionsScope(tv, manager) }
}

/** [RowWithActions] 里的按钮按下后焦点去哪。两个都要在改数据之前调；手机上什么都不做。 */
@Stable
class RowActionsScope internal constructor(internal val tv: Boolean, private val manager: FocusManager) {
    internal val row = FocusRequester()

    /** 这个按钮按完会消失或变灰：焦点先交回这一行，不然就没人拿着了，再按方向键会跳到页面开头。 */
    fun focusRow() {
        if (tv) runCatching { row.requestFocus() }
    }

    /**
     * 这一行（[count] 行里的第 [index] 行）会被删掉：焦点挪到下一行，删的是最后一行就挪到上一行。
     * 落在行上而不是它的按钮上，连着按两下不会多删一条。
     * 每行要有自己的 key（LazyColumn 的 `key`，或 `key(id) { }`），不然删完别的行也重建，焦点又丢了。
     */
    fun focusNeighbour(index: Int, count: Int) {
        if (!tv) return
        focusRow()
        val (first, other) = if (index > 0 && index == count - 1) FocusDirection.Up to FocusDirection.Down else FocusDirection.Down to FocusDirection.Up
        if (!manager.moveFocus(first)) manager.moveFocus(other)
    }
}

/** 密码框的「显示 / 隐藏」。[what] 是无障碍名称里的东西，例如「密码」。 */
@Composable
fun RevealButton(visible: Boolean, onToggle: () -> Unit, what: String = "") {
    IconButton(onClick = onToggle, modifier = Modifier.tvFocus(CircleShape)) {
        Icon(if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (visible) "隐藏$what" else "显示$what")
    }
}

/** 搜索框的「清空」：清掉以后按钮就没了，焦点先交回输入框。 */
@Composable
fun RowActionsScope.ClearButton(label: String, onClear: () -> Unit) {
    IconButton(
        onClick = { focusRow(); onClear() },
        modifier = (if (tv) Modifier.padding(start = 6.dp) else Modifier).tvFocus(CircleShape),
    ) { Icon(Icons.Rounded.Close, label) }
}
