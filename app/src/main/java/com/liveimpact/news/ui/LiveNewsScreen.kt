package com.liveimpact.news.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.liveimpact.news.domain.ImpactLevel
import com.liveimpact.news.domain.NewsArticle
import com.liveimpact.news.domain.NewsCategory
import com.liveimpact.news.domain.RefreshInterval
import com.liveimpact.news.domain.SortMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveNewsScreen(
    state: NewsUiState,
    onRefresh: () -> Unit,
    onSelectImpact: (ImpactLevel?) -> Unit,
    onSelectCategory: (NewsCategory) -> Unit,
    onSelectSortMode: (SortMode) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleBookmarksOnly: () -> Unit,
    onToggleBookmark: (String) -> Unit,
    onToggleSpeak: (NewsArticle) -> Unit,
    onOpenArticle: (NewsArticle?) -> Unit,
    onSetRefreshInterval: (RefreshInterval) -> Unit,
    onToggleDarkMode: () -> Unit,
    onToggleHighImpactAlerts: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var showSearch by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Live Impact News",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            LivePulsePill(
                                isRefreshing = state.isRefreshing,
                                interval = state.refreshInterval,
                                secondsRemaining = state.secondsUntilRefresh
                            )
                        }
                        Text(
                            text = formatSyncSubtitle(state),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showSearch = !showSearch }) {
                        Icon(
                            imageVector = if (showSearch) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "Search"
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
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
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

            if (showSearch) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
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
                            val grouped = listOf(ImpactLevel.HIGH, ImpactLevel.MID, ImpactLevel.LOW)
                            grouped.forEach { level ->
                                val sectionItems = articles.filter { it.impactLevel == level }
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
                                            onBookmarkClick = { onToggleBookmark(article.id) },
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
                                    onBookmarkClick = { onToggleBookmark(article.id) },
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
                onBookmarkClick = { onToggleBookmark(article.id) },
                onSpeakClick = { onToggleSpeak(article) },
                onShareClick = { shareArticle(context, article) },
                onOpenExternal = { openUrlInBrowser(context, article.url) }
            )
        }
    }

    if (showSettings) {
        SettingsDialog(
            state = state,
            onDismiss = { showSettings = false },
            onSetRefreshInterval = onSetRefreshInterval,
            onToggleDarkMode = onToggleDarkMode,
            onToggleHighImpactAlerts = onToggleHighImpactAlerts
        )
    }
}

@Composable
private fun LivePulsePill(
    isRefreshing: Boolean,
    interval: RefreshInterval,
    secondsRemaining: Int
) {
    val infiniteTransition = rememberInfiniteTransition(label = "live_pulse")
    val dotColor by infiniteTransition.animateColor(
        initialValue = LiveGreen,
        targetValue = LiveGreen.copy(alpha = 0.25f),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_color"
    )

    Surface(
        color = LiveGreen.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(5.dp))
            val label = when {
                isRefreshing -> "SYNCING"
                interval == RefreshInterval.MANUAL -> "LIVE"
                else -> "LIVE • ${secondsRemaining}s"
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = LiveGreen
            )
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
        listOf(
            NewsCategory.ALL,
            NewsCategory.WORLD,
            NewsCategory.MARKETS,
            NewsCategory.TECH,
            NewsCategory.POLITICS
        ).forEach { category ->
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
    val bg = impactContainerColor(level, darkTheme)
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp)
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
                    color = accent
                )
            }
            Text(
                text = "$count stories",
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
        }
    }
}

@Composable
private fun ImpactBars(level: ImpactLevel, accent: Color) {
    val filled = level.priority
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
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
    val container = impactContainerColor(article.impactLevel, darkTheme)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp)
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
                                color = accent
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
                    fontWeight = FontWeight.SemiBold,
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
                            contentDescription = "Listen",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isSpeaking) "Stop" else "Listen")
                    }
                    IconButton(onClick = onBookmarkClick) {
                        Icon(
                            imageVector = if (article.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (article.isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onShareClick) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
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
    val container = impactContainerColor(article.impactLevel, darkTheme)

    Column(
        modifier = Modifier
            .fillMaxWidth()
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
                    color = accent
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
            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    contentDescription = "Listen"
                )
            }
            IconButton(onClick = onBookmarkClick) {
                Icon(
                    imageVector = if (article.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = "Bookmark"
                )
            }
            IconButton(onClick = onShareClick) {
                Icon(Icons.Default.Share, contentDescription = "Share")
            }
        }
    }
}

@Composable
private fun SettingsDialog(
    state: NewsUiState,
    onDismiss: () -> Unit,
    onSetRefreshInterval: (RefreshInterval) -> Unit,
    onToggleDarkMode: () -> Unit,
    onToggleHighImpactAlerts: (Boolean) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Live News Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Auto-Refresh Interval",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RefreshInterval.entries.forEach { interval ->
                        FilterChip(
                            selected = state.refreshInterval == interval,
                            onClick = { onSetRefreshInterval(interval) },
                            label = { Text(interval.label) }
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

private fun formatSyncSubtitle(state: NewsUiState): String {
    if (state.lastSyncMillis == 0L) return "Connecting to ${state.totalSources} live feeds…"
    val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    val formatted = timeFormat.format(Date(state.lastSyncMillis))
    return if (state.fromCacheOnly) {
        "Offline cache • Last synced $formatted"
    } else {
        "Updated $formatted • ${state.syncedSources}/${state.totalSources} sources"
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
    val clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(publishedAtMillis))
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
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    context.startActivity(intent)
}
