package com.github.mytv.box.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositeKeyHashCode
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import coil3.compose.AsyncImage
import com.github.mytv.box.AppContainer
import com.github.mytv.box.data.CatalogChannelDef
import com.github.mytv.box.data.DiscoverProvider
import com.github.mytv.box.tvbox.Site
import com.github.mytv.box.tvbox.VodClass
import com.github.mytv.box.ui.components.ListTypes
import com.github.mytv.box.ui.components.MarqueeText
import com.github.mytv.box.ui.components.ListWindows
import com.github.mytv.box.ui.components.ShelfRow
import com.github.mytv.box.ui.components.rememberShelfState
import com.github.mytv.box.ui.components.rememberTextWarmer
import com.github.mytv.box.ui.theme.Space
import com.github.mytv.box.ui.theme.ThemedBlock
import com.github.mytv.box.ui.theme.themedItem
import com.github.mytv.box.ui.discover.AiringRow
import com.github.mytv.box.ui.discover.DiscoverFooter
import com.github.mytv.box.ui.discover.DiscoverUiState
import com.github.mytv.box.ui.discover.GenreRow
import com.github.mytv.box.ui.discover.LandscapeRow
import com.github.mytv.box.ui.discover.PosterRow
import com.github.mytv.box.ui.discover.RowSourceTag
import com.github.mytv.box.ui.navigation.DetailRoute
import com.github.mytv.box.ui.navigation.PageFocus
import com.github.mytv.box.ui.navigation.SearchQueryRoute
import com.github.mytv.box.ui.navigation.rememberReturned
import com.github.mytv.box.ui.navigation.returnSpot
import com.github.mytv.box.ui.vod.CardStyle
import com.github.mytv.box.ui.vod.CategoryPane
import com.github.mytv.box.ui.vod.EmptyState
import com.github.mytv.box.ui.vod.HomeSkeleton
import com.github.mytv.box.ui.vod.InlineError
import com.github.mytv.box.ui.vod.OfflineBanner
import com.github.mytv.box.ui.vod.Tone
import com.github.mytv.box.ui.vod.VodCard
import com.github.mytv.box.ui.vod.WarmVodTexts
import com.github.mytv.box.ui.vod.rememberLoadFocus
import com.github.mytv.box.ui.vod.styleOf
import com.github.mytv.box.vod.catalog.CatalogItem
import com.github.mytv.box.vod.catalog.CatalogLayout
import com.github.mytv.box.vod.catalog.boardId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 焦点所在条目：背景大图与左上的片名信息跟着它走。 */
private data class TvFocus(val title: String, val pic: String?, val meta: String, val extra: String?, val desc: String? = null)

private fun CatalogItem.tvFocus(): TvFocus =
    TvFocus(title, backdrop ?: poster, listOfNotNull(metaLine, scoreLabel?.let { "${ratingSource.orEmpty()} $it".trim() }).joinToString(" · "), null, overview)

/**
 * 电视首页（设计稿 S03 电视 / tv.html）：推荐频道从上到下是焦点条目的大字信息、频道行、内容行；
 * 分类频道把 Hero 收起，频道行到最上面。背景大图跟随焦点（停留 300 ms 才换），不再显示时钟。
 * 菜单键呼出切源面板，频道 ± 在最近站点间切换（在 HomeReady 里处理）。保持不透明，不铺氛围底与玻璃。
 */
@Composable
internal fun TvHome(
    container: AppContainer,
    ui: HomeUiState,
    vm: HomeViewModel,
    site: Site,
    open: (NavKey) -> Unit,
    openPanel: (Boolean) -> Unit,
    discover: DiscoverUiState,
    channels: List<HomeChannel>,
    channelId: String,
    onChannel: (String) -> Unit,
    tags: Map<String, String>,
    onTag: (CatalogChannelDef, String) -> Unit,
    actions: CatalogActions,
    siteFocus: SiteFocus,
) {
    val current = channels.firstOrNull { it.id == channelId } ?: HomeChannel.Rec
    // 焦点条目不放进组合状态：每按一下方向键都会变，读它的整页就要跟着重组。换频道、换站点时背景回到第一张
    val focused = remember(site.key, current.id) { MutableStateFlow<TvFocus?>(null) }
    val backdrop = remember(site.key, current.id) { mutableStateOf<TvFocus?>(null) }
    // 每个站点 / 频道各自保留滚动位置（设计稿 S04 撤销切换时回到原位置、S06 分类之间保留各自的滚动位置）
    val listStates = rememberSaveable(saver = ListPositions) { HashMap() }
    val gridStates = rememberSaveable(saver = GridPositions) { HashMap() }
    // 分类筛选面板：默认收起，展开状态本次会话记住（设计稿 S06 电视）
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    val warmer = rememberTextWarmer()
    val type = MaterialTheme.typography
    LaunchedEffect(focused, warmer) {
        focused.collectLatest {
            // 大字信息 300 ms 后才换，趁这段时间在后台把字排好
            if (it != null) launch { warmer.warm(listOf(it)) { f, add -> f.heroTexts(type, add) } }
            delay(300)
            backdrop.value = it
        }
    }
    val context = LocalContext.current
    // 设计稿 S03 电视：焦点停留 300 ms、背景换图后，按当前海报换主题色（真正换色还要等按键停下来，见 MyBoxTheme）
    LaunchedEffect(backdrop) { snapshotFlow { backdrop.value?.pic }.collectLatest { applyCoverSeed(container, context, it) } }
    val rec = current == HomeChannel.Rec
    val returned = rememberReturned()
    // 首次进入（每个站点一次）把焦点放到卡片上；之后在频道行里来回切不再抢焦点，从别的页面返回时也一样。
    // 返回来以后再换的站点不算返回，照样要给
    val enteredSite = remember { site.key }
    var firstFocusDone by remember(site.key) {
        mutableStateOf(if (site.key == enteredSite) !rec || returned else !rec && !siteFocus.knows(site.key))
    }
    DisposableEffect(site.key) { onDispose { siteFocus.leave(site.key) } }
    val view = LocalView.current
    val cardsFocused = remember { booleanArrayOf(false) }
    val continueList = remember(ui.history, ui.ready, ui.hidden) { ui.history.continueWatching(vm::hasSite, ui.hidden) }
    // 只有背景大图和大字信息读它（[TvHeroBackground]、[TvHeroInfo]）：每次焦点停稳都会变，在这里读的话整页都要跟着重组
    val shown = remember(rec, ui.homeItems, ui.wallpaper, backdrop) {
        val first = ui.homeItems.firstOrNull()?.let { TvFocus(it.vodName, it.vodPic, listOfNotNull(it.vodRemarks, it.vodYear).joinToString(" · "), null, it.vodContent) }
        derivedStateOf {
            if (!rec) return@derivedStateOf null
            val item = backdrop.value ?: first ?: return@derivedStateOf ui.wallpaper?.let { TvFocus("", it, "", null) }
            if (item.pic.isNullOrBlank() && ui.wallpaper != null) item.copy(pic = ui.wallpaper) else item
        }
    }
    // 没有 Hero 也没有壁纸时同样用封面取色（优先继续观看的封面），让渐变背景有主题
    val continuePic = continueList.firstOrNull()?.vodPic
    LaunchedEffect(shown, continuePic) {
        if (!rec || ui.wallpaper != null) return@LaunchedEffect
        snapshotFlow { shown.value?.pic == null }.collectLatest { bare -> if (bare) applyCoverSeed(container, context, continuePic) }
    }

    Box(Modifier.fillMaxSize()) {
        if (rec) TvHeroBackground(shown)
        Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 48.dp, top = 27.dp)) {
            // 推荐：焦点条目的大字信息在最上面，频道行在它下面。频道行只能有这一处：分支里各写一份的话，
            // 从推荐切到别的频道时整行重建，焦点跟着丢到侧边导航上
            if (rec) TvHeroInfo(shown, Modifier.height(176.dp))
            ThemedBlock { TvChannelRow(channels, current.id, Modifier.focusRequester(siteFocus.channels), onSelect = onChannel, onManage = { actions.onManage(0) }) }
            OfflineBanner(ui.offline)
            when (current) {
                HomeChannel.Rec -> TvRecContent(
                    ui, vm, site, open, openPanel, discover, continueList,
                    listState = listStates.getOrPut("${site.key}|rec") { LazyListState() },
                    firstFocus = siteFocus.firstCard,
                    tags = tags,
                    onTag = onTag,
                    actions = actions,
                    onFocusItem = { focused.value = it },
                    modifier = Modifier.focusRequester(siteFocus.cards).onFocusChanged { cardsFocused[0] = it.hasFocus },
                )
                is HomeChannel.SiteClass -> TvClassPane(
                    ui, vm, site, current.cls, open, openPanel, gridStates, filtersOpen,
                    onFiltersToggle = { filtersOpen = !filtersOpen },
                )
            }
        }
        // 站点也要算进来：加载得快时 homeLoaded 来不及变成 false，只看它的话换了站点不会重新给焦点
        val hasCards = continueList.isNotEmpty() || ui.homeItems.isNotEmpty()
        LaunchedEffect(site.key, ui.homeLoaded, hasCards) {
            if (firstFocusDone || !ui.homeLoaded && !hasCards) return@LaunchedEffect
            delay(150)
            while (view.isInTouchMode) delay(100)
            val undo = siteFocus.undoHeld.value
            if (undo) snapshotFlow { siteFocus.undoHeld.value }.first { !it }
            // 用户已经自己走到某张卡片上了，不抢。「撤销」放手时也已经落好了。
            // 换回来过的站点例外：两个站点有同一张卡片（继续观看）时焦点会留在它上面，而列表已经滚回原来的位置，卡片在屏幕外
            val settled = cardsFocused[0] && (undo || !siteFocus.knows(site.key))
            if (settled || siteFocus.enter(site.key) || !rec) firstFocusDone = true
        }
    }
}

/**
 * 电视首页换站点前后的焦点。每个站点最后停在哪张卡片都记着，换回去（包括「撤销」）时还给它；
 * 没去过的站点落到第一张卡片，没有第一张卡片（只有榜单）就落到卡片区里的第一项。
 */
@Stable
internal class SiteFocus(private val page: PageFocus?) {
    val firstCard = FocusRequester()
    val cards = FocusRequester()
    val channels = FocusRequester()

    /** 「已切换到… 撤销」正拿着焦点。 */
    val undoHeld = mutableStateOf(false)
    private val left = mutableMapOf<String, CompositeKeyHashCode>()

    fun knows(site: String): Boolean = site in left

    fun leave(site: String) {
        if (!undoHeld.value) page?.last?.let { left[site] = it }
    }

    fun enter(site: String): Boolean =
        left[site]?.let { page?.giveBack(it) } == true ||
            listOf(firstCard, cards).any { runCatching { it.requestFocus() }.getOrDefault(false) }

    /** 「撤销」放手：卡片还没加载出来，就先停在频道行的当前频道上。按「上」进频道行才会落在当前频道（见 [TvChannelRow]）。 */
    fun release(site: String): Boolean =
        enter(site) || runCatching { channels.requestFocus(FocusDirection.Up) }.getOrDefault(false)
}

/** 推荐频道的背景：焦点条目的大图；没有 Hero、也没有壁纸时（或用户在设置里关掉壁纸）是封面取色的渐变，不铺纯表面色（设计稿 S05）。 */
@Composable
private fun TvHeroBackground(shown: State<TvFocus?>) {
    val c = MaterialTheme.colorScheme
    val pic = shown.value?.pic
    if (pic != null) {
        TvBackdrop(pic, c.surface)
    } else {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to c.primaryContainer.copy(alpha = .45f),
                    0.5f to c.tertiaryContainer.copy(alpha = .22f),
                    1f to c.surface,
                ),
            ),
        )
    }
}

/**
 * 设计稿 S03 电视：背景大图铺满全屏，左下两层渐变压暗，内容区不压控件。
 * 底色、大图和两层渐变先合成到一张离屏图层：前面的列表滚动、焦点缩放时整屏每帧都要重画，
 * 不合成的话电视盒子的 GPU 每帧要把全屏填四遍，合成后只贴一张图。
 */
@Composable
private fun TvBackdrop(picture: String, surface: Color) {
    val scrim = remember(surface) {
        listOf(
            Brush.horizontalGradient(0f to surface.copy(alpha = .92f), 0.45f to surface.copy(alpha = .4f), 0.75f to Color.Transparent),
            Brush.verticalGradient(0f to Color.Transparent, 0.3f to Color.Transparent, 0.6f to surface.copy(alpha = .8f), 1f to surface),
        )
    }
    AsyncImage(
        picture, null, contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawRect(surface)
                drawContent()
                scrim.forEach { drawRect(it) }
            },
    )
}

/** 推荐频道顶部：焦点条目的片名、信息与简介（设计稿 S03 电视 hero-info）。 */
@Composable
private fun TvHeroInfo(state: State<TvFocus?>, modifier: Modifier = Modifier) {
    val shown = state.value
    val type = MaterialTheme.typography
    Column(modifier.padding(top = 8.dp).widthIn(max = 560.dp)) {
        if (shown != null) {
            MarqueeText(shown.title, type.heroTitle)
            if (shown.meta.isNotBlank()) Text(shown.meta, style = type.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            if (!shown.desc.isNullOrBlank()) {
                Text(shown.desc, style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
            shown.extra?.let { Text(it, style = type.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp)) }
        }
    }
}

private val Typography.heroTitle: TextStyle get() = displaySmall.copy(fontWeight = FontWeight.Bold)

/** [TvHeroInfo] 里的每段字和样式。简介很长但只露两行，量前面一截就够。 */
private fun TvFocus.heroTexts(type: Typography, add: (String?, TextStyle) -> Unit) {
    add(title, type.heroTitle)
    add(meta, type.titleMedium)
    add(desc?.take(80), type.bodyMedium)
    add(extra, type.titleSmall)
}

/**
 * 频道行（设计稿 S03 电视 `.tv-chan`）：焦点停留 400 ms 才切频道，按左右快速划过时不会一路加载；
 * 选中的频道下面是 20 × 3 dp 主色短条，最后是「频道管理」。
 *
 * 从上下方进来时焦点落在当前频道上，而不是几何上最近的那个：否则从内容行按一下「上」，停 400 ms 整页就被换掉重新加载。
 */
@Composable
private fun TvChannelRow(
    channels: List<HomeChannel>,
    selected: String,
    modifier: Modifier,
    onSelect: (String) -> Unit,
    onManage: () -> Unit,
) {
    val current = remember { FocusRequester() }
    LazyRow(
        modifier.fillMaxWidth().padding(vertical = 4.dp)
            .focusProperties {
                onEnter = {
                    when (requestedFocusDirection) {
                        // 当前频道滚出了屏幕时没有节点可落，保持默认去处
                        FocusDirection.Up, FocusDirection.Down -> runCatching { current.requestFocus() }
                        // 出错页的「重试」按「左」是要去侧栏，见 [skipLeftFromBelow]
                        FocusDirection.Left -> cancelFocusChange()
                    }
                }
            }
            .focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        contentPadding = PaddingValues(horizontal = 4.dp),
    ) {
        items(channels, key = { it.id }, contentType = { ListTypes.Chip }) { ch ->
            val isCurrent = ch.id == selected
            TvChannelTab(ch, isCurrent, if (isCurrent) Modifier.focusRequester(current) else Modifier) { onSelect(ch.id) }
        }
        item(key = "#manage") {
            TvPill(selected = false, onClick = onManage, onFocused = {}) {
                Icon(Icons.Rounded.GridView, "频道管理", Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun TvChannelTab(channel: HomeChannel, selected: Boolean, modifier: Modifier, onSelect: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val isSelected by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    LaunchedEffect(focused) {
        if (focused && !isSelected) {
            delay(400)
            select()
        }
    }
    TvPill(selected = selected, onClick = onSelect, onFocused = { focused = it }, modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(channel.title, fontSize = 16.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
            }
            Spacer(Modifier.height(3.dp))
            Box(
                Modifier.size(20.dp, 3.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
            )
        }
    }
}

/** 频道行里的一项：焦点时是反色药丸（设计稿 S03 电视）。 */
@Composable
private fun TvPill(
    selected: Boolean,
    onClick: () -> Unit,
    onFocused: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    var focused by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick, shape = shape,
        color = if (focused) c.onSurface else Color.Transparent,
        contentColor = when {
            focused -> c.surface
            selected -> c.onSurface
            else -> c.onSurfaceVariant
        },
        modifier = modifier.returnSpot().onFocusChanged {
            focused = it.hasFocus
            onFocused(it.hasFocus)
        },
    ) {
        Box(Modifier.height(44.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { content() }
    }
}

/** 推荐频道的内容行：继续观看、站点推荐、豆瓣榜单（热门电影 / 剧集 / 综艺 / 动漫）、目录内容行与页脚。 */
@Composable
private fun TvRecContent(
    ui: HomeUiState,
    vm: HomeViewModel,
    site: Site,
    open: (NavKey) -> Unit,
    openPanel: (Boolean) -> Unit,
    discover: DiscoverUiState,
    continueList: List<com.github.mytv.box.data.db.VodRecord>,
    listState: LazyListState,
    firstFocus: FocusRequester,
    tags: Map<String, String>,
    onTag: (CatalogChannelDef, String) -> Unit,
    actions: CatalogActions,
    onFocusItem: (TvFocus) -> Unit,
    modifier: Modifier = Modifier,
) {
    val catalogRows = remember(discover.prefs, discover.snapshot) { recCatalogRows(discover, heroIsCatalog = false) }
    val rows = remember(ui.homeItems) { ui.homeItems.chunked(12) }
    val boards = rememberShownBoards(discover, tags)
    val loading = ui.homeLoading && ui.homeItems.isEmpty()
    val follow = rememberLoadFocus(site.key, busy = loading, failed = ui.homeError != null, count = 1, card = firstFocus)
    val retry = { follow.start(); vm.retryHome() }
    when {
        loading -> Box {
            follow.Holder()
            HomeSkeleton(heroHeight = 0)
        }
        // 整页都拿不到内容：电视也显示整页错误，而不是只剩一行错误 + 空推荐（设计稿 S03 / S20）
        ui.homeError != null && ui.homeItems.isEmpty() && continueList.isEmpty() && catalogRows.none { it.hasContent } ->
            Box(Modifier.fillMaxWidth().height(460.dp)) {
                EmptyState(
                    Icons.Rounded.CloudOff, "「${site.name}」首页没加载出来", ui.homeError,
                    tone = Tone.Error,
                    primary = "重试" to retry,
                    secondary = "换个站点" to { openPanel(false) },
                    primaryModifier = Modifier.focusRequester(follow.button),
                )
            }
        else -> LazyColumn(
            modifier.focusRequester(follow.area).fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(top = 12.dp, bottom = 27.dp), verticalArrangement = Arrangement.spacedBy(20.dp),
            cacheWindow = ListWindows.shelves(tv = true),
        ) {
            if (ui.homeError != null) item { InlineError("「${site.name}」首页没加载出来", ui.homeError, retry, Modifier.focusRequester(follow.button)) }
            if (continueList.isNotEmpty()) themedItem(contentType = ListTypes.LandscapeCard) {
                Column {
                    Text("继续观看", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 10.dp))
                    ShelfRow(state = rememberShelfState(280.dp, true), bleed = Space.Page, horizontalArrangement = Arrangement.spacedBy(20.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                        itemsIndexed(continueList, key = { _, r -> r.id }, contentType = { _, _ -> ListTypes.LandscapeCard }) { i, r ->
                            ContinueCard(
                                r, Modifier.width(260.dp), onClick = { resume(open, r) },
                                onLongClick = { open(DetailRoute(r.sourceKey, r.vodId, r.vodName, r.vodPic)) },
                                focusRequester = if (i == 0) firstFocus else null,
                                onFocus = { onFocusItem(TvFocus(r.vodName, r.vodPic, r.siteName, "${recordLine(r)}，继续观看")) },
                            )
                        }
                    }
                }
            }
            rows.forEachIndexed { ri, row ->
                themedItem(key = "row#$ri", contentType = "vodRow") {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
                            Text(if (ri == 0) ui.recTitle ?: "热播推荐" else "更多推荐", style = MaterialTheme.typography.titleMedium)
                            if (ri == 0 && ui.recSource == com.github.mytv.box.data.HomeRec.Source) {
                                Spacer(Modifier.width(8.dp))
                                RowSourceTag(site.name, catalog = false)
                            }
                        }
                        val style = remember(row) { styleOf(row).let { if (it.isList) CardStyle.Default else it } }
                        val w = if (style.ratio >= 1.2f) 260.dp else if (style.isOval) 130.dp else 150.dp
                        WarmVodTexts(row)
                        ShelfRow(state = rememberShelfState(w + 20.dp, true), bleed = Space.Page, horizontalArrangement = Arrangement.spacedBy(20.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
                            itemsIndexed(row, key = { i, it -> "${it.vodId}#$i" }, contentType = { _, _ -> ListTypes.VodCard }) { i, item ->
                                Box(
                                    Modifier.width(w)
                                        .then(if (ri == 0 && i == 0 && continueList.isEmpty()) Modifier.focusRequester(firstFocus) else Modifier)
                                        .onFocusChanged {
                                            if (it.hasFocus) onFocusItem(TvFocus(item.vodName, item.vodPic, listOfNotNull(item.vodRemarks, item.vodYear).joinToString(" · "), null, item.vodContent))
                                        },
                                ) {
                                    VodCard(item, onClick = { openItem(vm, open, site, item, null) }, style = style)
                                }
                            }
                        }
                    }
                }
            }
            boards.forEach { def ->
                themedItem(key = "board:${def.id}", contentType = "board") {
                    DoubanBoardRow(
                        def = def, tag = tags.tagOf(def), board = discover.boards[boardId(def.type, tags.tagOf(def))],
                        tv = true, onTag = { onTag(def, it) }, onItem = actions.onDetail, onMore = actions.onList,
                    )
                }
            }
            catalogRows.forEach { section ->
                themedItem(key = "cat:${section.id}", contentType = section.layout) {
                    val onMore = { actions.onList(section) }
                    val tag: @Composable () -> Unit = { RowSourceTag(sectionSource(section.id), catalog = true) }
                    when (section.layout) {
                        CatalogLayout.Airing -> AiringRow(section, tv = true, onDetail = actions.onDetail, onCalendar = { actions.onCalendar(section) })
                        CatalogLayout.Genre -> GenreRow(section, tv = true, onGenre = actions.onGenre, onMore = { actions.onList(section) })
                        CatalogLayout.Landscape -> LandscapeRow(section, tv = true, onDetail = actions.onDetail, onMore = onMore, tag = tag)
                        else -> PosterRow(section, tv = true, onDetail = actions.onDetail, onMore = onMore, tag = tag)
                    }
                }
            }
            if (ui.homeItems.isEmpty() && ui.homeLoaded && continueList.isEmpty() && catalogRows.none { it.hasContent }) item {
                Box(Modifier.fillMaxWidth().height(300.dp)) {
                    EmptyState(Icons.Rounded.CloudOff, "这个站点没有推荐", "按上键在频道行里选一个分类浏览。", tone = Tone.Neutral)
                }
            }
            if (discover.prefs.enabled) themedItem(key = "footer", contentType = "footer") {
                DiscoverFooter(
                    showTmdb = discover.prefs.providerEnabled(DiscoverProvider.Tmdb),
                    onEdit = { actions.onManage(1) },
                    editLabel = "编辑推荐页",
                )
            }
        }
    }
}

/** 一个分类的网格（电视）：频道条上的站点分类频道。 */
@Composable
private fun TvClassPane(
    ui: HomeUiState,
    vm: HomeViewModel,
    site: Site,
    cls: VodClass,
    open: (NavKey) -> Unit,
    openPanel: (Boolean) -> Unit,
    gridStates: HashMap<String, LazyGridState>,
    filtersOpen: Boolean,
    onFiltersToggle: () -> Unit,
) {
    // 只看分类 id 的话，换到另一个也有这个分类的站点时不会去取，页面一直空着
    val waiting = ui.category(cls.typeId).let { !it.loaded && !it.loading && it.error == null }
    LaunchedEffect(site.key, cls.typeId, waiting) { if (waiting) vm.ensureCategory(cls.typeId) }
    val groups = ui.filters[cls.typeId].orEmpty()
    CategoryPane(
        state = ui.category(cls.typeId),
        groups = groups,
        filterable = groups.isNotEmpty(),
        onFilter = { k, v -> vm.setFilter(cls.typeId, k, v) },
        onReset = { vm.resetFilters(cls.typeId) },
        onLoadMore = { vm.loadMore(cls.typeId) },
        onRetry = { vm.loadCategory(cls.typeId, reset = true) },
        onItem = { openItem(vm, open, site, it, cls) },
        onItemLongClick = { open(SearchQueryRoute(it.vodName)) },
        contentPadding = PaddingValues(top = 12.dp, bottom = 27.dp),
        forceList = if (cls.folder) true else null,
        gridState = gridStates.getOrPut("${site.key}|${cls.typeId}") { LazyGridState() },
        onOtherSites = { openPanel(false) },
        filtersExpanded = filtersOpen,
        onFiltersToggle = onFiltersToggle,
    )
}
