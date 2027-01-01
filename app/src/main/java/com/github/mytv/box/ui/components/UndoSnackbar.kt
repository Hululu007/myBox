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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
 * 列表页的提示条，里面有「撤销」时用它代替 [SnackbarHost]。手机上就是原来的那条。
 *
 * 电视上方向键在列表里一行行走，几秒内走不到浮在列表上面的按钮，所以提示一出来焦点就落在「撤销」上；
 * 按方向键，或者等它自己消失，焦点回到列表里原来停的那一处。[list] 挂在列表上（`focusRequester`），用来记住那一处。
 */
@Composable
fun UndoSnackbarHost(state: SnackbarHostState, list: FocusRequester) {
    if (!LocalIsTv.current) {
        SnackbarHost(state)
        return
    }
    val manager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    fun giveBack() {
        if (focused && !runCatching { list.restoreFocusedChild() }.getOrDefault(false)) manager.moveFocus(FocusDirection.Up)
    }
    // 到时间了：趁按钮还在淡出，先把焦点交回去，不然会掉到页面开头
    val current = state.currentSnackbarData
    LaunchedEffect(current) { if (current == null) giveBack() }
    SnackbarHost(state) { data ->
        val undo = remember { FocusRequester() }
        val label = data.visuals.actionLabel
        LaunchedEffect(Unit) {
            if (label == null) return@LaunchedEffect
            runCatching { list.saveFocusedChild() }
            runCatching { undo.requestFocus() }
        }
        Snackbar(
            Modifier.padding(12.dp),
            action = label?.let {
                {
                    TextButton(
                        onClick = { giveBack(); data.performAction() },
                        modifier = Modifier.focusRequester(undo).onFocusChanged { s -> focused = s.isFocused }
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
