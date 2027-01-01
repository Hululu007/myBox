package com.github.mytv.box.ui.player

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.view.KeyEvent as AndroidKeyEvent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Textsms
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.github.mytv.box.ui.components.LoadingIndicator
import com.github.mytv.box.ui.components.MarqueeText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.navigation3.runtime.NavKey
import com.github.mytv.box.AppContainer
import com.github.mytv.box.data.AdBlockMode
import com.github.mytv.box.data.AdBlockPrefs
import com.github.mytv.box.data.ConfigState
import com.github.mytv.box.data.DecoderMode
import com.github.mytv.box.data.MediaFacts
import com.github.mytv.box.data.VideoTag
import com.github.mytv.box.data.VideoTagEngine
import com.github.mytv.box.data.VideoTagSize
import com.github.mytv.box.data.VideoTagStyle
import com.github.mytv.box.data.db.VodRecord
import com.github.mytv.box.data.ExternalPlayer
import com.github.mytv.box.data.PlaybackKernel
import com.github.mytv.box.data.PlayerSettings
import com.github.mytv.box.diag.AppLog
import com.github.mytv.box.ui.components.backKeyToHandler
import com.github.mytv.box.vod.CandidateOrder
import com.github.mytv.box.vod.CandidateSort
import com.github.mytv.box.vod.PlaybackPresence
import com.github.mytv.box.vod.TitleMatcher
import com.github.mytv.box.playback.PlaybackControl
import com.github.mytv.box.playback.PlaybackInfo
import com.github.mytv.box.playback.PlaybackPanel
import com.github.mytv.box.tvbox.adblock.HlsAdRule
import com.github.mytv.box.tvbox.adblock.Learning
import com.github.mytv.box.tvbox.adblock.RuleProposal
import com.github.mytv.box.tvbox.sniff.Sniffer
import com.github.mytv.box.ui.cast.CastMiniBar
import com.github.mytv.box.ui.cast.CastPanelContent
import com.github.mytv.box.ui.feedback.PlayerDebugOverlay
import com.github.mytv.box.ui.navigation.DetailRoute
import com.github.mytv.box.ui.navigation.SearchQueryRoute
import com.github.mytv.box.ui.navigation.UrlPlayerRoute
import com.github.mytv.box.ui.navigation.VodPlayerRoute
import com.github.mytv.box.ui.player.danmaku.DanmakuOverlay
import com.github.mytv.box.ui.remote.CastControlRoute
import com.github.mytv.box.ui.theme.LocalIsTv
import com.github.mytv.box.ui.theme.LocalReduceMotion
import com.github.mytv.box.ui.vod.ChangeSourceSheet
import com.github.mytv.box.ui.vod.VodCard
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.TextField
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.sp
import com.github.mytv.box.ui.components.GlassBottomSheet
import com.github.mytv.box.ui.components.GlassDialogShape
import com.github.mytv.box.ui.components.GlassFieldShape
import com.github.mytv.box.ui.components.glassDialogColor
import com.github.mytv.box.ui.components.glassFieldColors
import com.github.mytv.box.ui.theme.AmbientBackdrop
import com.github.mytv.box.ui.theme.AmbientShade
import com.github.mytv.box.ui.theme.SectionTitleStyle
import com.github.mytv.box.ui.theme.Space
import com.github.mytv.box.ui.theme.glass
import com.github.mytv.box.ui.vod.rowFocus
import com.github.mytv.box.ui.vod.tvFocus

/** 这一页开着时后台搜站让路（见 [PlaybackPresence]）。 */
@Composable
internal fun YieldToPlayback(presence: PlaybackPresence) {
    DisposableEffect(presence) {
        presence.enter()
        onDispose { presence.leave() }
    }
}

/**
 * 点播 / 直链播放页（设计稿 S10、S11）。[route] 是 [VodPlayerRoute] 或 [com.github.mytv.box.ui.navigation.UrlPlayerRoute]。
 * 直播见 [com.github.mytv.box.ui.live.LivePlayerScreen]。
 */
@Composable
fun PlayerScreen(
    container: AppContainer,
    route: NavKey,
    back: () -> Unit,
    open: (NavKey) -> Unit,
    /** 换源等「替换当前播放页」的跳转；没有时退回 [open]。 */
    replace: ((NavKey) -> Unit)? = null,
) {
    val vm: PlayerViewModel = viewModel { PlayerViewModel(container, route) }
    YieldToPlayback(container.playback)
    val settingsFlow = remember { container.playerSettings.settings }
    val settings = settingsFlow.collectAsStateWithLifecycle(initialValue = null).value
    if (settings == null) {
        Box(Modifier.fillMaxSize().background(Color.Black))
        return
    }
    PlayerContent(container, vm, route, settings, back, open, replace ?: open)
}

private fun now() = System.currentTimeMillis()

/** 播放器报错 → 人话。 */
fun playbackErrorMessage(error: PlaybackException): String = when (error.errorCode) {
    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> {
        val code = (error.cause as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)?.responseCode
        "服务器拒绝了请求" + (code?.let { "（HTTP $it）" } ?: "")
    }
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "连不上视频服务器"
    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "视频文件不存在"
    PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED -> "系统不允许明文 HTTP"
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED, PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED, PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
    -> "格式不支持或地址返回的不是视频"
    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, PlaybackException.ERROR_CODE_DECODING_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
    -> "解码失败，可以在「更多」里换成软解再试"
    PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED, PlaybackException.ERROR_CODE_DRM_PROVISIONING_FAILED,
    PlaybackException.ERROR_CODE_DRM_SCHEME_UNSUPPORTED, PlaybackException.ERROR_CODE_DRM_CONTENT_ERROR,
    PlaybackException.ERROR_CODE_DRM_DISALLOWED_OPERATION, PlaybackException.ERROR_CODE_DRM_SYSTEM_ERROR,
    -> "DRM 授权失败"
    else -> "播放失败（${error.errorCodeName}）"
}

fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
}

private enum class DragMode { None, Undecided, Seek, Brightness, Volume }

@OptIn(UnstableApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlayerContent(
    container: AppContainer,
    vm: PlayerViewModel,
    route: NavKey,
    settings: PlayerSettings,
    back: () -> Unit,
    open: (NavKey) -> Unit,
    replace: (NavKey) -> Unit,
) {
    val context = LocalContext.current
    val isTv = LocalIsTv.current
    val reduceMotion = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val stats by remember { container.parseStats.stats }.collectAsStateWithLifecycle(emptyMap())
    val config = (container.sources.state.collectAsStateWithLifecycle().value as? ConfigState.Ready)?.config
    val sniffer = remember(config) { Sniffer.from(config) }

    // 站点 `playerType`：0 系统、1 IJK、2 Exo；没写（-1）或没有对应实现时跟随全局设置。
    val siteKernel = remember(config, route) {
        val key = (route as? VodPlayerRoute)?.siteKey ?: return@remember null
        when (config?.sites?.firstOrNull { it.key == key }?.playerType) {
            0 -> PlaybackKernel.System
            1 -> PlaybackKernel.Ijk
            2 -> PlaybackKernel.Exo
            else -> null
        }
    }
    // 「更多」里的内核、解码选项只影响这一部片（设计稿 S10）
    var kernel by rememberSaveable { mutableStateOf(siteKernel?.takeIf { it.available } ?: settings.kernel) }
    var decoder by rememberSaveable { mutableStateOf(settings.decoder) }
    var render by rememberSaveable { mutableStateOf(settings.render) }
    var speed by rememberSaveable { mutableFloatStateOf(settings.speed) }
    var resumeAt by remember { mutableLongStateOf(-1L) }
    var playAfterOpen by remember { mutableStateOf(true) }
    // 「系统」内核 = Media3 平台解码：强制平台解码器、不加载 FFmpeg 扩展渲染器
    val engineOptions = remember(decoder, settings.audioPassthrough, kernel) {
        EngineOptions(
            decoder = if (kernel == PlaybackKernel.System) DecoderMode.Hardware else decoder,
            audioPassthrough = settings.audioPassthrough,
            platformOnly = kernel == PlaybackKernel.System,
        )
    }
    val exoEngine = rememberPlayerEngine(container, engineOptions)
    val fsEngine = rememberFsPlayerEngine(container, engineOptions)
    val player: KernelPlayer = if (kernel == PlaybackKernel.FsPlayer) fsEngine else exoEngine.kernel
    val pb = rememberPlaybackState(player)
    // 画面截图（设计稿 S10 的相机按钮）
    val capture = remember { PlayerCapture() }
    LaunchedEffect(player, settings.subtitleDelayMs) { player.setSubtitleDelayMs(settings.subtitleDelayMs) }

    // 播放中切内核：记住当前位置，停掉旧内核，新内核从这一秒接着播。
    // 要不要接着播看 playWhenReady 而不是 isPlaying：刚起播还在缓冲时 isPlaying 也是 false，这时重开不该变成暂停
    fun switchKernel(target: PlaybackKernel) {
        if (target == kernel || !target.available) return
        val position = player.sourcePosition
        playAfterOpen = player.playWhenReady
        player.pause()
        player.stop()
        resumeAt = position.coerceAtLeast(0)
        kernel = target
        scope.launch { container.playerSettings.setKernel(target) }
    }

    // 进度条拖动预览缩略图（S10）：小型内存缓存，取不到时界面退回文字
    val thumbnailLoader = remember { ThumbnailLoader() }
    DisposableEffect(thumbnailLoader) { onDispose { thumbnailLoader.release() } }

    val media = (ui.phase as? PlayerPhase.Ready)?.media
    // 去广告：这次播放的会话（去广告关着、或者不是网络地址时为 null）。经过的每份列表都给它看一遍，认出来的广告段交给下面的跳过计划。
    // 播放页里一律说「原视频时间」：进度、拖动、弹幕、片头片尾、遥控、记历史都是（[player.sourcePosition]），
    // 「彻底移除」之后变短的播放时间轴只在内核里用，进出内核时由会话换算
    val ad = media?.ad
    val adState by remember(ad) { ad?.state ?: MutableStateFlow(AdState()) }.collectAsStateWithLifecycle()
    val adPaused by remember(ad) { ad?.paused ?: MutableStateFlow(false) }.collectAsStateWithLifecycle()
    val adPrefs by container.adBlock.prefs.collectAsStateWithLifecycle()
    var lastMedia by remember { mutableStateOf<PlayableMedia?>(null) }
    LaunchedEffect(player, media) {
        val m = media ?: return@LaunchedEffect
        lastMedia = m
        AppLog.i("Player", "打开 ${m.url}（${kernel.label}）")
        if (resumeAt >= 0) {
            player.open(m.copy(startPositionMs = resumeAt))
            resumeAt = -1
        } else {
            player.open(m, keepPosition = m.startPositionMs < 0)
        }
        if (!playAfterOpen) player.pause()
        playAfterOpen = true
    }
    LaunchedEffect(media == null) { if (media == null) player.stop() }

    // 去广告的设置变了（换了方式、打开 / 关掉、刚学出来一条规则）：列表要按新设置重取，换个会话从当前位置重开
    var reopenTick by remember { mutableIntStateOf(0) }
    var reopenPaused by remember { mutableStateOf(false) }
    fun reopenAdBlock(paused: Boolean = false) {
        reopenPaused = paused
        reopenTick++
    }
    LaunchedEffect(reopenTick) {
        if (reopenTick == 0) return@LaunchedEffect
        resumeAt = player.sourcePosition.coerceAtLeast(0)
        // 刚落下的重开可能还在缓冲（isPlaying 为 false）：按「想不想播」算，不然会把正在加载的播放成暂停
        playAfterOpen = player.playWhenReady
        vm.restartAdBlock(reopenPaused)
    }
    // 正在播的这份列表和当前的去广告设置对不上时（要删的没删、不该删的删了）重开一次。
    // 换了会话之后的那一帧，界面上攒着的 adState / adPaused 还是上一个会话的：这里读当前会话自己的状态，
    // 不然会接着再重开一次，而那时播放器已经被第一次重开归零了
    LaunchedEffect(adPrefs, ad, adState.report, adState.removed, adState.fellBack, adPaused, media) {
        val m = media ?: return@LaunchedEffect
        val p = adPrefs ?: return@LaunchedEffect
        val s = m.ad?.state?.value ?: AdState()
        val paused = m.ad?.paused?.value ?: false
        val stale = when {
            !p.enabled -> s.removed
            m.ad == null -> isRemoteUrl(m.url)
            // 「彻底移除」：认出了广告、列表却没删（打开时还是「自动跳过」，或者刚取消暂停）
            p.mode == AdBlockMode.Remove -> !s.removed && !s.fellBack && !paused && s.report?.blocks?.isNotEmpty() == true
            else -> s.removed
        }
        if (stale) reopenAdBlock(paused)
    }

    // 视频标签：目录先亮缓存再后台更新；实际参数来自播放内核，片名和地址用配置里的正则补来源 / 片源 / 语言
    val tagState by remember { container.videoTags.state }.collectAsStateWithLifecycle()
    LaunchedEffect(settings.videoTags.configUrl) { container.videoTags.ensureLoaded(settings.videoTags.configUrl) }
    val tagTexts = remember(ui.title, ui.subtitle, ui.episodeName, media?.url) {
        VideoTagEngine.matchTexts(ui.title, ui.subtitle, ui.episodeName, media?.url)
    }
    val tagFacts = MediaFacts(
        width = maxOf(pb.videoFormat?.width ?: 0, pb.videoSize.width),
        height = maxOf(pb.videoFormat?.height ?: 0, pb.videoSize.height),
        videoMime = pb.videoFormat?.sampleMimeType,
        audioMime = pb.audioFormat?.sampleMimeType,
        colorTransfer = pb.videoFormat?.colorInfo?.colorTransfer ?: 0,
        frameRate = pb.videoFormat?.frameRate ?: 0f,
        audioChannels = pb.audioFormat?.channelCount ?: 0,
        hardwareDecode = decoder == DecoderMode.Hardware,
    )
    val videoTags by produceState(emptyList<VideoTag>(), tagState.matcher, tagTexts, tagFacts, settings.videoTags.enabled, settings.videoTags.disabledGroups) {
        val prefs = settings.videoTags
        value = if (!prefs.enabled) emptyList() else withContext(Dispatchers.Default) {
            VideoTagEngine.tags(tagState.catalog, tagState.matcher, tagTexts, tagFacts, prefs.disabledGroups)
        }
    }
    var longPressing by remember { mutableStateOf(false) }
    LaunchedEffect(player, speed, longPressing) { player.setPlaybackSpeed(if (longPressing) settings.longPressSpeed else speed) }

    // ------------------------------------------------------------------ 控制层状态
    var controls by remember { mutableStateOf(true) }
    var poked by remember { mutableLongStateOf(now()) }
    var panel by remember { mutableStateOf<PlayerPanel?>(null) }
    // 同名换源面板（S09）：电视 / 平板右侧面板，手机底部面板
    var changeSource by remember { mutableStateOf(false) }
    // 手机横屏的弹幕输入框（S10）
    var danmakuInput by remember { mutableStateOf(false) }
    var locked by rememberSaveable { mutableStateOf(false) }
    var tvRow by remember { mutableStateOf(false) }
    var seekPreview by remember { mutableStateOf<Long?>(null) }
    var seekCommitAt by remember { mutableLongStateOf(0L) }
    // 拖动进度时的预览帧：手机竖屏、横屏与电视共用（取不到为 null，界面退回文字）
    val seekThumbnail = rememberSeekThumbnail(thumbnailLoader, lastMedia, seekPreview)
    var toast by remember { mutableStateOf<Pair<String, (() -> Unit)?>?>(null) }
    var toastAt by remember { mutableLongStateOf(0L) }
    var sleep by remember { mutableStateOf<Int?>(null) }
    var sleepDeadline by remember { mutableStateOf<Long?>(null) }
    var gestureLevel by remember { mutableStateOf<Pair<Boolean, Float>?>(null) }
    var fullscreen by rememberSaveable { mutableStateOf(settings.autoRotate) }
    var fullscreenByUser by rememberSaveable { mutableStateOf(false) }
    val rootFocus = remember { FocusRequester() }
    val rowFocus = remember { FocusRequester() }
    val pipMode by rememberPipMode()
    val brightness = rememberWindowBrightness()
    val volume = remember { MediaVolume(context) }
    val stepMs = settings.timeStepSec * 1000L

    fun poke() {
        controls = true
        poked = now()
    }

    fun showToast(text: String, undo: (() -> Unit)? = null) {
        toast = text to undo
        toastAt = now()
    }

    fun captureFrame() {
        scope.launch {
            val bitmap = capture.grab()
            if (bitmap == null) {
                showToast("这一帧截不下来，换 TextureView 渲染再试")
            } else {
                val saved = withContext(Dispatchers.IO) { savePlayerCapture(context, bitmap) }
                showToast(if (saved) "已保存到相册 Pictures/myBox" else "保存截图失败")
            }
        }
    }

    fun duration() = player.sourceDuration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L

    fun saveNow() {
        val m = lastMedia ?: return
        if (m.live) return
        val pos = player.sourcePosition
        val dur = duration()
        if (pos > 0) container.appScope.launch { vm.saveProgress(pos, dur) }
    }

    fun togglePlay() {
        if (player.isPlaying) {
            player.pause()
            saveNow()
        } else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
        }
    }

    fun seekBy(delta: Long) {
        val dur = duration()
        player.seekToSource(SeekAccel.clamp(player.sourcePosition + delta, dur))
        showToast(if (delta >= 0) "快进 ${delta / 1000} 秒" else "快退 ${-delta / 1000} 秒")
    }

    fun playEpisode(index: Int) {
        saveNow()
        panel = null
        vm.playEpisode(index)
    }

    /** 打开同名换源面板（S09）；只对点播路由有效。 */
    fun openChangeSource() {
        if (route !is VodPlayerRoute) return
        poke()
        changeSource = true
    }

    // ------------------------------------------------------------------ 远程遥控、DLNA 渲染端、投屏（设计稿 S17）
    // 把自己登记到应用级的 PlaybackBridge：手机遥控、其它应用 DLNA 投过来的控制、投屏面板都从这里拿状态、发命令
    var castSheet by remember { mutableStateOf(false) }
    val bridgeInfo = remember { MutableStateFlow(PlaybackInfo(title = "")) }
    fun playbackInfo(): PlaybackInfo {
        val u = ui
        val m = lastMedia
        val vodRoute = route as? VodPlayerRoute
        val state = player.playbackState
        return PlaybackInfo(
            title = u.title, episodeName = u.episodeName.takeIf { u.isVod && it.isNotBlank() }, siteName = u.siteName.ifBlank { null }, pic = u.pic,
            positionMs = player.sourcePosition.coerceAtLeast(0), durationMs = duration(), playing = player.isPlaying,
            buffering = state == Player.STATE_BUFFERING, ended = state == Player.STATE_ENDED, ready = u.phase is PlayerPhase.Ready,
            siteKey = vodRoute?.siteKey, vodId = vodRoute?.vodId, flag = u.lineFlag.ifBlank { null },
            episodeIndex = u.episodeIndex, episodeCount = u.episodes.size,
            url = m?.url, headers = m?.headers.orEmpty(),
            sourceUrl = (route as? UrlPlayerRoute)?.urls?.getOrNull(u.urlIndex),
            subtitles = m?.subtitles?.map { it.uri }.orEmpty(), live = m?.live == true,
        )
    }
    val seekRelative: (Long) -> Unit = { seekBy(it) }
    LaunchedEffect(player) {
        while (true) {
            bridgeInfo.value = playbackInfo()
            delay(500)
        }
    }
    DisposableEffect(player) {
        bridgeInfo.value = playbackInfo()
        val control = object : PlaybackControl {
            override fun play() {
                if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                if (player.playbackState == Player.STATE_IDLE) player.prepare()
                player.play()
                poke()
            }

            override fun pause() {
                player.pause()
                saveNow()
                poke()
            }

            override fun stop() {
                saveNow()
                back()
            }

            override fun seekTo(positionMs: Long) {
                player.seekToSource(SeekAccel.clamp(positionMs, duration()))
                poke()
            }

            override fun seekBy(deltaMs: Long) {
                seekRelative(deltaMs)
                poke()
            }

            override fun next(): Boolean {
                if (!ui.hasNext) return false
                playEpisode(ui.episodeIndex + 1)
                return true
            }

            override fun previous(): Boolean {
                if (!ui.hasPrevious) return false
                playEpisode(ui.episodeIndex - 1)
                return true
            }

            override fun showPanel(which: PlaybackPanel): Boolean {
                poke()
                when (which) {
                    PlaybackPanel.Episodes -> if (ui.isVod) panel = PlayerPanel.Episodes else return false
                    PlaybackPanel.Sources -> when {
                        // 点播走 S09 同名换源面板；直链播放没有可换的源，退回线路面板
                        route is VodPlayerRoute -> changeSource = true
                        ui.lines.size > 1 || ui.parseReason != null -> panel = PlayerPanel.Lines
                        else -> return false
                    }
                    PlaybackPanel.Subtitles -> panel = PlayerPanel.Subtitle
                    PlaybackPanel.AdBlock -> panel = PlayerPanel.AdBlock
                }
                return true
            }
        }
        val session = container.remote.bridge.attach(control, bridgeInfo)
        onDispose {
            runCatching { bridgeInfo.value = playbackInfo() }
            container.remote.bridge.detach(session)
        }
    }
    // DLNA 投出去以后的迷你控制条；在控制页点了「停止投放」回来时接着电视上的进度播
    val dlnaCast by container.remote.cast.dlna.collectAsStateWithLifecycle()
    LaunchedEffect(media) {
        if (media == null) return@LaunchedEffect
        delay(300)
        container.remote.cast.takeHandback(playbackInfo().fullTitle)?.let { pos ->
            player.seekToSource(pos)
            player.play()
        }
    }
    fun stopCasting() {
        scope.launch {
            val pos = container.remote.cast.dlnaStop()
            container.remote.cast.takeHandback(playbackInfo().fullTitle)
            if (pos != null) player.seekToSource(pos)
            player.play()
        }
    }
    fun castToast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(controls, poked, pb.isPlaying, panel, tvRow, seekPreview) {
        if (controls && pb.isPlaying && panel == null && seekPreview == null) {
            delay(if (isTv) 4_000 else 3_000)
            controls = false
            tvRow = false
        }
    }
    LaunchedEffect(toastAt) {
        if (toast != null) {
            delay(if (toast?.second != null) 5_000 else 1_500)
            toast = null
        }
    }
    LaunchedEffect(seekCommitAt) {
        if (seekCommitAt <= 0) return@LaunchedEffect
        delay((seekCommitAt - now()).coerceAtLeast(0))
        seekPreview?.let { player.seekToSource(it) }
        seekPreview = null
        seekCommitAt = 0
    }
    // ------------------------------------------------------------------ 播放器事件
    val currentSettings by rememberUpdatedState(settings)
    val currentUi by rememberUpdatedState(ui)
    val currentSleep by rememberUpdatedState(sleep)
    DisposableEffect(player) {
        val listener = object : KernelListener {
            override fun onError(message: String, behindLiveWindow: Boolean) {
                if (behindLiveWindow) {
                    player.seekToDefaultPosition()
                    player.prepare()
                    return
                }
                saveNow()
                AppLog.e("Player", "播放出错：${lastMedia?.url.orEmpty()} $message")
                vm.onError(message, player.sourcePosition)
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state != Player.STATE_ENDED) return
                if (currentSleep == 0) {
                    sleep = null
                    showToast("定时关闭：本集已结束")
                    return
                }
                if (currentSettings.autoNext && currentUi.hasNext) vm.onEnded() else {
                    container.appScope.launch { vm.saveProgress(0, 0, finishedEpisode = true) }
                    poke()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isPlaying && player.playbackState == Player.STATE_READY) saveNow()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            val m = lastMedia
            val pos = player.sourcePosition
            val dur = player.sourceDuration.takeIf { it != C.TIME_UNSET } ?: 0L
            if (m != null && !m.live && pos > 0) container.appScope.launch { vm.saveProgress(pos, dur) }
        }
    }
    // 每 5 秒记一次进度
    LaunchedEffect(player) {
        while (true) {
            delay(5_000)
            if (player.isPlaying) saveNow()
        }
    }

    // 连续卡顿检测（S09）：缓冲中且播放位置一直不动满 15 秒，当作这条线路播不了，走换源提示
    LaunchedEffect(player, media) {
        var lastPos = -1L
        var stalledSince = 0L
        var reported = false
        while (true) {
            delay(1_000)
            if (media == null) {
                lastPos = -1L
                stalledSince = 0L
                reported = false
                continue
            }
            val pos = player.sourcePosition
            if (!player.playWhenReady || player.playbackState != Player.STATE_BUFFERING || pos != lastPos) {
                lastPos = pos
                stalledSince = 0L
                reported = false
                continue
            }
            if (stalledSince == 0L) stalledSince = now()
            if (!reported && now() - stalledSince >= 15_000 && currentUi.phase is PlayerPhase.Ready) {
                reported = true
                AppLog.e("Player", "连续卡顿超过 15 秒：$pos")
                vm.onError("连续卡顿超过 15 秒，这条线路可能已经断了", pos)
            }
        }
    }

    // 片尾前 2 分钟预解析下一集（S11）；每集只触发一次
    var prefetchedEpisode by remember(ui.episodeIndex, ui.lineFlag) { mutableStateOf(false) }
    LaunchedEffect(pb.position, pb.duration, ui.hasNext, ui.episodeIndex, ui.lineFlag) {
        if (prefetchedEpisode || !ui.hasNext || pb.duration <= 0) return@LaunchedEffect
        if (pb.duration - pb.position <= 120_000) {
            prefetchedEpisode = true
            vm.prefetchNextEpisode()
        }
    }

    // ------------------------------------------------------------------ 片头片尾、自动连播
    // 去广告规则从列表里认出来的广告段（原视频时间轴）和片头片尾一起排进跳过计划，进度条上也标出来。
    // 「彻底移除」生效后这些分片已经从列表里删掉了，不用再跳
    val adRanges = adState.report?.rangesMs.orEmpty().takeIf { !adState.removed }.orEmpty()
    val plan = SkipLogic.plan(ui.siteSkips, ui.userSkips, pb.duration, adRanges)
    // 规则认出来的、手动标的广告要不要跳：去广告开着，而且这次播放没有暂停。和「跳过片头片尾」的开关互不相干
    val adsOn = ad != null && !adPaused && adPrefs?.enabled == true
    var undone by remember(ui.episodeIndex, ui.lineFlag) { mutableStateOf(setOf<Long>()) }
    var autoNextLeft by remember(ui.episodeIndex) { mutableIntStateOf(-1) }
    var autoNextDismissed by remember(ui.episodeIndex) { mutableStateOf(false) }
    LaunchedEffect(plan, settings.autoSkip, undone, media, adsOn) {
        if (media == null) return@LaunchedEffect
        while (true) {
            delay(500)
            if (!player.isPlaying) continue
            val pos = player.sourcePosition
            val target = SkipLogic.skipTarget(plan, pos, settings.autoSkip, adsOn)
            if (target != null && target !in undone) {
                val from = pos
                player.seekToSource(target)
                val seconds = (target - pos) / 1000
                val what = when {
                    plan.opening != null && target == plan.opening.last + 1 -> "片头"
                    // 进度回跳（撤销、拖动）时区间会重叠，算出来的秒数不对，就只说「广告」
                    plan.isAdEnd(target) -> if (seconds in 1..600) "$seconds 秒广告" else "广告"
                    else -> "广告段"
                }
                showToast("已跳过$what ${formatTime(target)}") {
                    undone = undone + target
                    player.seekToSource(from)
                }
            }
            if (settings.autoNext && ui.hasNext && !autoNextDismissed && autoNextLeft < 0 && SkipLogic.inEnding(plan, pos, duration())) {
                autoNextLeft = 10
            }
        }
    }
    LaunchedEffect(autoNextLeft >= 0) {
        if (autoNextLeft < 0) return@LaunchedEffect
        while (autoNextLeft > 0) {
            delay(1_000)
            if (player.isPlaying) autoNextLeft -= 1
        }
        autoNextLeft = -1
        if (currentUi.hasNext) playEpisode(currentUi.episodeIndex + 1)
    }
    fun cancelAutoNext() {
        autoNextLeft = -1
        autoNextDismissed = true
    }

    // ------------------------------------------------------------------ 电视的焦点
    // 没有面板时回到根（遥控器的按键都从这里分发）；换源提示、解析页、失败页、片尾的「接下来」上有按钮，由它们自己接焦点
    val overlayTakesFocus = ui.autoChange != null || ui.phase is PlayerPhase.Resolving || ui.phase is PlayerPhase.NeedsSniff || ui.phase is PlayerPhase.Failed
    val nextCard = isTv && autoNextLeft >= 0 && ui.hasNext
    LaunchedEffect(panel, tvRow) {
        if (panel == null && tvRow) runCatching { rowFocus.requestFocus() }
    }
    LaunchedEffect(panel, tvRow, overlayTakesFocus, nextCard, dlnaCast == null) {
        if (panel == null && !tvRow && !overlayTakesFocus && !nextCard) runCatching { rootFocus.requestFocus() }
    }
    // 焦点在「接下来」、投屏小条上时，方向键和 OK 归它们的按钮，不当成快进、暂停
    var nextCardFocused by remember { mutableStateOf(false) }
    var castBarFocused by remember { mutableStateOf(false) }
    val castBarFocus = remember { FocusRequester() }
    val nextCardKeys = nextCard && nextCardFocused
    val castBarKeys = isTv && dlnaCast != null && castBarFocused

    SleepTimerEffect(sleepDeadline) {
        if (sleepDeadline != null) {
            player.pause()
            sleep = null
            sleepDeadline = null
            showToast("定时关闭：已暂停")
        }
    }

    // ------------------------------------------------------------------ 系统
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val phone = !isTv && minOf(maxWidth, maxHeight) < 600.dp
        val tabletop = rememberTabletopPosture()
        val portraitLayout = phone && maxHeight > maxWidth && !fullscreen && !pipMode
        val videoPortrait = pb.videoSize.width in 1 until pb.videoSize.height
        OrientationLock(if (!phone) null else if (fullscreen) (if (videoPortrait) null else true) else false)
        ImmersiveMode(!portraitLayout)
        KeepScreenOn(pb.isPlaying || pb.buffering)
        MediaSessionEffect(
            player,
            meta = PlaybackMeta(ui.title, ui.episodeName.takeIf { ui.isVod && it.isNotBlank() }, ui.pic),
            backgroundListen = settings.backgroundListen,
        )
        BackgroundListenEffect(player, settings.backgroundListen)
        // 系统媒体通知需要 Android 13 的通知权限；起播时问一次，拒绝也不影响播放
        val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
        LaunchedEffect(media != null) {
            if (media != null && Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        PipController(player, settings.pip && !settings.backgroundListen && media != null, { pb.aspect }, stepMs)

        // 返回：每次只关最上面一层（面板 › 锁 › 控制层 › 全屏 › 页面）
        var backProgress by remember { mutableFloatStateOf(0f) }
        PredictiveBackHandler(enabled = panel != null) { events ->
            try {
                events.collect { backProgress = it.progress }
                panel = null
            } catch (e: CancellationException) {
                throw e
            } finally {
                backProgress = 0f
            }
        }
        BackHandler(enabled = panel == null && (locked || (isTv && controls && media != null) || tvRow)) {
            when {
                locked -> poke()
                else -> {
                    controls = false
                    tvRow = false
                }
            }
        }
        BackHandler(enabled = panel == null && !locked && phone && fullscreen && fullscreenByUser && !(isTv && controls)) {
            fullscreen = false
            fullscreenByUser = false
        }
        BackHandler(enabled = panel == null && castBarKeys) { rootFocus.requestFocus() }
        BackHandler(enabled = panel == null && nextCardKeys) { cancelAutoNext() }

        val localSubtitle = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) c.getString(0) else null
                        } ?: uri.lastPathSegment.orEmpty()
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                        name to bytes
                    }.getOrNull()
                }
                if (loaded != null && loaded.second.isNotEmpty() && loaded.second.size <= 8 * 1024 * 1024) vm.addLocalSubtitle(loaded.second, loaded.first)
                else Toast.makeText(context, "读不了这个字幕文件", Toast.LENGTH_SHORT).show()
            }
        }
        fun openLocalSubtitle() {
            try {
                localSubtitle.launch(arrayOf("*/*"))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, "这台设备没有文件选择器", Toast.LENGTH_SHORT).show()
            }
        }

        fun openExternal(p: ExternalPlayer?) {
            val m = lastMedia ?: return
            player.pause()
            saveNow()
            if (!ExternalPlayers.open(context, p, m.url, m.headers, m.title)) Toast.makeText(context, "没有找到能播放的应用", Toast.LENGTH_SHORT).show()
        }

        // ------------------------------------------------------------------ 遥控器
        val keyHandler: (androidx.compose.ui.input.key.KeyEvent) -> Boolean = handler@{ event ->
            val native = event.nativeKeyEvent
            val down = event.type == KeyEventType.KeyDown
            val up = event.type == KeyEventType.KeyUp
            val code = native.keyCode
            if (panel != null) {
                if (code == AndroidKeyEvent.KEYCODE_MENU && up) panel = null
                return@handler code == AndroidKeyEvent.KEYCODE_MENU
            }
            if (media == null) return@handler false
            if (locked) {
                if (down) poke()
                return@handler code != AndroidKeyEvent.KEYCODE_BACK
            }
            // 换源提示拿着焦点：方向键和 OK 留给它的三个按钮，不当成快进、暂停
            if (ui.autoChange != null) return@handler false
            if (tvRow) {
                if (code == AndroidKeyEvent.KEYCODE_DPAD_UP) {
                    // 抬起时才收：按下就收的话，抬起那一下会落到下面的分支，当成画面上的「上」再弹出线路面板
                    if (up) tvRow = false
                    poke()
                    return@handler true
                }
                if (code == AndroidKeyEvent.KEYCODE_MENU) {
                    if (up) panel = PlayerPanel.More
                    return@handler true
                }
                if (down) poke()
                return@handler false
            }
            // 投屏小条在画面顶上：按「下」回到画面
            if (castBarKeys && code == AndroidKeyEvent.KEYCODE_DPAD_DOWN) {
                if (up) rootFocus.requestFocus()
                return@handler true
            }
            if ((castBarKeys || nextCardKeys) && code in ButtonKeys) return@handler false
            when (code) {
                AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_DPAD_RIGHT, AndroidKeyEvent.KEYCODE_MEDIA_REWIND, AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                    if (pb.isLive) return@handler false
                    if (down) {
                        val dir = if (code == AndroidKeyEvent.KEYCODE_DPAD_LEFT || code == AndroidKeyEvent.KEYCODE_MEDIA_REWIND) -1 else 1
                        val base = seekPreview ?: player.sourcePosition
                        seekPreview = SeekAccel.clamp(base + dir * SeekAccel.stepMs(stepMs, native.repeatCount), duration())
                        seekCommitAt = 0
                        poke()
                    } else if (up) {
                        seekCommitAt = now() + 1_000
                    }
                    true
                }
                AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER, AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> {
                    if (up) {
                        seekPreview?.let { player.seekToSource(it); seekPreview = null; seekCommitAt = 0 }
                        if (ConfirmKey.toggles(controls, player.isPlaying)) togglePlay()
                        poke()
                    }
                    true
                }
                AndroidKeyEvent.KEYCODE_SPACE, AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                    if (up) {
                        seekPreview?.let { player.seekToSource(it); seekPreview = null; seekCommitAt = 0 }
                        togglePlay()
                        poke()
                    }
                    true
                }
                AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> { if (up) player.play(); true }
                AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> { if (up) player.pause(); true }
                AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                    // 「已跳过片头」还在时，按「上」撤销；投屏时小条挂在顶上，按「上」先到它。线路和画质在功能行里还有
                    if (up) {
                        val undo = toast?.second
                        when {
                            undo != null -> { undo(); toast = null }
                            isTv && dlnaCast != null -> castBarFocus.requestFocus()
                            else -> panel = PlayerPanel.Lines
                        }
                    }
                    true
                }
                AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (up) {
                        if (controls) {
                            tvRow = true
                            poke()
                        } else {
                            panel = if (ui.isVod) PlayerPanel.Episodes else PlayerPanel.Quality
                        }
                    }
                    true
                }
                AndroidKeyEvent.KEYCODE_MENU, AndroidKeyEvent.KEYCODE_SETTINGS -> {
                    if (up) panel = PlayerPanel.More
                    true
                }
                AndroidKeyEvent.KEYCODE_CHANNEL_UP, AndroidKeyEvent.KEYCODE_PAGE_UP, AndroidKeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                    if (up && ui.hasPrevious) playEpisode(ui.episodeIndex - 1)
                    true
                }
                AndroidKeyEvent.KEYCODE_CHANNEL_DOWN, AndroidKeyEvent.KEYCODE_PAGE_DOWN, AndroidKeyEvent.KEYCODE_MEDIA_NEXT -> {
                    if (up && ui.hasNext) playEpisode(ui.episodeIndex + 1)
                    true
                }
                else -> false
            }
        }

        // ------------------------------------------------------------------ 画面 + 手势
        val danmakuPrefs = settings.danmaku
        val subtitleScale = settings.subtitleSize / 100f
        val density = LocalDensity.current
        val video: @Composable (Modifier, Boolean) -> Unit = { modifier, interactive ->
            Box(modifier.background(Color.Black)) {
                PlayerSurface(player, if (kernel == PlaybackKernel.FsPlayer) fsEngine else null, settings.aspect, render, subtitleScale, capture = capture)
                // 画中画、解析中和出错时不画弹幕（出错时画面停在最后一帧，弹幕也会定在那里）
                if (!pipMode && ui.phase is PlayerPhase.Ready) {
                    DanmakuOverlay(
                        ui.danmaku.items, position = { player.sourcePosition }, playing = pb.isPlaying, prefs = danmakuPrefs,
                        topPaddingPx = with(density) { 8.dp.toPx() },
                    )
                }
                if (pb.buffering && media != null) LoadingIndicator(Modifier.align(Alignment.Center).size(56.dp), color = MaterialTheme.colorScheme.primary)
                // 设置 › 问题反馈 › 播放器调试信息（设计稿 S23）
                if (!pipMode) player.exoPlayer?.let { PlayerDebugOverlay(container, it, Modifier.align(Alignment.TopStart)) }
                if (interactive && !isTv) {
                    GestureLayer(
                        locked = locked,
                        onTap = { if (controls && !locked) { controls = false } else poke() },
                        onDoubleTap = { x, w ->
                            when {
                                x < w * 0.3f -> seekBy(-stepMs)
                                x > w * 0.7f -> seekBy(stepMs)
                                else -> togglePlay()
                            }
                        },
                        onLongPress = { if (player.isPlaying) longPressing = true },
                        onRelease = { longPressing = false },
                        onDragStart = { mode ->
                            when (mode) {
                                DragMode.Seek -> player.sourcePosition.toFloat()
                                DragMode.Brightness -> brightness.value
                                DragMode.Volume -> volume.value
                                else -> 0f
                            }
                        },
                        onDrag = { mode, start, fraction ->
                            when (mode) {
                                DragMode.Seek -> if (duration() > 0) seekPreview = SeekAccel.clamp((start + fraction * 120_000f).toLong(), duration())
                                DragMode.Brightness -> { val v = (start - fraction).coerceIn(0f, 1f); brightness.value = v; gestureLevel = true to v }
                                DragMode.Volume -> { val v = (start - fraction).coerceIn(0f, 1f); volume.value = v; gestureLevel = false to v }
                                else -> Unit
                            }
                        },
                        onDragEnd = { mode ->
                            if (mode == DragMode.Seek) {
                                seekPreview?.let { player.seekToSource(it) }
                                seekPreview = null
                            }
                            gestureLevel = null
                        },
                    )
                }
                // 手势与临时提示
                gestureLevel?.let { (isBrightness, v) ->
                    LevelIndicator(if (isBrightness) Icons.Rounded.BrightnessMedium else Icons.AutoMirrored.Rounded.VolumeUp, v, Modifier.align(Alignment.TopCenter).padding(top = 48.dp))
                }
                seekPreview?.let { target ->
                    SeekPreview(
                        target, pb.duration, target - pb.position,
                        seekThumbnail, Modifier.align(Alignment.Center),
                    )
                }
                if (longPressing) Pill("长按 ${formatSpeed(settings.longPressSpeed)} 快进中", Modifier.align(Alignment.TopCenter).padding(top = 56.dp), icon = Icons.Rounded.FastForward)
            }
        }

        val sourceLine = listOf(ui.siteName, ui.lineFlag).filter(String::isNotBlank).joinToString(" / ")
        val panelSubtitle = listOf(ui.title, ui.episodeName.takeIf { ui.episodes.size > 1 }).filterNotNull().filter(String::isNotBlank).joinToString("，")
        val skipInfo = when {
            ui.userSkips.openingEndMs > 0 || ui.userSkips.endingLengthMs > 0 ->
                "你为这部剧设的：" + listOfNotNull(
                    ui.userSkips.openingEndMs.takeIf { it > 0 }?.let { "片头到 ${formatTime(it)}" },
                    ui.userSkips.endingLengthMs.takeIf { it > 0 }?.let { "片尾最后 ${formatTime(it)}" },
                ).joinToString("，")
            plan.opening != null || plan.endingStartMs != null ->
                "站点提供：" + listOfNotNull(
                    plan.opening?.let { "片头 ${formatTime(it.first)}–${formatTime(it.last + 1)}" },
                    plan.endingStartMs?.let { if (pb.duration > 0) "片尾最后 ${formatTime(pb.duration - it)}" else "片尾从 ${formatTime(it)}" },
                ).joinToString("，")
            else -> "这部剧没有片头片尾信息，可以用下面的按钮自己设"
        }

        // ------------------------------------------------------------------ 去广告面板
        // 面板里的一次性状态：换一集就清掉；标记的起点存在这里，关掉面板再看广告也不会丢
        var markStart by remember(ui.episodeIndex, ui.lineFlag) { mutableStateOf<Long?>(null) }
        var adBusy by remember(ui.episodeIndex, ui.lineFlag) { mutableStateOf(false) }
        var adLearned by remember(ui.episodeIndex, ui.lineFlag) { mutableStateOf<Learning.Learned?>(null) }
        var adNotice by remember(ui.episodeIndex, ui.lineFlag) { mutableStateOf<String?>(null) }
        var adProposals by remember(ui.episodeIndex, ui.lineFlag) { mutableStateOf<List<RuleProposal>>(emptyList()) }
        val modelReady by produceState(false) { container.harness.store.state.collect { value = it.activeProfile != null } }
        val adSnapshot = ad?.snapshot() ?: AdSnapshot(
            enabled = adPrefs?.enabled ?: true, mode = adPrefs?.mode ?: AdBlockMode.Skip, paused = false, wanted = false,
            applicable = false, ruleCount = adPrefs?.rules?.size ?: 0,
        )
        val adSummary = AdDoctor.explain(adSnapshot).title

        fun setAdMode(mode: AdBlockMode) {
            scope.launch { container.playerSettings.setAdBlock { it.copy(mode = mode) } }
        }

        fun setAdPaused(paused: Boolean) {
            ad?.setPaused(paused)
            // 「彻底移除」已经把广告从列表里删掉了：要暂停，得换回没删过的列表，从当前位置重开。
            // 取消暂停时如果该删的没删，上面那句对账会自己重开
            if (paused && adState.removed) reopenAdBlock(true)
        }

        /** 存下一条归纳出来（或模型给）的规则并让它生效：「彻底移除」要重新取列表，从当前位置重开；「自动跳过」把看过的列表再分析一遍。 */
        fun saveAdRule(rule: HlsAdRule) {
            adLearned = null
            adProposals = adProposals.filterNot { it.rule == rule }
            scope.launch {
                vm.saveAdRule(rule)
                if (adPrefs?.mode == AdBlockMode.Remove) reopenAdBlock(adPaused) else ad?.reanalyze()
                adNotice = "已保存规则「${rule.name.ifBlank { "未命名" }}」，以后的同类片子会自动去掉。"
            }
        }

        /** 标记广告的第二步：记下这一段，再试着从列表结构里归纳一条规则。 */
        fun finishMark() {
            val start = markStart ?: return
            val end = player.sourcePosition
            markStart = null
            if (end - start < 1_000) {
                adNotice = "标下的这段不到 1 秒，没有记。"
                return
            }
            adLearned = null
            adNotice = null
            adBusy = true
            scope.launch {
                val mark = vm.markAd(start, end)
                adBusy = false
                // 和片头片尾一样按剧记：同一部剧的各集都跳这一段
                val kept = if (mark.saved) "已经记下，这部剧的各集播到这一段都会自动跳过。" else ""
                when (val learning = mark.learning) {
                    is Learning.Learned -> adLearned = learning
                    is Learning.Failed -> adNotice = when (learning.reason) {
                        Learning.Reason.NoPlaylist -> "这个视频不是 m3u8 列表，归纳不出规则。"
                        Learning.Reason.Outside -> "标的位置不在这一集的列表里，没有归纳规则。"
                        Learning.Reason.TooLong -> "标下的这段占了全片的三分之一以上，太长了，没有归纳规则。"
                        Learning.Reason.TooBroad -> "这一段和正片太像：能归纳出的规则会连带去掉正片，所以没有存规则。"
                        Learning.Reason.NoEvidence -> "这一段和正片没有任何可以区分的特征，归纳不出规则。"
                    } + kept
                }
            }
        }

        fun askModel() {
            val session = ad ?: return
            adBusy = true
            adNotice = null
            adProposals = emptyList()
            scope.launch {
                val result = if (vm.ensureAdPlaylist()) container.adBlock.askModel(session, container.harness, player.sourcePosition)
                else Result.failure(IllegalStateException("拿不到这一集的列表"))
                adBusy = false
                result.onSuccess { list ->
                    adProposals = list
                    if (list.isEmpty()) adNotice = "模型没有给出站得住的规则：要么什么都不命中，要么和已经启用的规则一样。"
                }.onFailure { adNotice = "模型没有答上来：${it.message}" }
            }
        }

        val panelContent: @Composable androidx.compose.foundation.layout.ColumnScope.(PlayerPanel) -> Unit = { p ->
            when (p) {
                PlayerPanel.Episodes -> {
                    EpisodesContent(
                        lines = ui.lines, lineFlag = ui.lineFlag, episodes = ui.episodes, current = ui.episodeIndex,
                        onEpisode = ::playEpisode, onLine = { saveNow(); vm.switchLine(it) },
                        skipInfo = skipInfo, autoSkip = settings.autoSkip,
                        onAutoSkip = { v -> scope.launch { container.playerSettings.setAutoSkip(v) } },
                        autoNext = settings.autoNext, onAutoNext = { v -> scope.launch { container.playerSettings.setAutoNext(v) } },
                        onSetOpening = { vm.setOpeningEnd(player.sourcePosition); showToast("片头结束设为 ${formatTime(player.sourcePosition)}") },
                        onSetEnding = { vm.setEndingStart(player.sourcePosition, duration()); showToast("片尾开始设为 ${formatTime(player.sourcePosition)}") },
                        onClearSkips = { vm.clearSkips() },
                    )
                    // 「发现广告」「本次播放关闭」跟着片头片尾走（设计文档 §6）
                    adBlockEntry(adSummary) { panel = PlayerPanel.AdBlock }
                }
                PlayerPanel.Lines -> {
                    LinesContent(
                        lines = ui.lines, lineFlag = ui.lineFlag, onLine = { saveNow(); panel = null; vm.switchLine(it) },
                        urlIndex = ui.urlIndex, urlCount = ui.urlCount, onUrl = null,
                        parseReason = ui.parseReason, parses = ui.parses, chosenParse = ui.chosenParse, stats = stats,
                        onParse = { saveNow(); panel = null; vm.chooseParse(it) },
                    )
                    if (!ui.isVod) adBlockEntry(adSummary) { panel = PlayerPanel.AdBlock }
                }
                PlayerPanel.Quality -> QualityContent(
                    qualities = ui.qualities, qualityIndex = ui.qualityIndex, onQuality = { vm.selectQuality(it) },
                    speed = speed, onSpeed = { speed = it }, longPressSpeed = settings.longPressSpeed,
                    onLongPressSpeed = { v -> scope.launch { container.playerSettings.setLongPressSpeed(v) } },
                    aspect = settings.aspect, onAspect = { a -> scope.launch { container.playerSettings.setAspect(a) } },
                )
                PlayerPanel.Subtitle -> SubtitleContent(
                    tracks = pb.tracks, selection = pb.trackSelection, player = player, onLocalFile = ::openLocalSubtitle,
                    sizePercent = settings.subtitleSize, onSize = { v -> scope.launch { container.playerSettings.setSubtitleSize(v) } },
                    delayMs = settings.subtitleDelayMs, onDelay = { v -> scope.launch { container.playerSettings.setSubtitleDelay(v) } },
                    searchState = ui.subtitleSearch, onSearch = vm::searchSubtitles, onChooseSubtitle = vm::chooseSubtitle,
                    onCloseSearch = vm::closeSubtitleSearch,
                )
                PlayerPanel.Danmaku -> DanmakuContent(
                    state = ui.danmaku, prefs = settings.danmaku,
                    onPrefs = { t -> scope.launch { container.playerSettings.setDanmaku(t) } },
                    onSearch = vm::searchDanmaku, onChoose = vm::chooseDanmaku,
                    onSend = { vm.sendDanmaku(it, player.sourcePosition) },
                )
                PlayerPanel.Info -> MediaInfoContent(
                    tracks = pb.tracks, videoFormat = pb.videoFormat, audioFormat = pb.audioFormat, videoSize = pb.videoSize,
                )
                PlayerPanel.AdBlock -> AdBlockContent(
                    snapshot = adSnapshot, prefs = adPrefs ?: AdBlockPrefs(),
                    marks = ui.userSkips.middles, canMark = vm.canSaveSkips, onRemoveMark = { vm.removeAdMark(it) },
                    markStart = markStart,
                    onMarkStart = {
                        markStart = player.sourcePosition
                        showToast("正在标记广告：广告播完时回到「去广告」按「到这里结束」")
                    },
                    onMarkEnd = ::finishMark, onMarkCancel = { markStart = null },
                    busy = adBusy, learned = adLearned, notice = adNotice,
                    onLearnedSave = { adLearned?.let { saveAdRule(it.rule) } }, onLearnedDrop = { adLearned = null },
                    proposals = adProposals, modelReady = modelReady, onAskModel = ::askModel,
                    onProposal = { p, use -> if (use) saveAdRule(p.rule) else adProposals = adProposals - p },
                    onMode = ::setAdMode, onPause = ::setAdPaused,
                    onConsent = { v ->
                        adProposals = emptyList()
                        scope.launch { container.playerSettings.setAdBlock { it.copy(ai = v) } }
                    },
                )
                PlayerPanel.More -> MoreContent(
                    kernel = kernel, onKernel = ::switchKernel,
                    decoder = decoder, onDecoder = { if (it != decoder) { resumeAt = player.sourcePosition; decoder = it } },
                    render = render, onRender = { render = it },
                    timeStepSec = settings.timeStepSec, onTimeStep = { v -> scope.launch { container.playerSettings.setTimeStep(v) } },
                    passthrough = settings.audioPassthrough,
                    onPassthrough = { v -> resumeAt = player.sourcePosition; scope.launch { container.playerSettings.setAudioPassthrough(v) } },
                    sleep = sleep,
                    onSleep = { v ->
                        sleep = v
                        sleepDeadline = if (v != null && v > 0) now() + v * 60_000L else null
                        showToast(if (v == null) "已关闭定时" else if (v == 0) "本集结束后暂停" else "$v 分钟后暂停")
                    },
                    externalPlayers = remember { ExternalPlayers.installed(context) }, onExternal = ::openExternal,
                )
                PlayerPanel.Cast -> CastPanelContent(
                    container, bridgeInfo,
                    onCasted = { message, next ->
                        panel = null
                        castToast(message)
                        next?.let(open)
                    },
                    onExternal = { p -> panel = null; openExternal(p) },
                )
            }
        }
        val panelTitle = { p: PlayerPanel ->
            when (p) {
                PlayerPanel.Episodes -> "选集"
                PlayerPanel.Lines -> "线路与解析"
                PlayerPanel.Quality -> "画质、倍速与画面"
                PlayerPanel.Subtitle -> "字幕、音轨与画面"
                PlayerPanel.Danmaku -> "弹幕"
                PlayerPanel.Info -> "播放信息"
                PlayerPanel.More -> "更多"
                PlayerPanel.Cast -> "投屏"
                PlayerPanel.AdBlock -> "去广告"
            }
        }
        val hasLines = ui.lines.size > 1 || ui.parseReason != null
        val functions: List<Triple<String, androidx.compose.ui.graphics.vector.ImageVector?, () -> Unit>> = buildList {
            if (ui.isVod) add(Triple("选集", Icons.AutoMirrored.Rounded.PlaylistPlay, { panel = PlayerPanel.Episodes }))
            if (hasLines) add(Triple("线路", Icons.Rounded.Route, { panel = PlayerPanel.Lines }))
            // 去广告：电视的功能行按钮多，入口放在选集面板的「片头片尾」下面；直播、直链播放没有选集面板，才放一个按钮。
            // 手机横屏够宽时也放一个，窄屏走选集面板
            if (media != null && (!ui.isVod || (!isTv && maxWidth >= 760.dp))) {
                add(Triple("去广告", Icons.Rounded.Block, { panel = PlayerPanel.AdBlock }))
            }
            if (isTv && ui.qualities.size > 1) add(Triple("画质", Icons.Rounded.Hd, { panel = PlayerPanel.Quality }))
            // 设计稿 S10：功能按钮上直接显示当前值（字幕选中的语言、音轨）
            val textLabel = currentTrackLabel(pb.tracks, C.TRACK_TYPE_TEXT, "字幕")
            add(Triple(textLabel, Icons.Rounded.Subtitles, { panel = PlayerPanel.Subtitle }))
            if (isTv && pb.tracks.trackCount(C.TRACK_TYPE_AUDIO) > 1) {
                add(Triple(currentTrackLabel(pb.tracks, C.TRACK_TYPE_AUDIO, "音轨"), Icons.AutoMirrored.Rounded.VolumeUp, { panel = PlayerPanel.Subtitle }))
            }
            add(Triple("弹幕", Icons.Rounded.Textsms, { panel = PlayerPanel.Danmaku }))
            add(Triple(formatSpeed(speed), if (isTv) Icons.Rounded.Speed else null, { panel = PlayerPanel.Quality }))
            if (route is VodPlayerRoute) add(Triple("换源", Icons.Rounded.SwapHoriz, { openChangeSource() }))
            if (isTv && media != null) add(Triple("投屏", Icons.Rounded.Cast, { panel = PlayerPanel.Cast }))
            if (isTv) add(Triple("信息", Icons.Rounded.Info, { panel = PlayerPanel.Info }))
            if (isTv) add(Triple("更多", Icons.Rounded.MoreHoriz, { panel = PlayerPanel.More }))
        }

        // 失败页的下一步（按最可能成功排序）
        val failureActions = buildList {
            if (route is VodPlayerRoute) {
                // 设计稿 S11：「换源」写出哪个站点有这一部、画质和集数（用换源缓存，不发新请求）
                val cached = container.changeSource.cached(ui.title, TitleMatcher.yearOf(vm.currentDetail()?.vodYear))
                val pick = cached?.let {
                    CandidateOrder.recommended(CandidateOrder.sort(it.candidates.filter { c -> !c.isCurrent }, CandidateSort.Fastest), ui.episodes.size)
                }
                val detail = if (pick != null) {
                    val quality = when (pick.quality) {
                        4 -> "4K"; 3 -> "1080P"; 2 -> "720P"; 1 -> "标清"; else -> ""
                    }
                    val extra = listOfNotNull(quality.takeIf(String::isNotBlank), "${pick.episodes} 集".takeIf { pick.episodes > 0 }).joinToString("，")
                    "${pick.site.name}有这一部" + if (extra.isNotBlank()) "，$extra" else ""
                } else {
                    "在其它站点搜「${ui.title}」"
                }
                add(FailureAction(FailureIcons.Source, "换源", detail, primary = true) { openChangeSource() })
            }
            val other = ui.lines.firstOrNull { it.flag != ui.lineFlag }
            if (other != null) add(FailureAction(FailureIcons.Line, "换到「${other.flag}」线路", "同站点，${other.episodes.size} 集") { vm.switchLine(other.flag) })
            ui.pageUrl?.let { url ->
                add(FailureAction(FailureIcons.Browser, "用浏览器打开播放页", "在网页里手动播放") {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { Toast.makeText(context, "没有可用的浏览器", Toast.LENGTH_SHORT).show() }
                })
            }
            if (lastMedia != null) add(FailureAction(FailureIcons.External, "用其它播放器打开", "MX Player、Kodi、VLC、Reex") { openExternal(ExternalPlayer.of(settings.externalPlayer)) })
        }

        val overlayPhase: @Composable (Modifier) -> Unit = { m ->
            when (val p = ui.phase) {
                is PlayerPhase.Loading -> Box(m, contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LoadingIndicator(Modifier.size(64.dp), color = MaterialTheme.colorScheme.primary)
                        Text(p.label, color = OnVideoDim, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                    }
                }
                is PlayerPhase.Resolving -> ParseProgressView(
                    p.steps, p.current, sniffing = false, onCancel = back, onSkip = vm::skipStep,
                    onSwitchLine = if (hasLines) ({ panel = PlayerPanel.Lines }) else null,
                    onSwitchSource = if (route is VodPlayerRoute) ({ openChangeSource() }) else null,
                    modifier = m.background(Color.Black), takeFocus = panel == null,
                )
                is PlayerPhase.NeedsSniff -> ParseProgressView(
                    p.steps, p.stepIndex, sniffing = true, onCancel = back, onSkip = vm::skipStep,
                    onSwitchLine = if (hasLines) ({ panel = PlayerPanel.Lines }) else null,
                    onSwitchSource = if (route is VodPlayerRoute) ({ openChangeSource() }) else null,
                    modifier = m.background(Color.Black), takeFocus = panel == null,
                    sniffer = { sm ->
                        WebSniffer(
                            p.pages, p.pageIndex, p.concurrent, sniffer, p.siteClick,
                            onHit = vm::onSniffed, onPageFailed = vm::onSniffPageFailed, modifier = sm, videoCheck = p.videoCheck,
                        )
                    },
                )
                is PlayerPhase.Torrent -> TorrentChooserView(
                    p.t, onSelect = vm::selectTorrentFile, onPlay = vm::playTorrentSelection,
                    onCopyLink = { copyText(context, "种子链接", p.t.link) }, onCancel = back,
                    modifier = m.background(Color.Black),
                )
                is PlayerPhase.Failed -> PlaybackFailedView(
                    p, failureActions, onRetry = vm::retry,
                    onCopyDiagnostics = { copyText(context, "myBox 播放诊断", p.diagnostics) }, onBack = back, modifier = m, takeFocus = panel == null,
                )
                is PlayerPhase.Ready -> Unit
            }
        }

        val rootModifier = Modifier
            .fillMaxSize()
            .focusRequester(rootFocus)
            .onPreviewKeyEvent(keyHandler)
            .backKeyToHandler()
            .focusable()

        if (pipMode) {
            video(Modifier.fillMaxSize(), false)
            return@BoxWithConstraints
        }

        if (castSheet) {
            GlassBottomSheet(onDismissRequest = { castSheet = false }) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                    CastPanelContent(
                        container, bridgeInfo,
                        onCasted = { message, next ->
                            castSheet = false
                            castToast(message)
                            next?.let(open)
                        },
                        onExternal = { p -> castSheet = false; openExternal(p) },
                    )
                }
            }
        }
        // 手机横屏的弹幕输入框（S10）：输入后立即发一条，界面给出结果说明
        if (danmakuInput) {
            DanmakuInputDialog(
                onDismiss = { danmakuInput = false },
                onSend = { text -> vm.sendDanmaku(text, player.sourcePosition); danmakuInput = false },
            )
        }
        // 同名换源（S09）：电视 / 平板右侧面板，手机底部面板
        val changeRoute = route as? VodPlayerRoute
        if (changeSource && changeRoute != null) {
            val d = vm.currentDetail()
            ChangeSourceSheet(
                container, name = ui.title, year = TitleMatcher.yearOf(d?.vodYear),
                siteKey = changeRoute.siteKey, vodId = changeRoute.vodId, current = d,
                // 设计稿 S09：从播放器打开时推荐项要写出「从第 X 集 18:42 接着播」
                record = VodRecord(
                    sourceKey = changeRoute.siteKey, vodId = changeRoute.vodId, updateTime = System.currentTimeMillis(),
                    siteName = ui.siteName, vodName = ui.title, vodPic = ui.pic,
                    flag = ui.lineFlag, episodeIndex = ui.episodeIndex, episodeName = ui.episodeName,
                    positionMs = player.sourcePosition, durationMs = player.sourceDuration.takeIf { it > 0 } ?: 0,
                ),
                onPlay = { cand ->
                    changeSource = false
                    val ep = ui.episodeIndex
                    val idx = if (cand.episodes > 0) ep.coerceAtMost(cand.episodes - 1) else ep
                    val flag = cand.detail?.lines?.firstOrNull()?.flag.orEmpty()
                    replace(
                        VodPlayerRoute(
                            cand.site.key, cand.item.vodId, cand.item.vodName.ifBlank { ui.title },
                            cand.item.vodPic ?: ui.pic, flag, idx,
                            player.sourcePosition.takeIf { it > 0 },
                        ),
                    )
                },
                onDetail = { cand ->
                    changeSource = false
                    // 相近结果先进详情确认；返回还能回到当前播放
                    open(DetailRoute(cand.site.key, cand.item.vodId, cand.item.vodName.ifBlank { ui.title }, cand.item.vodPic ?: ui.pic))
                },
                onDismiss = { changeSource = false },
            )
        }
        val castBar: @Composable (Modifier) -> Unit = { m ->
            dlnaCast?.let { c ->
                CastMiniBar(
                    c, onToggle = { scope.launch { container.remote.cast.dlnaToggle() } }, onStop = ::stopCasting,
                    onExpand = { open(CastControlRoute) }, modifier = m.onFocusChanged { castBarFocused = it.hasFocus }, focus = castBarFocus,
                )
            }
        }

        if (portraitLayout) {
            PortraitPlayer(
                modifier = rootModifier,
                ui = ui, pb = pb, video = video, overlayPhase = overlayPhase, controls = controls,
                showBottomProgress = settings.showBottomProgress,
                onBack = back, onToggle = ::togglePlay, onFullscreen = { fullscreen = true; fullscreenByUser = true },
                onSeek = { player.seekToSource(it) }, onSeekPreview = { seekPreview = it }, seekPreview = seekPreview,
                seekThumbnail = seekThumbnail,
                markers = plan.markers(pb.duration), panelContent = panelContent, onNext = if (ui.hasNext) ({ playEpisode(ui.episodeIndex + 1) }) else null,
                sourceLine = sourceLine, speed = speed, tags = videoTags,
                tagStyle = settings.videoTags.style, tagSize = settings.videoTags.size,
                onCast = if (media != null) ({ castSheet = true }) else null,
                onPerson = { open(SearchQueryRoute(it)) },
                onOpenItem = { item -> (route as? VodPlayerRoute)?.let { open(DetailRoute(it.siteKey, item.vodId, item.vodName, item.vodPic)) } },
            )
            ui.autoChange?.let { prompt ->
                AutoChangeOverlay(prompt, vm::cancelAutoChange, vm::retryLine, vm::changeNow, Modifier.align(Alignment.Center), takeFocus = panel == null)
            }
            castBar(Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
            return@BoxWithConstraints
        }

        val wideDock = maxWidth >= 780.dp
        Box(rootModifier) {
            if (tabletop != null && ui.phase is PlayerPhase.Ready) {
                // 桌面姿态：画面在折痕上方，控制条常驻下半屏
                val hingeDp = with(density) { tabletop.hingeTopPx.toDp() }
                Column(Modifier.fillMaxSize()) {
                    video(Modifier.fillMaxWidth().height(hingeDp), true)
                    // 下半屏是常驻的玻璃控制面板（设计稿 S10 折叠屏「控制条常驻下半屏的玻璃面板」）
                    Column(
                        Modifier.fillMaxSize().background(Color(0xFF101114)).navigationBarsPadding().padding(16.dp)
                            .videoGlass(RoundedCornerShape(32.dp), VideoTint.UltraThin).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(ui.title, color = OnVideo, style = PlayerTitleStyle.copy(fontSize = 22.sp, lineHeight = 28.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (ui.subtitle.isNotBlank()) Text(ui.subtitle, color = OnVideoDim, style = MaterialTheme.typography.bodySmall)
                        VideoTagRow(videoTags, settings.videoTags.style, settings.videoTags.size)
                        SeekBar(pb.position.takeIf { seekPreview == null } ?: seekPreview!!, pb.duration, pb.buffered, plan.markers(pb.duration), { seekPreview = it }, { player.seekToSource(it) })
                        TimeLine(seekPreview ?: pb.position, pb.duration)
                        CenterControls(
                            pb.isPlaying, ::togglePlay, { seekBy(-stepMs) }, { seekBy(stepMs) },
                            if (ui.hasPrevious) ({ playEpisode(ui.episodeIndex - 1) }) else null, if (ui.hasNext) ({ playEpisode(ui.episodeIndex + 1) }) else null,
                            big = true, modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                        Row(Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(8.dp)) { functions.forEach { (l, i, a) -> FunctionButton(l, i, a) } }
                    }
                }
            } else {
                video(Modifier.fillMaxSize(), true)
            }

            // 控制层
            val showControls = controls && media != null && tabletop == null
            // 手机：面板是半透明玻璃，打开时控制层先收起，面板后面只留画面（设计稿 S10 面板屏）
            Fading(showControls && !locked && (isTv || panel == null), Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize()) {
                    ControlScrims()
                    PlayerTopBar(
                        title = ui.title, subtitle = ui.subtitle, source = sourceLine, onBack = back,
                        onPip = if (context.supportsPip()) ({ context.findActivity()?.enterPip(pb.aspect, pb.isPlaying) }) else null,
                        onMore = { panel = PlayerPanel.More },
                        onInfo = { panel = PlayerPanel.Info },
                        onCast = { castSheet = true },
                        modifier = Modifier.align(Alignment.TopCenter).then(if (isTv) Modifier.padding(horizontal = 40.dp, vertical = 20.dp) else Modifier.safeDrawingPadding()),
                        clock = if (isTv || fullscreen) SimpleDateFormat("HH:mm", Locale.ROOT).format(Date()) else null,
                    )
                    // 视频标签：顶栏下方、画面左上角；横向可滚，随控制层淡出
                    VideoTagRow(
                        videoTags, settings.videoTags.style, settings.videoTags.size,
                        Modifier.align(Alignment.TopStart).then(
                            if (isTv) Modifier.padding(start = 44.dp, top = 84.dp)
                            else Modifier.safeDrawingPadding().padding(start = 16.dp, top = 68.dp),
                        ),
                    )
                    if (!isTv) {
                        CenterControls(
                            pb.isPlaying, ::togglePlay, { seekBy(-stepMs) }, { seekBy(stepMs) }, null, null,
                            modifier = Modifier.align(Alignment.Center),
                        )
                        // 设计稿 S10：截图与锁定都放在画面侧边的玻璃圆钮上
                        if (!locked) {
                            LockButton(false, { locked = true; poke() }, Modifier.align(Alignment.CenterStart).safeDrawingPadding().padding(start = 20.dp))
                            VideoGlassButton(
                                Icons.Rounded.PhotoCamera, "截图", ::captureFrame,
                                Modifier.align(Alignment.CenterEnd).safeDrawingPadding().padding(end = 20.dp), size = 52.dp,
                            )
                        }
                    }
                    // 手机：底部控制条是一整块 ultrathin 玻璃（设计稿 S10 `.b7-dock`），进度在上、时间与功能在下
                    Column(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                            .then(
                                if (isTv) Modifier.padding(horizontal = 48.dp, vertical = 27.dp)
                                else Modifier.safeDrawingPadding().padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
                                    .videoGlass(RoundedCornerShape(30.dp), VideoTint.UltraThin).padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 8.dp),
                            ),
                        verticalArrangement = Arrangement.spacedBy(if (isTv) 6.dp else 2.dp),
                    ) {
                        if (!pb.isLive) {
                            // 设计稿 S10 电视屏：焦点停在进度条上时，上方出现预览缩略图
                            if (isTv && seekPreview != null) {
                                TvSeekPreview(
                                    seekPreview!!, pb.duration,
                                    seekPreview!!.toFloat() / pb.duration.coerceAtLeast(1L).toFloat(),
                                    seekThumbnail,
                                )
                            }
                            if (isTv) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PlayPauseButton(pb.isPlaying, ::togglePlay, 48.dp)
                                    Spacer(Modifier.width(16.dp))
                                    Text(formatTime(seekPreview ?: pb.position), color = OnVideo, style = MaterialTheme.typography.labelLarge)
                                    SeekBar(
                                        seekPreview ?: pb.position, pb.duration, pb.buffered, plan.markers(pb.duration),
                                        onSeekPreview = { seekPreview = it; poke() }, onSeek = { player.seekToSource(it) },
                                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp), focused = !tvRow && !nextCardKeys && !castBarKeys,
                                    )
                                    Text(formatTime(pb.duration), color = OnVideo, style = MaterialTheme.typography.labelLarge)
                                }
                            } else {
                                SeekBar(
                                    seekPreview ?: pb.position, pb.duration, pb.buffered, plan.markers(pb.duration),
                                    onSeekPreview = { seekPreview = it; poke() }, onSeek = { player.seekToSource(it) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (isTv) 8.dp else 4.dp)) {
                            if (!isTv) {
                                IconButton(::togglePlay) { Icon(if (pb.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (pb.isPlaying) "暂停" else "播放", tint = OnVideo) }
                                if (ui.hasNext) IconButton({ playEpisode(ui.episodeIndex + 1) }) { Icon(Icons.Rounded.SkipNext, "下一集", tint = OnVideo) }
                                if (!pb.isLive) DockTime(seekPreview ?: pb.position, pb.duration, Modifier.padding(start = 6.dp, end = 10.dp))
                                if (wideDock) {
                                    DanmakuPill({ danmakuInput = true })
                                } else {
                                    IconButton({ danmakuInput = true }) { Icon(Icons.Rounded.Textsms, "发弹幕", tint = OnVideo) }
                                }
                                Spacer(Modifier.weight(1f))
                            }
                            functions.forEachIndexed { i, (label, icon, action) ->
                                FunctionButton(label, icon, { action(); poke() }, if (i == 0) Modifier.focusRequester(rowFocus) else Modifier)
                            }
                            if (!isTv && phone) {
                                IconButton({ fullscreen = false; fullscreenByUser = false }) { Icon(Icons.Rounded.FullscreenExit, "退出全屏", tint = OnVideo) }
                            }
                        }
                        if (isTv) {
                            KeyHints(
                                listOf("◀ ▶" to "快退快进 ${settings.timeStepSec} 秒，按住加速", "OK" to "暂停", "▼" to "功能行", "▲" to if (toast?.second != null) "撤销跳过" else if (dlnaCast != null) "投屏控制" else "线路与画质", "菜单" to "更多面板"),
                                Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }
            }
            // 设置开启后，控制条收起时在画面最底部常驻一条细进度线；拖动画面时跟随预览位置。
            if (settings.showBottomProgress && media != null && tabletop == null && panel == null && !pb.isLive && pb.duration > 0) {
                BottomProgress(
                    visible = !controls,
                    positionMs = seekPreview ?: pb.position,
                    durationMs = pb.duration,
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
                )
            }
            // 锁定后只留锁
            if (locked && controls) {
                LockButton(true, { locked = false; poke() }, Modifier.align(Alignment.CenterStart).padding(start = 24.dp))
            }

            toast?.let { (text, undo) ->
                // 电视的控制条更高，低了会盖住播放按钮和时间
                Pill(
                    text, Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = if (!controls) 32.dp else if (isTv) 180.dp else 140.dp),
                    action = if (undo != null) "撤销" else null, onAction = undo?.let { u -> { u(); toast = null } },
                )
            }
            if (autoNextLeft >= 0 && ui.hasNext) {
                AutoNextCard(
                    ui.episodes[ui.episodeIndex + 1].name, autoNextLeft,
                    onPlayNow = { autoNextLeft = -1; playEpisode(ui.episodeIndex + 1) },
                    onCancel = ::cancelAutoNext,
                    // 电视上控制条的功能行也在右下角，卡片抬到它上面
                    modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp).padding(bottom = if (isTv && controls) 140.dp else 0.dp)
                        .onFocusChanged { nextCardFocused = it.hasFocus },
                    takeFocus = panel == null && !tvRow && !overlayTakesFocus && seekPreview == null,
                )
            }

            castBar(Modifier.align(Alignment.TopCenter).padding(top = if (controls && media != null) 64.dp else 8.dp))
            overlayPhase(Modifier.fillMaxSize())
            // 设计稿 S10：面板打开时左上角常驻动态范围角标（关掉面板随顶栏一起收起）
            if (panel != null) {
                videoTags.firstOrNull { it.groupId == "video-tech" }?.let { tag ->
                    Text(
                        tag.label,
                        Modifier.align(Alignment.TopStart).padding(if (isTv) 48.dp else 24.dp)
                            .background(Color.White, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
                        color = Color(0xFF111111), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            // 自动换源提示（S09）：3 秒倒计时，不随控制层淡出
            ui.autoChange?.let { prompt ->
                AutoChangeOverlay(prompt, vm::cancelAutoChange, vm::retryLine, vm::changeNow, Modifier.align(Alignment.Center), takeFocus = panel == null)
            }
            if (ui.phase !is PlayerPhase.Ready && !isTv) {
                VideoGlassButton(Icons.AutoMirrored.Rounded.ArrowBack, "返回", back, Modifier.safeDrawingPadding().padding(12.dp))
            }

            // 右侧面板
            AnimatedVisibility(
                panel != null, Modifier.align(Alignment.CenterEnd),
                enter = slideInHorizontally { it },
                // 设计稿 2.7：减少动效时拖动中不动，松手只做 150 ms 淡出
                exit = if (reduceMotion) fadeOut(tween(150)) else slideOutHorizontally { it },
            ) {
                val p = panel ?: PlayerPanel.More
                SidePanel(
                    panelTitle(p), panelSubtitle, onClose = { panel = null },
                    modifier = Modifier.graphicsLayer {
                        if (!reduceMotion) {
                            val progress = backProgress.coerceIn(0f, 1f)
                            // 侧面板朝自己所在的一侧移出 60% 宽度并淡出，拖动中略微缩小
                            translationX = size.width * 0.6f * progress
                            alpha = 1f - progress * 0.85f
                            scaleX = 1f - progress * 0.03f
                            scaleY = 1f - progress * 0.03f
                        }
                    },
                ) { panelContent(p) }
            }
        }
    }
}

/** 画面上的按钮拿着焦点时归它们的键；播放键、菜单键、换集键照常归播放器。 */
private val ButtonKeys = setOf(
    AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_DPAD_RIGHT, AndroidKeyEvent.KEYCODE_DPAD_UP, AndroidKeyEvent.KEYCODE_DPAD_DOWN,
    AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER, AndroidKeyEvent.KEYCODE_NUMPAD_ENTER,
)

/** 触摸手势层（设计稿 S10）：单击显隐控制层、双击暂停 / 两侧快退快进、长按倍速、左右滑拖进度、左半屏亮度、右半屏音量。 */
@Composable
private fun GestureLayer(
    locked: Boolean,
    onTap: () -> Unit,
    onDoubleTap: (Float, Float) -> Unit,
    onLongPress: () -> Unit,
    onRelease: () -> Unit,
    onDragStart: (DragMode) -> Float,
    onDrag: (DragMode, Float, Float) -> Unit,
    onDragEnd: (DragMode) -> Unit,
) {
    val tap by rememberUpdatedState(onTap)
    val doubleTap by rememberUpdatedState(onDoubleTap)
    val longPress by rememberUpdatedState(onLongPress)
    val release by rememberUpdatedState(onRelease)
    val dragStart by rememberUpdatedState(onDragStart)
    val drag by rememberUpdatedState(onDrag)
    val dragEnd by rememberUpdatedState(onDragEnd)
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(locked) {
                detectTapGestures(
                    onTap = { tap() },
                    onDoubleTap = if (locked) null else ({ o: Offset -> doubleTap(o.x, size.width.toFloat()) }),
                    onLongPress = if (locked) null else ({ _: Offset -> longPress() }),
                    onPress = {
                        tryAwaitRelease()
                        release()
                    },
                )
            }
            .pointerInput(locked) {
                if (locked) return@pointerInput
                var mode = DragMode.None
                var origin = Offset.Zero
                var total = Offset.Zero
                var start = 0f
                detectDragGestures(
                    onDragStart = { o ->
                        origin = o
                        total = Offset.Zero
                        mode = DragMode.Undecided
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        total += amount
                        if (mode == DragMode.Undecided) {
                            mode = if (abs(total.x) > abs(total.y)) DragMode.Seek else if (origin.x < size.width / 2f) DragMode.Brightness else DragMode.Volume
                            start = dragStart(mode)
                        }
                        val fraction = if (mode == DragMode.Seek) total.x / size.width else total.y / (size.height * 0.8f)
                        drag(mode, start, fraction)
                    },
                    onDragEnd = {
                        dragEnd(mode)
                        mode = DragMode.None
                    },
                    onDragCancel = {
                        dragEnd(mode)
                        mode = DragMode.None
                    },
                )
            },
    )
}

/** 手机竖屏播放页：画面固定在顶部，下方分段按钮切换选集 / 线路 / 字幕 / 弹幕，以及「接下来」卡片。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PortraitPlayer(
    modifier: Modifier,
    ui: PlayerUiState,
    pb: PlaybackState,
    video: @Composable (Modifier, Boolean) -> Unit,
    overlayPhase: @Composable (Modifier) -> Unit,
    controls: Boolean,
    showBottomProgress: Boolean,
    onBack: () -> Unit,
    onToggle: () -> Unit,
    onFullscreen: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekPreview: (Long?) -> Unit,
    seekPreview: Long?,
    /** 拖动进度时的预览帧（取不到为 null，退回文字）。 */
    seekThumbnail: android.graphics.Bitmap? = null,
    markers: List<LongRange>,
    panelContent: @Composable androidx.compose.foundation.layout.ColumnScope.(PlayerPanel) -> Unit,
    onNext: (() -> Unit)?,
    sourceLine: String,
    speed: Float,
    tags: List<VideoTag> = emptyList(),
    tagStyle: VideoTagStyle = VideoTagStyle.Badge,
    tagSize: VideoTagSize = VideoTagSize.Large,
    onCast: (() -> Unit)? = null,
    onPerson: ((String) -> Unit)? = null,
    onOpenItem: ((com.github.mytv.box.tvbox.VodItem) -> Unit)? = null,
) {
    val tabs = buildList {
        if (ui.isVod) add(PlayerPanel.Episodes to "选集")
        add(PlayerPanel.Lines to "线路")
        val multiTracks = pb.tracks.trackCount(C.TRACK_TYPE_AUDIO) > 1 || pb.tracks.trackCount(C.TRACK_TYPE_VIDEO) > 1
        add(PlayerPanel.Subtitle to if (multiTracks) "轨道" else "字幕")
        add(PlayerPanel.Danmaku to "弹幕")
        add(PlayerPanel.Quality to formatSpeed(speed))
        add(PlayerPanel.Info to "信息")
    }
    var tab by rememberSaveable { mutableStateOf(tabs.first().first) }
    val c = MaterialTheme.colorScheme
    // 设计稿 S10 竖屏：画面固定在顶部，下方铺着封面取色的氛围底，选集与「接下来」放在玻璃上
    Box(modifier) {
        AmbientBackdrop(ui.pic, Modifier.fillMaxSize(), AmbientShade.Deep)
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().background(Color.Black).statusBarsPadding().aspectRatio(16f / 9f)) {
                video(Modifier.fillMaxSize(), true)
                if (ui.phase is PlayerPhase.Ready) {
                    Fading(controls, Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize()) {
                            ControlScrims()
                            VideoGlassButton(Icons.AutoMirrored.Rounded.ArrowBack, "返回", onBack, Modifier.align(Alignment.TopStart).padding(10.dp), size = 40.dp, iconSize = 22.dp)
                            onCast?.let { VideoGlassButton(Icons.Rounded.Cast, "投屏", it, Modifier.align(Alignment.TopEnd).padding(10.dp), size = 40.dp, iconSize = 20.dp) }
                            PlayPauseButton(pb.isPlaying, onToggle, 60.dp, Modifier.align(Alignment.Center))
                            VideoTagRow(tags, tagStyle, tagSize, Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 56.dp))
                            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(formatTime(seekPreview ?: pb.position), color = OnVideo, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                SeekBar(seekPreview ?: pb.position, pb.duration, pb.buffered, markers, onSeekPreview, onSeek, Modifier.weight(1f).padding(horizontal = 10.dp))
                                Text(formatTime(pb.duration), color = OnVideoDim, style = MaterialTheme.typography.labelMedium)
                                IconButton(onFullscreen) { Icon(Icons.Rounded.Fullscreen, "全屏", tint = OnVideo) }
                            }
                        }
                    }
                } else {
                    if (ui.phase is PlayerPhase.Loading) overlayPhase(Modifier.fillMaxSize())
                    VideoGlassButton(Icons.AutoMirrored.Rounded.ArrowBack, "返回", onBack, Modifier.align(Alignment.TopStart).padding(10.dp), size = 40.dp, iconSize = 22.dp)
                }
                if (showBottomProgress && ui.phase is PlayerPhase.Ready && !pb.isLive && pb.duration > 0) {
                    BottomProgress(
                        visible = !controls,
                        positionMs = seekPreview ?: pb.position,
                        durationMs = pb.duration,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                seekPreview?.let { target ->
                    SeekPreview(target, pb.duration, target - pb.position, seekThumbnail, Modifier.align(Alignment.Center))
                }
            }
            if (ui.phase !is PlayerPhase.Ready && ui.phase !is PlayerPhase.Loading) {
                overlayPhase(Modifier.fillMaxSize())
                return@Column
            }
            CompositionLocalProvider(LocalPanelInk provides ambientPanelInk(), LocalContentColor provides c.onSurface) {
                Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                    Column(Modifier.padding(start = Space.Page, end = Space.Page, top = 18.dp, bottom = 14.dp)) {
                        MarqueeText(
                            ui.title, color = c.onSurface,
                            style = PlayerTitleStyle.copy(fontSize = 28.sp, lineHeight = 34.sp, shadow = null),
                        )
                        val line = listOf(ui.subtitle, sourceLine).filter(String::isNotBlank).joinToString(" · ")
                        if (line.isNotBlank()) Text(line, color = c.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    // 分段改成一排玻璃胶囊（设计稿 S10 `.seg-pill`），选中项是主色实心
                    Row(Modifier.fillMaxWidth().padding(horizontal = Space.Page), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        tabs.forEach { (p, label) ->
                            val selected = tab == p
                            val shape = RoundedCornerShape(20.dp)
                            Surface(
                                onClick = { tab = p }, shape = shape,
                                color = if (selected) c.primary else Color.Transparent,
                                contentColor = if (selected) c.onPrimary else c.onSurface,
                                modifier = Modifier.weight(1f).height(40.dp).then(if (selected) Modifier else Modifier.glass(shape)),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                                }
                            }
                        }
                    }
                    Column(
                        Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp).fadingBottom(32.dp, top = 14.dp).verticalScroll(rememberScrollState())
                            .padding(horizontal = Space.Page, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (onNext != null && ui.hasNext) {
                            val left = (pb.duration - pb.position).coerceAtLeast(0) / 60_000
                            val shape = RoundedCornerShape(24.dp)
                            Surface(onClick = onNext, shape = shape, color = Color.Transparent, contentColor = c.onSurface, modifier = Modifier.glass(shape)) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    // 设计稿 S10：接下来卡片带封面
                                    if (!ui.pic.isNullOrBlank()) {
                                        AsyncImage(
                                            ui.pic, null, contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(88.dp, 50.dp).clip(RoundedCornerShape(12.dp)),
                                        )
                                        Spacer(Modifier.width(14.dp))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text("接下来", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                                        MarqueeText(ui.episodes[ui.episodeIndex + 1].name, MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        if (pb.duration > 0) Text("本集剩 $left 分钟", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                                    }
                                    Box(
                                        Modifier.size(44.dp).background(c.primaryContainer, RoundedCornerShape(16.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(Icons.Rounded.SkipNext, "下一集", tint = c.onPrimaryContainer) }
                                }
                            }
                        }
                        // 设计稿 S10 竖屏页：演职员与同类推荐
                        if (ui.people.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("演职员", color = c.onSurface, style = SectionTitleStyle)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ui.people.forEach { person ->
                                        val shape = RoundedCornerShape(50)
                                        Surface(
                                            onClick = { onPerson?.invoke(person) }, shape = shape,
                                            color = Color.Transparent, contentColor = c.onSurface, modifier = Modifier.glass(shape),
                                        ) {
                                            Text(person, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                                        }
                                    }
                                }
                            }
                        }
                        if (ui.recommend.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(ui.recommendTitle, color = c.onSurface, style = SectionTitleStyle)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(ui.recommend, key = { it.vodId }) { item ->
                                        VodCard(item, onClick = { onOpenItem?.invoke(item) }, modifier = Modifier.width(104.dp))
                                    }
                                }
                            }
                        }
                        panelContent(tab)
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

/**
 * 手机横屏的弹幕输入框（设计稿 S10）：输入一条立即发送，发完关闭。
 * 收不到实时弹幕接口时由 [PlayerViewModel.sendDanmaku] 在本机显示并说明原因。
 */
@Composable
private fun DanmakuInputDialog(onDismiss: () -> Unit, onSend: (String) -> Unit) {
    var draft by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = GlassDialogShape, color = glassDialogColor()) {
            Column(Modifier.width(360.dp).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("发弹幕", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextField(
                    draft, { draft = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("说点什么…") }, shape = GlassFieldShape, colors = glassFieldColors(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onDismiss, modifier = Modifier.tvFocus(RoundedCornerShape(50))) { Text("取消") }
                    TextButton(enabled = draft.isNotBlank(), onClick = { onSend(draft); onDismiss() }, modifier = Modifier.tvFocus(RoundedCornerShape(50))) { Text("发送") }
                }
            }
        }
    }
}
