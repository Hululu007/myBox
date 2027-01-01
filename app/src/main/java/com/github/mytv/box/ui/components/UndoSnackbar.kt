package com.github.mytv.box.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.github.mytv.box.ui.theme.LocalIsTv
import com.github.mytv.box.ui.vod.tvFocus

private val Arrows = setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)

/**
 * 弹带「撤销」的提示之前调用。电视：前一条还没消失就先收掉它；排队的话，后一条要过几秒才出来，
 * 那时焦点早走到别处了，会被突然抢走。手机照旧排队。
 */
fun SnackbarHostState.makeWay(tv: Boolean) {
    if (tv) currentSnackbarData?.dismiss()
}

/**
 * 列表页的提示条，里面有「撤销」时用它代替 [SnackbarHost]。[list] 挂在列表上（`focusRequester`），
 * 电视上按完「撤销」焦点回到列表里原来停的那一处。
 */
@Composable
fun UndoSnackbarHost(state: SnackbarHostState, list: FocusRequester) =
    UndoSnackbarHost(state, save = { list.saveFocusedChild() }, restore = { list.restoreFocusedChild() })

/**
 * 手机上就是 [SnackbarHost]。电视上方向键在内容里走，几秒内走不到浮在上面的按钮，所以提示一出来焦点就落在「撤销」上；
 * 按方向键，或者等它自己消失，焦点交回去：[save] 记住原来停的那一处，[restore] 还给它，还不了的返回 false，落到提示上方最近的一处。
 *
 * [held]：「撤销」是不是正拿着焦点。页面自己也会给焦点的（首页加载完落到第一张卡片），看它让一让。
 */
@Composable
fun UndoSnackbarHost(
    state: SnackbarHostState,
    modifier: Modifier = Modifier,
    held: MutableState<Boolean> = remember { mutableStateOf(false) },
    save: () -> Unit = {},
    restore: () -> Boolean,
) {
    if (!LocalIsTv.current) {
        SnackbarHost(state, modifier)
        return
    }
    val manager = LocalFocusManager.current
    fun giveBack() {
        if (held.value && !runCatching(restore).getOrDefault(false)) manager.moveFocus(FocusDirection.Up)
    }
    // 到时间了：趁按钮还在淡出，先把焦点交回去，不然会掉到页面开头
    val current = state.currentSnackbarData
    LaunchedEffect(current) { if (current == null) giveBack() }
    SnackbarHost(state, modifier) { data ->
        val undo = remember { FocusRequester() }
        val label = data.visuals.actionLabel
        LaunchedEffect(Unit) {
            if (label == null) return@LaunchedEffect
            runCatching(save)
            runCatching { undo.requestFocus() }
        }
        Snackbar(
            Modifier.padding(12.dp),
            action = label?.let {
                {
                    TextButton(
                        onClick = { giveBack(); data.performAction() },
                        modifier = Modifier.focusRequester(undo).onFocusChanged { s -> held.value = s.isFocused }
                            .onPreviewKeyEvent { e ->
                                if (e.key !in Arrows) return@onPreviewKeyEvent false
                                if (e.type == KeyEventType.KeyDown) giveBack()
                                true
                            }
                            .tvFocus(RoundedCornerShape(50)),
                    ) { Text(it) }
                }
            },
            // 默认的提示条是浅底，白色焦点框在上面看不见
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) { Text(data.visuals.message) }
    }
}
