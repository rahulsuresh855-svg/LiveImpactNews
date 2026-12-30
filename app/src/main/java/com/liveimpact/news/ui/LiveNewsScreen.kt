package com.liveimpact.news.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liveimpact.news.LiveImpactApp
import com.liveimpact.news.domain.ImpactLevel
import com.liveimpact.news.domain.MarketAssetType
import com.liveimpact.news.domain.MarketQuote
import com.liveimpact.news.domain.NewsArticle
import com.liveimpact.news.domain.NewsCategory
import com.liveimpact.news.domain.RefreshInterval
import com.liveimpact.news.domain.SortMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val timeSecondFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue() = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
}
private val timeMinuteFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue() = SimpleDateFormat("HH:mm", Locale.getDefault())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveNewsScreen(
    state: NewsUiState,
    countdownSeconds: Int,
    onRefresh: () -> Unit,
    onRefreshMarket: () -> Unit,
    onSelectImpact: (ImpactLevel?) -> Unit,
    onSelectCategory: (NewsCategory) -> Unit,
    onSelectSortMode: (SortMode) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleBookmarksOnly: () -> Unit,
    onToggleBookmark: (NewsArticle) -> Unit,
    onToggleSpeak: (NewsArticle) -> Unit,
    onStartBriefing: () -> Unit,
    onNextBriefing: () -> Unit,
    onPrevBriefing: () -> Unit,
    onStopBriefing: () -> Unit,
    onOpenArticle: (NewsArticle?) -> Unit,
    onSetRefreshInterval: (RefreshInterval) -> Unit,
    onToggleDarkMode: () -> Unit,
    onToggleHighImpactAlerts: (Boolean) -> Unit,
    onToggleLiveNotification: (Boolean) -> Unit,
    onAddCustomFeed: (String, String, NewsCategory) -> Unit,
    onRemoveCustomFeed: (String) -> Unit,
    onDismissBanner: () -> Unit
) {
    val context = LocalContext.current
    val readerRepo = remember(context) {
        (context.applicationContext as LiveImpactApp).readerRepository
    }
    val reducedMotion = rememberReducedMotion()
    val hazeState = remember { HazeState() }
    val listState = rememberLazyListState()

    var showSearch by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showMarketSheet by remember { mutableStateOf(false) }
    var pendingHttpUrl by remember { mutableStateOf<String?>(null) }
    val searchFocusRequester = remember { FocusRequester() }
    val hasModalOpen = showSettings || showMarketSheet || state.selectedArticle != null || pendingHttpUrl != null

    LaunchedEffect(showSearch) {
        if (showSearch && state.searchQuery.isEmpty()) {
            searchFocusRequester.requestFocus()
        }
    }

    val navItems = remember {
        listOf(
            FloatingNavItem("feed", "Home", Icons.Default.Home),
            FloatingNavItem("markets", "Markets", Icons.AutoMirrored.Filled.ShowChart),
            FloatingNavItem("saved", "Saved", Icons.Default.Bookmark),
            FloatingNavItem("search", "Search", Icons.Default.Search)
        )
    }
    val selectedNavId = when {
        showMarketSheet -> "markets"
        state.bookmarksOnly -> "saved"
        showSearch -> "search"
        else -> "feed"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .liquidGlassBackdropBlur(active = hasModalOpen, reducedMotion = reducedMotion)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Live Impact",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                BlinkingGreenLight(
                                    isRefreshing = state.isRefreshing,
                                    reducedMotion = reducedMotion,
                                    onClick = onRefresh
                                )
                            }
                            Text(
                                text = formatSyncSubtitle(state, countdownSeconds),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        LiquidGlassSurface(
                            darkTheme = state.isDarkMode,
                            tier = LiquidGlassTier.CHROME,
                            shape = RoundedCornerShape(LiquidGlassTokens.CornerPill),
                            hazeState = hazeState
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        if (state.isBriefingActive) onStopBriefing() else onStartBriefing()
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (state.isBriefingActive) Icons.Default.Stop else Icons.Default.Headphones,
                                        contentDescription = if (state.isBriefingActive) "Stop audio briefing" else "Play high impact audio briefing",
                                        tint = if (state.isBriefingActive) LiveGreen else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (showSearch) {
                                            showSearch = false
                                            onSearchQueryChange("")
                                        } else {
                                            showSearch = true
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (showSearch) Icons.Default.Close else Icons.Default.Search,
                                        contentDescription = if (showSearch) "Close search" else "Search news",
                                        tint = if (state.isDarkMode) DarkIconTint else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Box {
                                    IconButton(onClick = { showSortMenu = true }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Sort,
                                            contentDescription = "Sort and filter mode",
                                            tint = if (state.isDarkMode) DarkIconTint else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showSortMenu,
                                        onDismissRequest = { showSortMenu = false },
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        SortMode.entries.forEach { mode ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = mode.label,
                                                        fontWeight = if (mode == state.sortMode) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                },
                                                colors = MenuDefaults.itemColors(
                                                    textColor = MaterialTheme.colorScheme.onSurface
                                                ),
                                                onClick = {
                                                    onSelectSortMode(mode)
                                                    showSortMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                                IconButton(onClick = { showSettings = true }) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = "Settings and sources",
                                        tint = if (state.isDarkMode) DarkIconTint else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                    AnimatedVisibility(
                        visible = state.isRefreshing,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .height(2.dp)
                                .clip(CircleShape)
                        )
                    }
                }
            },
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (state.isBriefingActive && state.briefingQueue.isNotEmpty()) {
                        val current = state.briefingQueue.getOrNull(state.briefingIndex)
                        if (current != null) {
                            BriefingMiniPlayer(
                                article = current,
                                index = state.briefingIndex,
                                total = state.briefingQueue.size,
                                darkTheme = state.isDarkMode,
                                hazeState = hazeState,
                                onPrev = onPrevBriefing,
                                onNext = onNextBriefing,
                                onStop = onStopBriefing
                            )
                        }
                    }
                    FloatingGlassNavBar(
                        items = navItems,
                        selectedId = selectedNavId,
                        onSelect = { id ->
                            when (id) {
                                "feed" -> {
                                    showMarketSheet = false
                                    if (state.bookmarksOnly) onToggleBookmarksOnly()
                                    if (showSearch) {
                                        showSearch = false
                                        onSearchQueryChange("")
                                    }
                                }
                                "markets" -> showMarketSheet = true
                                "saved" -> {
                                    showMarketSheet = false
                                    onToggleBookmarksOnly()
                                }
                                "search" -> {
                                    showMarketSheet = false
                                    if (showSearch) {
                                        showSearch = false
                                        onSearchQueryChange("")
                                    } else {
                                        showSearch = true
                                    }
                                }
                            }
                        },
                        darkTheme = state.isDarkMode,
                        hazeState = hazeState
                    )
                }
            }
        ) { paddingValues ->
            LiquidGlassBackdrop(
                darkTheme = state.isDarkMode,
                modifier = Modifier
                    .fillMaxSize()
                    .haze(state = hazeState)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = paddingValues.calculateTopPadding())
                ) {
                    AnimatedVisibility(
                        visible = state.statusBannerMessage != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        state.statusBannerMessage?.let { msg ->
                            LiquidGlassSurface(
                                darkTheme = state.isDarkMode,
                                tier = LiquidGlassTier.ELEVATED,
                                shape = RoundedCornerShape(LiquidGlassTokens.CornerControl),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onDismissBanner) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showSearch,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        LiquidGlassSurface(
                            darkTheme = state.isDarkMode,
                            tier = LiquidGlassTier.CHROME,
                            shape = RoundedCornerShape(LiquidGlassTokens.CornerControl),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            OutlinedTextField(
                                value = state.searchQuery,
                                onValueChange = onSearchQueryChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(searchFocusRequester),
                                placeholder = {
                                    Text(
                                        text = "Search headlines, sources, or topics…",
                                        color = if (state.isDarkMode) DarkPlaceholderText else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    cursorColor = MaterialTheme.colorScheme.primary,
                                    focusedPlaceholderColor = if (state.isDarkMode) DarkPlaceholderText else MaterialTheme.colorScheme.onSurfaceVariant,
                                    unfocusedPlaceholderColor = if (state.isDarkMode) DarkPlaceholderText else MaterialTheme.colorScheme.onSurfaceVariant,
                                    focusedTrailingIconColor = if (state.isDarkMode) DarkIconTint else MaterialTheme.colorScheme.onSurface,
                                    unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent
                                ),
                                trailingIcon = {
                                    if (state.searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { onSearchQueryChange("") }) {
                                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                                        }
                                    }
                                }
                            )
                        }
                    }

                    CategoryFilterRow(
                        selectedCategory = state.selectedCategory,
                        darkTheme = state.isDarkMode,
                        onSelectCategory = onSelectCategory
                    )

                    ImpactSummaryBar(
                        state = state,
                        darkTheme = state.isDarkMode,
                        onSelectImpact = onSelectImpact,
                        onToggleBookmarksOnly = onToggleBookmarksOnly
                    )

                    MarketWatchStrip(
                        quotes = state.marketQuotes,
                        isRefreshing = state.isMarketRefreshing,
                        darkTheme = state.isDarkMode,
                        onOpenAll = { showMarketSheet = true }
                    )

                    val activeRefreshing = state.isRefreshing ||
                        (state.selectedCategory == NewsCategory.MALAYALAM && state.isKeralaRefreshing)
                    PullToRefreshBox(
                        isRefreshing = activeRefreshing,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val articles = state.filteredArticles
                        if (articles.isEmpty()) {
                            EmptyNewsState(
                                isRefreshing = activeRefreshing,
                                onRefresh = onRefresh
                            )
                        } else {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 8.dp,
                                    bottom = 118.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.navigationBarsPadding()
                            ) {
                                if (state.selectedCategory != NewsCategory.MALAYALAM &&
                                    state.sortMode == SortMode.GROUPED_BY_IMPACT &&
                                    state.selectedImpact == null
                                ) {
                                    listOf(ImpactLevel.HIGH, ImpactLevel.MID, ImpactLevel.LOW).forEach { level ->
                                        val sectionItems = state.groupedArticles[level].orEmpty()
                                        if (sectionItems.isNotEmpty()) {
                                            item(key = "hdr_${level.name}") {
                                                EditorialSectionTitle(
                                                    title = level.label,
                                                    count = sectionItems.size
                                                )
                                            }
                                            items(
                                                items = sectionItems,
                                                key = { it.id }
                                            ) { article ->
                                                NewsArticleCard(
                                                    article = article,
                                                    darkTheme = state.isDarkMode,
                                                    isSpeaking = state.speakingArticleId == article.id,
                                                    readerRepo = readerRepo,
                                                    onClick = { onOpenArticle(article) },
                                                    onBookmarkClick = { onToggleBookmark(article) },
                                                    onSpeakClick = { onToggleSpeak(article) },
                                                    onShareClick = { shareArticle(context, article) }
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    items(
                                        items = articles,
                                        key = { it.id }
                                    ) { article ->
                                        NewsArticleCard(
                                            article = article,
                                            darkTheme = state.isDarkMode,
                                            isSpeaking = state.speakingArticleId == article.id,
                                            readerRepo = readerRepo,
                                            onClick = { onOpenArticle(article) },
                                            onBookmarkClick = { onToggleBookmark(article) },
                                            onSpeakClick = { onToggleSpeak(article) },
                                            onShareClick = { shareArticle(context, article) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    state.selectedArticle?.let { article ->
        InAppArticleReaderDialog(
            article = article,
            darkTheme = state.isDarkMode,
            isSpeaking = state.speakingArticleId == article.id,
            onClose = { onOpenArticle(null) },
            onBookmarkClick = { onToggleBookmark(article) },
            onSpeakClick = { onToggleSpeak(article) },
            onShareClick = { shareArticle(context, article) },
            onOpenExternal = {
                val trimmed = article.url.trim()
                if (trimmed.lowercase(Locale.ROOT).startsWith("http://")) {
                    pendingHttpUrl = trimmed
                } else {
                    openUrlInBrowser(context, trimmed)
                }
            }
        )
    }

    pendingHttpUrl?.let { insecureUrl ->
        AlertDialog(
            onDismissRequest = { pendingHttpUrl = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = if (state.isDarkMode) DarkBodyText else MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Unencrypted HTTP Link") },
            text = {
                Text("This external article uses an unencrypted http:// link instead of HTTPS. Open it in your browser anyway?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingHttpUrl = null
                        openUrlInBrowser(context, insecureUrl)
                    }
                ) {
                    Text("Open Anyway")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingHttpUrl = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            containerColor = glassFillColor(LiquidGlassTier.ELEVATED, state.isDarkMode),
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(
                topStart = LiquidGlassTokens.CornerSheet,
                topEnd = LiquidGlassTokens.CornerSheet
            ),
            scrimColor = Color.Black.copy(alpha = if (state.isDarkMode) 0.56f else 0.30f)
        ) {
            SettingsSheet(
                state = state,
                onDismiss = { showSettings = false },
                onSetRefreshInterval = onSetRefreshInterval,
                onToggleDarkMode = onToggleDarkMode,
                onToggleHighImpactAlerts = onToggleHighImpactAlerts,
                onToggleLiveNotification = onToggleLiveNotification,
                onAddCustomFeed = onAddCustomFeed,
                onRemoveCustomFeed = onRemoveCustomFeed
            )
        }
    }

    if (showMarketSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMarketSheet = false },
            containerColor = glassFillColor(LiquidGlassTier.ELEVATED, state.isDarkMode),
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(
                topStart = LiquidGlassTokens.CornerSheet,
                topEnd = LiquidGlassTokens.CornerSheet
            ),
            scrimColor = Color.Black.copy(alpha = if (state.isDarkMode) 0.56f else 0.30f)
        ) {
            MarketWatchSheet(
                quotes = state.marketQuotes,
                isRefreshing = state.isMarketRefreshing,
                darkTheme = state.isDarkMode,
                onRefresh = onRefreshMarket,
                onFilterNewsByAsset = { keyword ->
                    showMarketSheet = false
                    showSearch = true
                    onSearchQueryChange(keyword)
                }
            )
        }
    }
}

@Composable
private fun BlinkingGreenLight(
    isRefreshing: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit
) {
    val coreColor: Color
    val haloColor: Color
    if (reducedMotion) {
        coreColor = LiveGreen
        haloColor = LiveGreen.copy(alpha = 0.24f)
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "blinking_green_light")
        coreColor = infiniteTransition.animateColor(
            initialValue = LiveGreen,
            targetValue = LiveGreen.copy(alpha = 0.14f),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isRefreshing) 250 else 600),
                repeatMode = RepeatMode.Reverse
            ),
            label = "blink_core"
        ).value
        haloColor = infiniteTransition.animateColor(
            initialValue = LiveGreen.copy(alpha = 0.36f),
            targetValue = LiveGreen.copy(alpha = 0.04f),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isRefreshing) 250 else 600),
                repeatMode = RepeatMode.Reverse
            ),
            label = "blink_halo"
        ).value
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = if (isRefreshing) {
                    "Syncing live news"
                } else {
                    "Live news active, tap to refresh"
                }
            }
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(haloColor)
        )
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(coreColor)
        )
    }
}

@Composable
private fun BriefingMiniPlayer(
    article: NewsArticle,
    index: Int,
    total: Int,
    darkTheme: Boolean,
    hazeState: HazeState,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
    ) {
        LiquidGlassSurface(
            darkTheme = darkTheme,
            tier = LiquidGlassTier.CHROME,
            shape = RoundedCornerShape(LiquidGlassTokens.CornerChrome),
            shadowElevation = 6.dp,
            hazeState = hazeState,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Headphones,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Briefing ${index + 1}/$total • ${article.impactLevel.label}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onPrev, enabled = index > 0) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous briefing story")
                }
                IconButton(onClick = onNext, enabled = index < total - 1) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next briefing story")
                }
                IconButton(onClick = onStop) {
                    Icon(Icons.Default.Stop, contentDescription = "Stop audio briefing")
                }
            }
        }
    }
}

@Composable
private fun ImpactSummaryBar(
    state: NewsUiState,
    darkTheme: Boolean,
    onSelectImpact: (ImpactLevel?) -> Unit,
    onToggleBookmarksOnly: () -> Unit
) {
    val compactPillPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LiquidGlassPill(
            selected = state.selectedImpact == null && !state.bookmarksOnly,
            onClick = {
                onSelectImpact(null)
                if (state.bookmarksOnly) onToggleBookmarksOnly()
            },
            darkTheme = darkTheme,
            paddingValues = compactPillPadding,
            contentDescriptionText = "All stories, ${state.activeTotalCount}"
        ) {
            Text(
                text = "All (${state.activeTotalCount})",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                ),
                fontWeight = FontWeight.SemiBold
            )
        }
        LiquidGlassPill(
            selected = state.selectedImpact == ImpactLevel.HIGH,
            onClick = {
                onSelectImpact(if (state.selectedImpact == ImpactLevel.HIGH) null else ImpactLevel.HIGH)
            },
            darkTheme = darkTheme,
            accentColor = HighImpactColor,
            paddingValues = compactPillPadding,
            contentDescriptionText = "High impact, ${state.highCount}"
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(HighImpactColor)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "High (${state.highCount})",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                ),
                fontWeight = FontWeight.SemiBold
            )
        }
        LiquidGlassPill(
            selected = state.selectedImpact == ImpactLevel.MID,
            onClick = {
                onSelectImpact(if (state.selectedImpact == ImpactLevel.MID) null else ImpactLevel.MID)
            },
            darkTheme = darkTheme,
            accentColor = MidImpactColor,
            paddingValues = compactPillPadding,
            contentDescriptionText = "Mid impact, ${state.midCount}"
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(MidImpactColor)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "Mid (${state.midCount})",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                ),
                fontWeight = FontWeight.SemiBold
            )
        }
        LiquidGlassPill(
            selected = state.selectedImpact == ImpactLevel.LOW,
            onClick = {
                onSelectImpact(if (state.selectedImpact == ImpactLevel.LOW) null else ImpactLevel.LOW)
            },
            darkTheme = darkTheme,
            accentColor = LowImpactColor,
            paddingValues = compactPillPadding,
            contentDescriptionText = "Low impact, ${state.lowCount}"
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(LowImpactColor)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "Low (${state.lowCount})",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                ),
                fontWeight = FontWeight.SemiBold
            )
        }
        LiquidGlassPill(
            selected = state.bookmarksOnly,
            onClick = onToggleBookmarksOnly,
            darkTheme = darkTheme,
            paddingValues = compactPillPadding,
            contentDescriptionText = "Saved stories, ${state.bookmarkCount}"
        ) {
            Icon(
                imageVector = Icons.Default.Bookmark,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Saved (${state.bookmarkCount})",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                ),
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun CategoryFilterRow(
    selectedCategory: NewsCategory,
    darkTheme: Boolean,
    onSelectCategory: (NewsCategory) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 1.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        NewsCategory.entries.forEach { category ->
            val label = if (category == NewsCategory.TECH) "Technology" else category.label
            LiquidGlassPill(
                selected = selectedCategory == category,
                onClick = { onSelectCategory(category) },
                darkTheme = darkTheme,
                paddingValues = PaddingValues(horizontal = 11.dp, vertical = 4.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selectedCategory == category) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun EditorialSectionTitle(
    title: String,
    count: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp)
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium.copy(
                fontFeatureSettings = LiquidGlassTokens.TabularNumerals
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ImpactBars(level: ImpactLevel, accent: Color) {
    val filled = level.priority
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.semantics { contentDescription = "${level.label} indicator" }
    ) {
        for (i in 1..3) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((6 + i * 3).dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(if (i <= filled) accent else accent.copy(alpha = 0.22f))
            )
        }
    }
}

@Composable
private fun NewsArticleCard(
    article: NewsArticle,
    darkTheme: Boolean,
    isSpeaking: Boolean,
    readerRepo: com.liveimpact.news.data.ArticleReaderRepository,
    onClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onSpeakClick: () -> Unit,
    onShareClick: () -> Unit
) {
    val accent = impactAccentColor(article.impactLevel)
    val textColor = impactTextColor(article.impactLevel, darkTheme)
    val container = impactContainerColor(article.impactLevel, darkTheme)
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.985f else 1f,
        animationSpec = GlassMotion.snappy(reducedMotion),
        label = "card_press_scale"
    )

    LiquidGlassSurface(
        darkTheme = darkTheme,
        tier = LiquidGlassTier.CARD,
        shape = RoundedCornerShape(LiquidGlassTokens.CornerCard),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (pressScale != 1f) {
                    Modifier.graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                } else {
                    Modifier
                }
            )
            .clip(RoundedCornerShape(LiquidGlassTokens.CornerCard))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        color = accent,
                        topLeft = Offset.Zero,
                        size = Size(4.dp.toPx(), size.height)
                    )
                }
                .padding(start = 18.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)
        ) {
            if (!article.thumbnailUrl.isNullOrBlank()) {
                KeralaThumbnailImage(
                    url = article.thumbnailUrl,
                    readerRepo = readerRepo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = container,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImpactBars(level = article.impactLevel, accent = accent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${article.impactLevel.label.uppercase(Locale.ROOT)} • ${article.impactScore}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                            ),
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }
                }

                Text(
                    text = formatArticleTime(article.publishedAtMillis),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = article.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    lineHeight = if (article.keralaCategory != null) 24.sp else 22.sp
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = article.summary,
                style = MaterialTheme.typography.bodyMedium.copy(
                    lineHeight = if (article.keralaCategory != null) 22.sp else 20.sp
                ),
                color = if (darkTheme) DarkBodyText else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val categoryDisplay = article.keralaCategory?.label ?: article.category.label
                Text(
                    text = "${article.sourceName} • $categoryDisplay",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onSpeakClick,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = if (isSpeaking) LiveGreen else MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isSpeaking) "Stop listening" else "Listen to story",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isSpeaking) "Stop" else "Listen")
                    }
                IconButton(onClick = onBookmarkClick) {
                    Icon(
                        imageVector = if (article.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = if (article.isBookmarked) "Remove bookmark" else "Bookmark story",
                        tint = when {
                            article.isBookmarked -> MaterialTheme.colorScheme.primary
                            darkTheme -> DarkIconTint
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(onClick = onShareClick) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share story",
                        tint = if (darkTheme) DarkIconTint else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                }
            }
        }
    }
}

@Composable
private fun ArticleDetailSheet(
    article: NewsArticle,
    darkTheme: Boolean,
    isSpeaking: Boolean,
    onBookmarkClick: () -> Unit,
    onSpeakClick: () -> Unit,
    onShareClick: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val accent = impactAccentColor(article.impactLevel)
    val textColor = impactTextColor(article.impactLevel, darkTheme)
    val container = impactContainerColor(article.impactLevel, darkTheme)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 24.dp)
    ) {
        Surface(color = container, shape = RoundedCornerShape(8.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ImpactBars(level = article.impactLevel, accent = accent)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${article.impactLevel.label} (${article.impactScore}/100)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = article.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "${article.sourceName} • ${article.category.label} • ${formatArticleTime(article.publishedAtMillis)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = article.summary,
            style = MaterialTheme.typography.bodyLarge
        )

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Impact Analysis: ${article.impactReason}",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onOpenExternal,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Read Full Story")
            }
            IconButton(onClick = onSpeakClick) {
                Icon(
                    imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (isSpeaking) "Stop listening" else "Listen to story"
                )
            }
            IconButton(onClick = onBookmarkClick) {
                Icon(
                    imageVector = if (article.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (article.isBookmarked) "Remove bookmark" else "Bookmark story"
                )
            }
            IconButton(onClick = onShareClick) {
                Icon(Icons.Default.Share, contentDescription = "Share story")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsSheet(
    state: NewsUiState,
    onDismiss: () -> Unit,
    onSetRefreshInterval: (RefreshInterval) -> Unit,
    onToggleDarkMode: () -> Unit,
    onToggleHighImpactAlerts: (Boolean) -> Unit,
    onToggleLiveNotification: (Boolean) -> Unit,
    onAddCustomFeed: (String, String, NewsCategory) -> Unit,
    onRemoveCustomFeed: (String) -> Unit
) {
    var feedName by remember { mutableStateOf("") }
    var feedUrl by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .navigationBarsPadding()
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Settings & Live Sources",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }

        LiquidGlassSurface(
            darkTheme = state.isDarkMode,
            tier = LiquidGlassTier.CARD,
            shape = RoundedCornerShape(LiquidGlassTokens.CornerCard),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Auto-Refresh Interval",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RefreshInterval.entries.forEach { interval ->
                        LiquidGlassPill(
                            selected = state.refreshInterval == interval,
                            onClick = { onSetRefreshInterval(interval) },
                            darkTheme = state.isDarkMode,
                            paddingValues = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = if (interval == RefreshInterval.NORMAL) "${interval.label} (Rec)" else interval.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        LiquidGlassSurface(
            darkTheme = state.isDarkMode,
            tier = LiquidGlassTier.CARD,
            shape = RoundedCornerShape(LiquidGlassTokens.CornerCard),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Alerts & Appearance",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("High Impact Alerts")
                    }
                    Switch(
                        checked = state.highImpactAlertsEnabled,
                        onCheckedChange = onToggleHighImpactAlerts
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ShowChart,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Live Background Notification")
                            Text(
                                text = "Keep live feed & prices updating while minimized",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = state.isLiveNotificationEnabled,
                        onCheckedChange = onToggleLiveNotification
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = if (state.isDarkMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Dark Glass Theme")
                    }
                    Switch(
                        checked = state.isDarkMode,
                        onCheckedChange = { onToggleDarkMode() }
                    )
                }
            }
        }

        if (state.feedHealth.isNotEmpty()) {
            LiquidGlassSurface(
                darkTheme = state.isDarkMode,
                tier = LiquidGlassTier.CARD,
                shape = RoundedCornerShape(LiquidGlassTokens.CornerCard),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Source Health",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    state.feedHealth.forEach { health ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (health.isOk) LiveGreen else HighImpactColor)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(health.name, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = if (health.isOk) "${health.articleCount} items" else (health.error ?: "Error"),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        LiquidGlassSurface(
            darkTheme = state.isDarkMode,
            tier = LiquidGlassTier.CARD,
            shape = RoundedCornerShape(LiquidGlassTokens.CornerCard),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Custom RSS / Atom Feeds",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                state.customFeeds.forEach { custom ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(custom.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text(
                                custom.url,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onRemoveCustomFeed(custom.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove ${custom.name}")
                        }
                    }
                }

                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    cursorColor = MaterialTheme.colorScheme.primary,
                    focusedLabelColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedLabelColor = if (state.isDarkMode) DarkPlaceholderText else MaterialTheme.colorScheme.onSurfaceVariant,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
                OutlinedTextField(
                    value = feedName,
                    onValueChange = { feedName = it },
                    label = { Text("Source Name") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = feedUrl,
                    onValueChange = { feedUrl = it },
                    label = { Text("RSS / Atom URL (https://...)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onAddCustomFeed(feedName, feedUrl, NewsCategory.GENERAL)
                        feedName = ""
                        feedUrl = ""
                    },
                    enabled = feedUrl.trim().startsWith("https://", ignoreCase = true),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = if (state.isDarkMode) DarkDisabledText else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Live Feed")
                }
            }
        }

        LiquidGlassSurface(
            darkTheme = state.isDarkMode,
            tier = LiquidGlassTier.CARD,
            shape = RoundedCornerShape(LiquidGlassTokens.CornerCard),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = LiveGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Reader Mode & Ad Blocker",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Clean Reader extracts distraction-free editorial text over HTTPS. Web View blocks known ad/tracker domains with JavaScript disabled by default; both can be toggled per article.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LiquidGlassSurface(
            darkTheme = state.isDarkMode,
            tier = LiquidGlassTier.CARD,
            shape = RoundedCornerShape(LiquidGlassTokens.CornerCard),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "About Live Impact News",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Version 1.4.0 • Pure AMOLED editorial news & market monitor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyNewsState(
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (isRefreshing) "Fetching live news…" else "No matching news stories",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (!isRefreshing) {
                Button(onClick = onRefresh) {
                    Text("Refresh Live Feeds")
                }
            }
        }
    }
}

private fun formatSyncSubtitle(state: NewsUiState, countdownSeconds: Int): String {
    if (state.lastSyncMillis == 0L) return "Connecting to ${state.totalSources} live feeds…"
    val formatted = timeSecondFormat.get()?.format(Date(state.lastSyncMillis)).orEmpty()
    return if (state.fromCacheOnly) {
        "Offline cache • Last synced $formatted"
    } else if (state.refreshInterval == RefreshInterval.MANUAL) {
        "Updated $formatted • ${state.syncedSources}/${state.totalSources} sources"
    } else {
        "Updated $formatted • ${state.syncedSources}/${state.totalSources} • ${countdownSeconds}s"
    }
}

private fun formatArticleTime(publishedAtMillis: Long): String {
    val diffMillis = (System.currentTimeMillis() - publishedAtMillis).coerceAtLeast(0L)
    val minutes = diffMillis / 60_000L
    val relative = when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m ago"
        minutes < 1440 -> "${minutes / 60}h ago"
        else -> "${minutes / 1440}d ago"
    }
    val clock = timeMinuteFormat.get()?.format(Date(publishedAtMillis)).orEmpty()
    return "$relative • $clock"
}

private fun shareArticle(context: Context, article: NewsArticle) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
            Intent.EXTRA_TEXT,
            "[${article.impactLevel.label.uppercase(Locale.ROOT)}] ${article.title}\n${article.url}"
        )
    }
    context.startActivity(Intent.createChooser(intent, "Share story"))
}

private fun openUrlInBrowser(context: Context, url: String) {
    try {
        val trimmed = url.trim()
        if (!com.liveimpact.news.domain.ArticleUrlPolicy.isSafeExternalUrl(trimmed)) {
            Toast.makeText(context, "Blocked unsafe link scheme", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed))
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No browser app found to open link", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun MarketWatchStrip(
    quotes: List<MarketQuote>,
    isRefreshing: Boolean,
    darkTheme: Boolean,
    onOpenAll: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 1.dp, bottom = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ShowChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Market Watch",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (isRefreshing) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Updating…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            TextButton(
                onClick = onOpenAll,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "All Markets ›",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (quotes.isEmpty()) {
            Text(
                text = if (isRefreshing) "Loading BTC, XAU/USD, Silver & stocks…" else "Tap All Markets to load live quotes",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 2.dp)
                    .clickable(onClick = onOpenAll)
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quotes.forEach { quote ->
                    val changeColor = marketDeltaColor(quote.isPositive, darkTheme)
                    val changeBg = if (quote.isPositive) {
                        LiveGreen.copy(alpha = 0.14f)
                    } else {
                        HighImpactColor.copy(alpha = 0.14f)
                    }

                    LiquidGlassSurface(
                        darkTheme = darkTheme,
                        tier = LiquidGlassTier.PILL,
                        shape = RoundedCornerShape(LiquidGlassTokens.CornerPill),
                        modifier = Modifier
                            .clip(RoundedCornerShape(LiquidGlassTokens.CornerPill))
                            .clickable(onClick = onOpenAll)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = quote.displaySymbol,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = formatQuotePrice(quote),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(color = changeBg, shape = RoundedCornerShape(LiquidGlassTokens.CornerPill)) {
                                Text(
                                    text = formatChangePercent(quote.changePercent),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = changeColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarketWatchSheet(
    quotes: List<MarketQuote>,
    isRefreshing: Boolean,
    darkTheme: Boolean,
    onRefresh: () -> Unit,
    onFilterNewsByAsset: (String) -> Unit
) {
    var selectedType by remember { mutableStateOf<MarketAssetType?>(null) }
    val filtered = if (selectedType == null) quotes else quotes.filter { it.type == selectedType }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Market Watch",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Live prices • Tap any asset to filter related news",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh market prices")
            }
        }

        if (isRefreshing) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .height(2.dp)
                    .clip(CircleShape)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassPill(
                selected = selectedType == null,
                onClick = { selectedType = null },
                darkTheme = darkTheme
            ) {
                Text(
                    text = "All (${quotes.size})",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                    ),
                    fontWeight = FontWeight.SemiBold
                )
            }
            MarketAssetType.entries.forEach { type ->
                LiquidGlassPill(
                    selected = selectedType == type,
                    onClick = { selectedType = if (selectedType == type) null else type },
                    darkTheme = darkTheme
                ) {
                    Text(
                        text = type.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Text(
                text = "No market quotes loaded yet. Tap refresh to fetch live prices.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp)
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                filtered.forEach { quote ->
                    val changeColor = marketDeltaColor(quote.isPositive, darkTheme)
                    val changeBg = if (quote.isPositive) {
                        LiveGreen.copy(alpha = 0.14f)
                    } else {
                        HighImpactColor.copy(alpha = 0.14f)
                    }

                    LiquidGlassSurface(
                        darkTheme = darkTheme,
                        tier = LiquidGlassTier.CARD,
                        shape = RoundedCornerShape(LiquidGlassTokens.CornerControl),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(LiquidGlassTokens.CornerControl))
                            .clickable { onFilterNewsByAsset(quote.searchKeyword) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = quote.displaySymbol,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = quote.type.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = quote.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatQuotePrice(quote),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                                    ),
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Surface(color = changeBg, shape = RoundedCornerShape(6.dp)) {
                                    val sign = if (quote.isPositive) "+" else ""
                                    Text(
                                        text = "$sign${String.format(Locale.US, "%.2f", quote.changeAmount)} (${formatChangePercent(quote.changePercent)})",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = changeColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatQuotePrice(quote: MarketQuote): String {
    val prefix = when (quote.currency.uppercase(Locale.ROOT)) {
        "USD" -> "$"
        "INR" -> "₹"
        "EUR" -> "€"
        else -> ""
    }
    return when {
        quote.price >= 1000.0 -> "$prefix${String.format(Locale.US, "%,.2f", quote.price)}"
        else -> "$prefix${String.format(Locale.US, "%.2f", quote.price)}"
    }
}

private fun formatChangePercent(pct: Double): String {
    val sign = if (pct >= 0.0) "+" else ""
    return "$sign${String.format(Locale.US, "%.2f", pct)}%"
}

@Composable
private fun KeralaThumbnailImage(
    url: String,
    readerRepo: com.liveimpact.news.data.ArticleReaderRepository,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        bitmap = readerRepo.loadImage(url)
    }
    bitmap?.let { img ->
        Image(
            bitmap = img,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}


