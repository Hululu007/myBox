package com.github.mytv.box.ui.live

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.github.mytv.box.data.LiveRepository
import com.github.mytv.box.data.LocalFileAccess.StorageGrant
import com.github.mytv.box.tvbox.live.LivePlaylist
import com.github.mytv.box.ui.vod.rememberStorageAccessRequest
import com.github.mytv.box.ui.vod.tvFocus
import kotlinx.coroutines.launch

/** 授权之前没加载出来的台标不会自己重试：授权回来后这个值变一次，[ChannelLogo] 据此重新加载。 */
val LocalLogoRevision = compositionLocalOf { 0 }

/** 列表里的本机台标读不读得到；[blocked] 是还缺的授权，读得到、没有本机台标、用户选了不再提示时为 null。 */
class LogoAccess(val blocked: StorageGrant?, val revision: Int, val request: () -> Unit, val dismiss: () -> Unit)

/**
 * 频道列表从网络或文件选择器来、台标却写成本机路径时，列表能打开而台标读不到，界面上只剩文字，
 * 看不出是缺授权。从系统设置授权回来后会重新检查。
 */
@Composable
fun rememberLogoAccess(repo: LiveRepository, playlist: LivePlaylist?): LogoAccess {
    val scope = rememberCoroutineScope()
    val dismissed by repo.logoHintDismissed.collectAsStateWithLifecycle(initialValue = true)
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var checks by remember { mutableIntStateOf(0) }
    var revision by remember { mutableIntStateOf(0) }
    var blocked by remember(playlist) { mutableStateOf<StorageGrant?>(null) }
    val request = rememberStorageAccessRequest { checks++ }
    LaunchedEffect(playlist, lifecycle, checks) {
        if (playlist == null || lifecycle != Lifecycle.State.RESUMED) return@LaunchedEffect
        val now = repo.blockedLogoGrant(playlist)
        if (blocked != null && now == null) revision++
        blocked = now
    }
    return LogoAccess(
        blocked.takeUnless { dismissed }, revision,
        request = { blocked?.let { request(it) } },
        dismiss = { scope.launch { repo.dismissLogoHint() } },
    )
}

/** 缺读取授权时，频道列表上面的一行提示和入口。 */
@Composable
fun LogoAccessHint(access: LogoAccess, modifier: Modifier = Modifier) {
    if (access.blocked?.canRequest != true) return
    val c = MaterialTheme.colorScheme
    val focus = Modifier.tvFocus(RoundedCornerShape(50))
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.FolderOpen, null, Modifier.size(18.dp), tint = c.onSurfaceVariant)
        Text(
            "台标是本机文件，授权读取后才能显示", Modifier.weight(1f).padding(start = 8.dp),
            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
        )
        TextButton(access.request, focus) { Text("去授权") }
        TextButton(access.dismiss, focus) { Text("不再提示") }
    }
}
