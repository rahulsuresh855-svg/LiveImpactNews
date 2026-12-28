package com.liveimpact.news.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.liveimpact.news.domain.ImpactLevel
import com.liveimpact.news.domain.MarketAssetType
import com.liveimpact.news.domain.MarketQuote
import com.liveimpact.news.domain.NewsArticle
import com.liveimpact.news.domain.NewsCategory
import com.liveimpact.news.domain.RefreshInterval
import com.liveimpact.news.domain.SortMode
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
    var showSearch by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showMarketSheet by remember { mutableStateOf(false) }
    var pendingHttpUrl by remember { mutableStateOf<String?>(null) }
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(showSearch) {
        if (showSearch && state.searchQuery.isEmpty()) {
            searchFocusRequester.requestFocus()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Live Impact",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            BlinkingGreenLight(
                                isRefreshing = state.isRefreshing,
                                onClick = onRefresh
                            )
                        }
                        Text(
                            text = formatSyncSubtitle(state, countdownSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (state.isBriefingActive) onStopBriefing() else onStartBriefing()
                        }
                    ) {
                        Icon(
                            imageVector = if (state.isBriefingActive) Icons.Default.Stop else Icons.Default.Headphones,
                            contentDescription = if (state.isBriefingActive) "Stop audio briefing" else "Play high impact audio briefing",
                            tint = if (state.isBriefingActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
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
                            contentDescription = if (showSearch) "Close search" else "Search news"
                        )
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort mode")
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            SortMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = mode.label,
                                            fontWeight = if (mode == state.sortMode) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        onSelectSortMode(mode)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh now")
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings and sources")
                    }
                }
            )
        },
        bottomBar = {
            if (state.isBriefingActive && state.briefingQueue.isNotEmpty()) {
                val current = state.briefingQueue.getOrNull(state.briefingIndex)
                if (current != null) {
                    BriefingMiniPlayer(
                        article = current,
                        index = state.briefingIndex,
                        total = state.briefingQueue.size,
                        onPrev = onPrevBriefing,
                        onNext = onNextBriefing,
                        onStop = onStopBriefing
                    )
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (state.isRefreshing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            state.statusBannerMessage?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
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

            if (showSearch) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .focusRequester(searchFocusRequester),
                    placeholder = { Text("Search headlines, sources, or topics…") },
                    singleLine = true,
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    }
                )
            }

            ImpactSummaryBar(
                state = state,
                onSelectImpact = onSelectImpact,
                onToggleBookmarksOnly = onToggleBookmarksOnly
            )

            CategoryFilterRow(
                selectedCategory = state.selectedCategory,
                onSelectCategory = onSelectCategory
            )

            MarketWatchStrip(
                quotes = state.marketQuotes,
                isRefreshing = state.isMarketRefreshing,
                darkTheme = state.isDarkMode,
                onOpenAll = { showMarketSheet = true }
            )

            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                val articles = state.filteredArticles
                if (articles.isEmpty()) {
                    EmptyNewsState(
                        isRefreshing = state.isRefreshing,
                        onRefresh = onRefresh
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (state.sortMode == SortMode.GROUPED_BY_IMPACT && state.selectedImpact == null) {
                            listOf(ImpactLevel.HIGH, ImpactLevel.MID, ImpactLevel.LOW).forEach { level ->
                                val sectionItems = state.groupedArticles[level].orEmpty()
                                if (sectionItems.isNotEmpty()) {
                                    item(key = "header_${level.name}") {
                                        ImpactSectionHeader(
                                            level = level,
                                            count = sectionItems.size,
                                            darkTheme = state.isDarkMode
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

    state.selectedArticle?.let { article ->
        ModalBottomSheet(onDismissRequest = { onOpenArticle(null) }) {
            ArticleDetailSheet(
                article = article,
                darkTheme = state.isDarkMode,
                isSpeaking = state.speakingArticleId == article.id,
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
    }

    pendingHttpUrl?.let { insecureUrl ->
        AlertDialog(
            onDismissRequest = { pendingHttpUrl = null },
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
        SettingsDialog(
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

    if (showMarketSheet) {
        ModalBottomSheet(onDismissRequest = { showMarketSheet = false }) {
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
    onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "blinking_green_light")
    val blinkAlpha by infiniteTransition.animateColor(
        initialValue = LiveGreen,
        targetValue = LiveGreen.copy(alpha = 0.08f),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isRefreshing) 250 else 550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "blink_core"
    )
    val haloColor by infiniteTransition.animateColor(
        initialValue = LiveGreen.copy(alpha = 0.35f),
        targetValue = LiveGreen.copy(alpha = 0.02f),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isRefreshing) 250 else 550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "blink_halo"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(22.dp)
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
                .background(blinkAlpha)
        )
    }
}

@Composable
private fun BriefingMiniPlayer(
    article: NewsArticle,
    index: Int,
    total: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit
) {
    Surface(
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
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
                    style = MaterialTheme.typography.labelSmall,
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

@Composable
private fun ImpactSummaryBar(
    state: NewsUiState,
    onSelectImpact: (ImpactLevel?) -> Unit,
    onToggleBookmarksOnly: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = state.selectedImpact == null && !state.bookmarksOnly,
            onClick = {
                onSelectImpact(null)
                if (state.bookmarksOnly) onToggleBookmarksOnly()
            },
            label = { Text("All (${state.allArticles.size})") }
        )
        FilterChip(
            selected = state.selectedImpact == ImpactLevel.HIGH,
            onClick = {
                onSelectImpact(if (state.selectedImpact == ImpactLevel.HIGH) null else ImpactLevel.HIGH)
            },
            label = { Text("High (${state.highCount})") },
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(HighImpactColor)
                )
            }
        )
        FilterChip(
            selected = state.selectedImpact == ImpactLevel.MID,
            onClick = {
                onSelectImpact(if (state.selectedImpact == ImpactLevel.MID) null else ImpactLevel.MID)
            },
            label = { Text("Mid (${state.midCount})") },
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MidImpactColor)
                )
            }
        )
        FilterChip(
            selected = state.selectedImpact == ImpactLevel.LOW,
            onClick = {
                onSelectImpact(if (state.selectedImpact == ImpactLevel.LOW) null else ImpactLevel.LOW)
            },
            label = { Text("Low (${state.lowCount})") },
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(LowImpactColor)
                )
            }
        )
        FilterChip(
            selected = state.bookmarksOnly,
            onClick = onToggleBookmarksOnly,
            label = { Text("Saved (${state.bookmarkCount})") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Bookmark,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        )
    }
}

@Composable
private fun CategoryFilterRow(
    selectedCategory: NewsCategory,
    onSelectCategory: (NewsCategory) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        NewsCategory.entries.forEach { category ->
            FilterChip(
                selected = selectedCategory == category,
                onClick = { onSelectCategory(category) },
                label = { Text(category.label) }
            )
        }
    }
}

@Composable
private fun ImpactSectionHeader(
    level: ImpactLevel,
    count: Int,
    darkTheme: Boolean
) {
    val accent = impactAccentColor(level)
    val textColor = impactTextColor(level, darkTheme)
    val bg = impactContainerColor(level, darkTheme)
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp)
            .semantics { heading() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ImpactBars(level = level, accent = accent)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = level.label.uppercase(Locale.ROOT),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor
                )
            }
            Text(
                text = "$count stories",
                style = MaterialTheme.typography.labelMedium,
                color = textColor
            )
        }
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
    onClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onSpeakClick: () -> Unit,
    onShareClick: () -> Unit
) {
    val accent = impactAccentColor(article.impactLevel)
    val textColor = impactTextColor(article.impactLevel, darkTheme)
    val container = impactContainerColor(article.impactLevel, darkTheme)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        color = accent,
                        topLeft = Offset.Zero,
                        size = Size(5.dp.toPx(), size.height)
                    )
                }
                .padding(start = 17.dp, end = 14.dp, top = 14.dp, bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = container,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ImpactBars(level = article.impactLevel, accent = accent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${article.impactLevel.label.uppercase(Locale.ROOT)} • ${article.impactScore}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }
                }

                Text(
                    text = formatArticleTime(article.publishedAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = article.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = article.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "${article.sourceName} • ${article.category.label} • ${article.impactReason}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onSpeakClick) {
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
                        tint = if (article.isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onShareClick) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share story",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
private fun SettingsDialog(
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings & Live Sources") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Auto-Refresh Interval",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RefreshInterval.entries.forEach { interval ->
                        FilterChip(
                            selected = state.refreshInterval == interval,
                            onClick = { onSetRefreshInterval(interval) },
                            label = {
                                Text(
                                    if (interval == RefreshInterval.NORMAL) "${interval.label} (Rec)" else interval.label
                                )
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("High Impact Alerts")
                    }
                    Switch(
                        checked = state.highImpactAlertsEnabled,
                        onCheckedChange = onToggleHighImpactAlerts
                    )
                }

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
                        Spacer(modifier = Modifier.width(8.dp))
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (state.isDarkMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("AMOLED Dark Mode")
                    }
                    Switch(
                        checked = state.isDarkMode,
                        onCheckedChange = { onToggleDarkMode() }
                    )
                }

                if (state.feedHealth.isNotEmpty()) {
                    HorizontalDivider()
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
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider()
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

                OutlinedTextField(
                    value = feedName,
                    onValueChange = { feedName = it },
                    label = { Text("Source Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = feedUrl,
                    onValueChange = { feedUrl = it },
                    label = { Text("RSS / Atom URL (https://...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onAddCustomFeed(feedName, feedUrl, NewsCategory.GENERAL)
                        feedName = ""
                        feedUrl = ""
                    },
                    enabled = feedUrl.trim().startsWith("https://", ignoreCase = true),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Live Feed")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
private fun EmptyNewsState(
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (isRefreshing) "Fetching live news…" else "No matching news stories",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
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
        val uri = Uri.parse(url.trim())
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "https" && scheme != "http") {
            Toast.makeText(context, "Blocked unsafe link scheme", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, uri)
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
            .padding(top = 4.dp, bottom = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ShowChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Market Watch",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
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
            Text(
                text = "All Markets ›",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenAll)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        if (quotes.isEmpty()) {
            Text(
                text = if (isRefreshing) "Loading BTC, XAU/USD, Silver & stocks…" else "Tap All Markets to load live quotes",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clickable(onClick = onOpenAll)
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quotes.forEach { quote ->
                    val changeColor = if (quote.isPositive) {
                        liveBadgeTextColor(darkTheme)
                    } else {
                        impactTextColor(ImpactLevel.HIGH, darkTheme)
                    }
                    val changeBg = if (quote.isPositive) {
                        LiveGreen.copy(alpha = 0.14f)
                    } else {
                        HighImpactColor.copy(alpha = 0.14f)
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier.clickable(onClick = onOpenAll)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = quote.displaySymbol,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(color = changeBg, shape = RoundedCornerShape(4.dp)) {
                                    Text(
                                        text = formatChangePercent(quote.changePercent),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = changeColor,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = formatQuotePrice(quote),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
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
            .padding(bottom = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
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
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedType == null,
                onClick = { selectedType = null },
                label = { Text("All (${quotes.size})") }
            )
            MarketAssetType.entries.forEach { type ->
                FilterChip(
                    selected = selectedType == type,
                    onClick = { selectedType = if (selectedType == type) null else type },
                    label = { Text(type.label) }
                )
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filtered.forEach { quote ->
                    val changeColor = if (quote.isPositive) {
                        liveBadgeTextColor(darkTheme)
                    } else {
                        impactTextColor(ImpactLevel.HIGH, darkTheme)
                    }
                    val changeBg = if (quote.isPositive) {
                        LiveGreen.copy(alpha = 0.14f)
                    } else {
                        HighImpactColor.copy(alpha = 0.14f)
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onFilterNewsByAsset(quote.searchKeyword) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = quote.type.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = quote.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatQuotePrice(quote),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(color = changeBg, shape = RoundedCornerShape(5.dp)) {
                                    val sign = if (quote.isPositive) "+" else ""
                                    Text(
                                        text = "$sign${String.format(Locale.US, "%.2f", quote.changeAmount)} (${formatChangePercent(quote.changePercent)})",
                                        style = MaterialTheme.typography.labelSmall,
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

