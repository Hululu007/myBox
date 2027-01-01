package com.github.mytv.box.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import com.github.mytv.box.ui.theme.LocalIsTv

/**
 * 「连接」「登录」「测速」这类按下去要等一会儿的按钮，用它写 `enabled`。
 *
 * 手机上等的时候变灰。电视上不变灰：变灰的按钮拿不住焦点，焦点会跳到页面开头，等完了也不回来。
 * 所以 onClick 要自己挡住等待中的又一次按下。
 */
@Composable
@ReadOnlyComposable
fun notBusy(busy: Boolean): Boolean = !busy || LocalIsTv.current
