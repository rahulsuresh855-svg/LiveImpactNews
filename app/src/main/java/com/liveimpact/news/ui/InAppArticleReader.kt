package com.liveimpact.news.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.liveimpact.news.LiveImpactApp
import com.liveimpact.news.data.AdBlockEngine
import com.liveimpact.news.data.ArticleReaderRepository
import com.liveimpact.news.data.ReaderLoadResult
import com.liveimpact.news.domain.ArticleBlock
import com.liveimpact.news.domain.ArticleUrlPolicy
import com.liveimpact.news.domain.ExtractedArticle
import com.liveimpact.news.domain.NewsArticle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import java.io.ByteArrayInputStream
import java.util.Locale

private enum class ReaderViewMode {
    CLEAN_READER,
    WEBPAGE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InAppArticleReaderDialog(
    article: NewsArticle,
    darkTheme: Boolean,
    isSpeaking: Boolean,
    onClose: () -> Unit,
    onBookmarkClick: () -> Unit,
    onSpeakClick: () -> Unit,
    onShareClick: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val readerRepo = remember(context) {
        (context.applicationContext as LiveImpactApp).readerRepository
    }

    val cleanUrl = remember(article.url) { article.url.trim() }
    val isAllowedHttps = remember(cleanUrl) { ArticleUrlPolicy.isAllowedInAppUrl(cleanUrl) }

    var viewMode by remember(cleanUrl) { mutableStateOf(ReaderViewMode.CLEAN_READER) }
    var fontSizeSp by remember { mutableIntStateOf(17) }
    var showOverflow by remember { mutableStateOf(false) }

    // Clean Reader state
    var isExtracting by remember(cleanUrl) { mutableStateOf(isAllowedHttps) }
    var extractedArticle by remember(cleanUrl) { mutableStateOf<ExtractedArticle?>(null) }
    var extractError by remember(cleanUrl) { mutableStateOf<String?>(null) }
    var extractTrigger by remember(cleanUrl) { mutableIntStateOf(0) }

    // Webpage mode state
    var webProgress by remember(cleanUrl) { mutableIntStateOf(0) }
    var isWebLoading by remember(cleanUrl) { mutableStateOf(false) }
    var webError by remember(cleanUrl) { mutableStateOf<String?>(null) }
    var jsEnabled by remember(cleanUrl) { mutableStateOf(false) }
    var adBlockEnabled by remember(cleanUrl) { mutableStateOf(true) }
    var blockedCount by remember(cleanUrl) { mutableIntStateOf(0) }
    var webReloadTrigger by remember(cleanUrl) { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val listState = rememberLazyListState()
    val readingProgress by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            if (total <= 1) 0f
            else {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                ((lastVisible + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
            }
        }
    }

    LaunchedEffect(cleanUrl, extractTrigger) {
        if (!isAllowedHttps) {
            isExtracting = false
            return@LaunchedEffect
        }
        isExtracting = true
        extractError = null
        when (
            val res = readerRepo.loadCleanArticle(
                url = cleanUrl,
                fallbackTitle = article.title,
                forceRefresh = extractTrigger > 0
            )
        ) {
            is ReaderLoadResult.Success -> {
                extractedArticle = res.article
                isExtracting = false
            }
            is ReaderLoadResult.Failure -> {
                extractError = res.reason
                isExtracting = false
            }
        }
    }

    val density = LocalDensity.current
    val readerHazeState = remember { HazeState() }
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    val topInset = with(density) { topBarHeightPx.toDp() }
    val showBottomToolbar = isAllowedHttps && (
        (viewMode == ReaderViewMode.CLEAN_READER && extractedArticle != null && !isExtracting) ||
            viewMode == ReaderViewMode.WEBPAGE
        )
    val bottomInset = if (showBottomToolbar) {
        with(density) { bottomBarHeightPx.toDp() }
    } else {
        0.dp
    }

    BackHandler {
        val wv = webViewRef
        if (viewMode == ReaderViewMode.WEBPAGE && wv != null && wv.canGoBack() && webError == null) {
            wv.goBack()
        } else {
            onClose()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(10f)
    ) {
        LiquidGlassBackdrop(
            darkTheme = darkTheme,
            modifier = Modifier
                .fillMaxSize()
                .haze(state = readerHazeState)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topInset, bottom = bottomInset)
            ) {
                when {
                    !isAllowedHttps -> {
                        ArticleFallbackCard(
                            article = article,
                            darkTheme = darkTheme,
                            message = "This article URL (${cleanUrl.substringBefore(":")}://) is not an HTTPS link and was blocked from loading in the in-app reader.",
                            showRetry = false,
                            showWebToggle = false,
                            onRetry = {},
                            onSwitchToWeb = {},
                            onOpenExternal = onOpenExternal
                        )
                    }
                    viewMode == ReaderViewMode.CLEAN_READER -> {
                        if (isExtracting) {
                            ArticleExtractingSkeleton(article = article, darkTheme = darkTheme)
                        } else if (extractedArticle != null) {
                            CleanReaderBody(
                                extracted = extractedArticle!!,
                                sourceName = article.sourceName,
                                darkTheme = darkTheme,
                                fontSizeSp = fontSizeSp,
                                readerRepo = readerRepo,
                                listState = listState,
                                onOpenExternal = onOpenExternal
                            )
                        } else {
                            ArticleFallbackCard(
                                article = article,
                                darkTheme = darkTheme,
                                message = extractError ?: "Unable to extract clean article.",
                                showRetry = true,
                                showWebToggle = true,
                                onRetry = { extractTrigger++ },
                                onSwitchToWeb = {
                                    isWebLoading = true
                                    viewMode = ReaderViewMode.WEBPAGE
                                },
                                onOpenExternal = onOpenExternal
                            )
                        }
                    }
                    else -> {
                        if (webError != null) {
                            ArticleFallbackCard(
                                article = article,
                                darkTheme = darkTheme,
                                message = webError ?: "Unable to load webpage.",
                                showRetry = true,
                                showWebToggle = false,
                                onRetry = {
                                    webError = null
                                    isWebLoading = true
                                    blockedCount = 0
                                    webReloadTrigger++
                                },
                                onSwitchToWeb = {},
                                onOpenExternal = onOpenExternal
                            )
                        } else {
                            SecureArticleWebView(
                                url = cleanUrl,
                                darkTheme = darkTheme,
                                jsEnabled = jsEnabled,
                                adBlockEnabled = adBlockEnabled,
                                reloadTrigger = webReloadTrigger,
                                onProgressChanged = { progress ->
                                    webProgress = progress
                                    isWebLoading = progress < 100
                                },
                                onBlockedRequest = { blockedCount++ },
                                onError = { errMsg ->
                                    isWebLoading = false
                                    webError = errMsg
                                },
                                onWebViewCreated = { webViewRef = it }
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onSizeChanged { topBarHeightPx = it.height }
        ) {
            ReaderTopToolbar(
                article = article,
                darkTheme = darkTheme,
                isAllowedHttps = isAllowedHttps,
                viewMode = viewMode,
                isSpeaking = isSpeaking,
                isExtracting = isExtracting,
                extractedAvailable = extractedArticle != null,
                readingProgress = readingProgress,
                isWebLoading = isWebLoading,
                webProgress = webProgress,
                webError = webError,
                adBlockEnabled = adBlockEnabled,
                blockedCount = blockedCount,
                jsEnabled = jsEnabled,
                fontSizeSp = fontSizeSp,
                showOverflow = showOverflow,
                hazeState = readerHazeState,
                onClose = onClose,
                onToggleViewMode = {
                    viewMode = if (viewMode == ReaderViewMode.CLEAN_READER) {
                        isWebLoading = true
                        ReaderViewMode.WEBPAGE
                    } else {
                        ReaderViewMode.CLEAN_READER
                    }
                },
                onSpeakClick = onSpeakClick,
                onBookmarkClick = onBookmarkClick,
                onToggleOverflow = { showOverflow = it },
                onDecreaseFont = { fontSizeSp = (fontSizeSp - 2).coerceAtLeast(14) },
                onIncreaseFont = { fontSizeSp = (fontSizeSp + 2).coerceAtMost(24) },
                onToggleAdBlock = {
                    adBlockEnabled = !adBlockEnabled
                    blockedCount = 0
                    webError = null
                    webReloadTrigger++
                },
                onToggleJs = {
                    jsEnabled = !jsEnabled
                    webError = null
                    webReloadTrigger++
                },
                onReload = {
                    if (viewMode == ReaderViewMode.CLEAN_READER) {
                        extractTrigger++
                    } else {
                        webError = null
                        blockedCount = 0
                        webReloadTrigger++
                    }
                },
                onCopyLink = {
                    clipboard.setText(AnnotatedString(cleanUrl))
                    Toast.makeText(context, "Article link copied", Toast.LENGTH_SHORT).show()
                },
                onShareClick = onShareClick,
                onOpenExternal = onOpenExternal
            )
        }

        AnimatedVisibility(
            visible = showBottomToolbar,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .onSizeChanged { bottomBarHeightPx = it.height }
        ) {
            ReaderBottomToolbar(
                darkTheme = darkTheme,
                isCleanReader = viewMode == ReaderViewMode.CLEAN_READER,
                fontSizeSp = fontSizeSp,
                isSpeaking = isSpeaking,
                hazeState = readerHazeState,
                onDecreaseFont = { fontSizeSp = (fontSizeSp - 2).coerceAtLeast(14) },
                onIncreaseFont = { fontSizeSp = (fontSizeSp + 2).coerceAtMost(24) },
                onResetFont = { fontSizeSp = 17 },
                onSpeakClick = onSpeakClick,
                onShareClick = onShareClick,
                onOpenExternal = onOpenExternal
            )
        }
    }
}

@Composable
private fun ReaderTopToolbar(
    article: NewsArticle,
    darkTheme: Boolean,
    isAllowedHttps: Boolean,
    viewMode: ReaderViewMode,
    isSpeaking: Boolean,
    isExtracting: Boolean,
    extractedAvailable: Boolean,
    readingProgress: Float,
    isWebLoading: Boolean,
    webProgress: Int,
    webError: String?,
    adBlockEnabled: Boolean,
    blockedCount: Int,
    jsEnabled: Boolean,
    fontSizeSp: Int,
    showOverflow: Boolean,
    hazeState: HazeState,
    onClose: () -> Unit,
    onToggleViewMode: () -> Unit,
    onSpeakClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onToggleOverflow: (Boolean) -> Unit,
    onDecreaseFont: () -> Unit,
    onIncreaseFont: () -> Unit,
    onToggleAdBlock: () -> Unit,
    onToggleJs: () -> Unit,
    onReload: () -> Unit,
    onCopyLink: () -> Unit,
    onShareClick: () -> Unit,
    onOpenExternal: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        LiquidGlassSurface(
            darkTheme = darkTheme,
            tier = LiquidGlassTier.CHROME,
            shape = RoundedCornerShape(LiquidGlassTokens.CornerCapsule),
            shadowElevation = 10.dp,
            hazeState = hazeState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp, max = 76.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to news feed",
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 4.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = article.sourceName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val textColor = impactTextColor(article.impactLevel, darkTheme)
                        val bgColor = impactContainerColor(article.impactLevel, darkTheme)
                        Surface(color = bgColor, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = article.impactLevel.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = textColor,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        if (viewMode == ReaderViewMode.WEBPAGE) {
                            Text(
                                text = if (adBlockEnabled) "$blockedCount blocked" else "Ads: ON",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                                ),
                                color = if (adBlockEnabled) {
                                    liveBadgeTextColor(darkTheme)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (isAllowedHttps) {
                    LiquidGlassPill(
                        selected = viewMode == ReaderViewMode.CLEAN_READER,
                        onClick = onToggleViewMode,
                        darkTheme = darkTheme,
                        paddingValues = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (viewMode == ReaderViewMode.CLEAN_READER) "Reader" else "Web",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                IconButton(onClick = onSpeakClick) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isSpeaking) "Stop listening" else "Listen",
                        tint = if (isSpeaking) LiveGreen else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(onClick = onBookmarkClick) {
                    Icon(
                        imageVector = if (article.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = if (article.isBookmarked) "Remove bookmark" else "Bookmark",
                        tint = if (article.isBookmarked) LiveGreen else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Box {
                    IconButton(onClick = { onToggleOverflow(true) }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More reader options",
                            tint = if (darkTheme) DarkIconTint else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    val menuItemColors = MenuDefaults.itemColors(
                        textColor = MaterialTheme.colorScheme.onSurface,
                        leadingIconColor = if (darkTheme) DarkIconTint else MaterialTheme.colorScheme.onSurfaceVariant,
                        disabledTextColor = if (darkTheme) DarkDisabledText else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    DropdownMenu(
                        expanded = showOverflow,
                        onDismissRequest = { onToggleOverflow(false) },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        if (viewMode == ReaderViewMode.CLEAN_READER) {
                            DropdownMenuItem(
                                text = { Text("Text Size: Smaller (${fontSizeSp}sp)") },
                                enabled = fontSizeSp > 14,
                                colors = menuItemColors,
                                onClick = onDecreaseFont
                            )
                            DropdownMenuItem(
                                text = { Text("Text Size: Larger (${fontSizeSp}sp)") },
                                enabled = fontSizeSp < 24,
                                colors = menuItemColors,
                                onClick = onIncreaseFont
                            )
                        } else {
                            DropdownMenuItem(
                                text = {
                                    Text(if (adBlockEnabled) "Disable Ad & Tracker Blocker" else "Enable Ad & Tracker Blocker")
                                },
                                leadingIcon = { Icon(Icons.Default.Shield, contentDescription = null) },
                                colors = menuItemColors,
                                onClick = {
                                    onToggleAdBlock()
                                    onToggleOverflow(false)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (jsEnabled) "Disable JavaScript" else "Enable JavaScript") },
                                colors = menuItemColors,
                                onClick = {
                                    onToggleJs()
                                    onToggleOverflow(false)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Reload Article") },
                            leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                            colors = menuItemColors,
                            onClick = {
                                onToggleOverflow(false)
                                onReload()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Copy Article Link") },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                            colors = menuItemColors,
                            onClick = {
                                onToggleOverflow(false)
                                onCopyLink()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share Article") },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                            colors = menuItemColors,
                            onClick = {
                                onToggleOverflow(false)
                                onShareClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Open Original Website") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) },
                            colors = menuItemColors,
                            onClick = {
                                onToggleOverflow(false)
                                onOpenExternal()
                            }
                        )
                    }
                }
            }
        }

        // Reading / loading progress indicator directly below toolbar
        if (isAllowedHttps) {
            when {
                viewMode == ReaderViewMode.CLEAN_READER && isExtracting -> {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 3.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                    )
                }
                viewMode == ReaderViewMode.CLEAN_READER && extractedAvailable -> {
                    LinearProgressIndicator(
                        progress = { readingProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 3.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                    )
                }
                viewMode == ReaderViewMode.WEBPAGE && isWebLoading && webProgress < 100 && webError == null -> {
                    LinearProgressIndicator(
                        progress = { (webProgress / 100f).coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 3.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderBottomToolbar(
    darkTheme: Boolean,
    isCleanReader: Boolean,
    fontSizeSp: Int,
    isSpeaking: Boolean,
    hazeState: HazeState,
    onDecreaseFont: () -> Unit,
    onIncreaseFont: () -> Unit,
    onResetFont: () -> Unit,
    onSpeakClick: () -> Unit,
    onShareClick: () -> Unit,
    onOpenExternal: () -> Unit
) {
    var showFontMenu by remember { mutableStateOf(false) }

    LiquidGlassSurface(
        darkTheme = darkTheme,
        tier = LiquidGlassTier.CHROME,
        shape = RoundedCornerShape(LiquidGlassTokens.CornerCapsule),
        shadowElevation = 10.dp,
        hazeState = hazeState,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp, max = 76.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isCleanReader) {
                Box {
                    TextButton(
                        onClick = { showFontMenu = true },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Aa ${fontSizeSp}sp",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = LiquidGlassTokens.TabularNumerals
                            ),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    val fontMenuColors = MenuDefaults.itemColors(
                        textColor = MaterialTheme.colorScheme.onSurface,
                        disabledTextColor = if (darkTheme) DarkDisabledText else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    DropdownMenu(
                        expanded = showFontMenu,
                        onDismissRequest = { showFontMenu = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        DropdownMenuItem(
                            text = { Text("Smaller (${(fontSizeSp - 2).coerceAtLeast(14)}sp)") },
                            enabled = fontSizeSp > 14,
                            colors = fontMenuColors,
                            onClick = onDecreaseFont
                        )
                        DropdownMenuItem(
                            text = { Text("Larger (${(fontSizeSp + 2).coerceAtMost(24)}sp)") },
                            enabled = fontSizeSp < 24,
                            colors = fontMenuColors,
                            onClick = onIncreaseFont
                        )
                        DropdownMenuItem(
                            text = { Text("Default (17sp)") },
                            enabled = fontSizeSp != 17,
                            colors = fontMenuColors,
                            onClick = {
                                onResetFont()
                                showFontMenu = false
                            }
                        )
                    }
                }
            }
            IconButton(onClick = onSpeakClick) {
                Icon(
                    imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (isSpeaking) "Stop listening" else "Listen to article",
                    tint = if (isSpeaking) LiveGreen else if (darkTheme) DarkIconTint else MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(onClick = onShareClick) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "Share article",
                    tint = if (darkTheme) DarkIconTint else MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(onClick = onOpenExternal) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Open original website",
                    tint = if (darkTheme) DarkIconTint else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun CleanReaderBody(
    extracted: ExtractedArticle,
    sourceName: String,
    darkTheme: Boolean,
    fontSizeSp: Int,
    readerRepo: ArticleReaderRepository,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onOpenExternal: () -> Unit
) {
    val headlineColor = if (darkTheme) Color.White else MaterialTheme.colorScheme.onBackground
    val bodyTextColor = if (darkTheme) DarkBodyText else MaterialTheme.colorScheme.onBackground

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                horizontal = 20.dp,
                vertical = 14.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            item(key = "header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = extracted.title,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 33.sp,
                            letterSpacing = (-0.2).sp
                        ),
                        color = headlineColor
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val metaParts = listOfNotNull(
                        sourceName,
                        extracted.author?.let { "By $it" },
                        extracted.publishedDate?.take(16),
                        "${extracted.estimatedReadMinutes} min read"
                    )
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Extracted via ${extracted.extractionMethod}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (extracted.isPartialOrPaywalled) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LiquidGlassSurface(
                            darkTheme = darkTheme,
                            tier = LiquidGlassTier.PILL,
                            shape = RoundedCornerShape(LiquidGlassTokens.CornerControl),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Publisher notice: full article may require a subscription.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = bodyTextColor,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onOpenExternal) {
                                    Text("Open Site")
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
                }
            }

            extracted.coverImageUrl?.let { coverUrl ->
                item(key = "cover_image") {
                    ReaderNetworkImage(
                        url = coverUrl,
                        caption = null,
                        readerRepo = readerRepo
                    )
                }
            }

            items(
                items = extracted.blocks,
                key = { it.hashCode() }
            ) { block ->
                when (block) {
                    is ArticleBlock.Heading -> {
                        Text(
                            text = block.text,
                            fontSize = (fontSizeSp + 3).sp,
                            lineHeight = (fontSizeSp + 10).sp,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            color = headlineColor,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    is ArticleBlock.Paragraph -> {
                        Text(
                            text = block.text,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.6f).sp,
                            fontFamily = FontFamily.Serif,
                            color = bodyTextColor
                        )
                    }
                    is ArticleBlock.Quote -> {
                        val quoteAccent = headlineColor.copy(alpha = 0.7f)
                        LiquidGlassSurface(
                            darkTheme = darkTheme,
                            tier = LiquidGlassTier.PILL,
                            shape = RoundedCornerShape(LiquidGlassTokens.CornerControl),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "“${block.text}”",
                                fontSize = fontSizeSp.sp,
                                lineHeight = (fontSizeSp * 1.55f).sp,
                                fontFamily = FontFamily.Serif,
                                fontStyle = FontStyle.Italic,
                                color = bodyTextColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .drawBehind {
                                        drawRect(
                                            color = quoteAccent,
                                            topLeft = Offset.Zero,
                                            size = Size(3.dp.toPx(), size.height)
                                        )
                                    }
                                    .padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)
                            )
                        }
                    }
                    is ArticleBlock.BulletItem -> {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "•",
                                fontSize = fontSizeSp.sp,
                                fontWeight = FontWeight.Bold,
                                color = headlineColor,
                                modifier = Modifier.padding(end = 10.dp)
                            )
                            Text(
                                text = block.text,
                                fontSize = fontSizeSp.sp,
                                lineHeight = (fontSizeSp * 1.55f).sp,
                                fontFamily = FontFamily.Serif,
                                color = bodyTextColor
                            )
                        }
                    }
                    is ArticleBlock.Image -> {
                        ReaderNetworkImage(
                            url = block.url,
                            caption = block.caption,
                            readerRepo = readerRepo
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderNetworkImage(
    url: String,
    caption: String?,
    readerRepo: ArticleReaderRepository
) {
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(url) { mutableStateOf(false) }

    LaunchedEffect(url) {
        val loaded = readerRepo.loadImage(url)
        if (loaded != null) {
            bitmap = loaded
        } else {
            failed = true
        }
    }

    if (failed) return

    Column(modifier = Modifier.fillMaxWidth()) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = caption ?: "Article image",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 260.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f))
            )
        }
        if (!caption.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ArticleExtractingSkeleton(
    article: NewsArticle,
    darkTheme: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = article.title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                lineHeight = 32.sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        LiquidGlassSurface(
            darkTheme = darkTheme,
            tier = LiquidGlassTier.PILL,
            shape = RoundedCornerShape(LiquidGlassTokens.CornerPill)
        ) {
            Text(
                text = "Extracting clean editorial view…",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        Text(
            text = article.summary,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = FontFamily.Serif,
                lineHeight = 26.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ArticleFallbackCard(
    article: NewsArticle,
    darkTheme: Boolean,
    message: String,
    showRetry: Boolean,
    showWebToggle: Boolean,
    onRetry: () -> Unit,
    onSwitchToWeb: () -> Unit,
    onOpenExternal: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            darkTheme = darkTheme,
            tier = LiquidGlassTier.ELEVATED,
            shape = RoundedCornerShape(LiquidGlassTokens.CornerCard),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = article.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(LiquidGlassTokens.CornerControl),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (showRetry) {
                        OutlinedButton(onClick = onRetry) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry")
                        }
                    }
                    if (showWebToggle) {
                        OutlinedButton(onClick = onSwitchToWeb) {
                            Text("Web View")
                        }
                    }
                    Button(onClick = onOpenExternal) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Browser")
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SecureArticleWebView(
    url: String,
    darkTheme: Boolean,
    jsEnabled: Boolean,
    adBlockEnabled: Boolean,
    reloadTrigger: Int,
    onProgressChanged: (Int) -> Unit,
    onBlockedRequest: () -> Unit,
    onError: (String) -> Unit,
    onWebViewCreated: (WebView) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val backgroundArgb = MaterialTheme.colorScheme.background.toArgb()
    var createdWebView by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedKey by remember { mutableStateOf("") }
    var currentAdBlockEnabled by remember { mutableStateOf(adBlockEnabled) }
    currentAdBlockEnabled = adBlockEnabled

    DisposableEffect(lifecycleOwner, createdWebView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> createdWebView?.onResume()
                Lifecycle.Event.ON_PAUSE -> createdWebView?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            createdWebView?.apply {
                stopLoading()
                destroy()
            }
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(backgroundArgb)
                configureSecureSettings(this, darkTheme = darkTheme, jsEnabled = jsEnabled)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                setDownloadListener { _, _, _, _, _ ->
                    Toast.makeText(
                        context,
                        "File downloads are disabled in the in-app reader",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onProgressChanged(newProgress)
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        onProgressChanged(10)
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val reqUrl = request?.url?.toString() ?: return null
                        if (currentAdBlockEnabled && AdBlockEngine.shouldBlock(reqUrl, request.isForMainFrame)) {
                            view?.post { onBlockedRequest() }
                            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                        }
                        return null
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val target = request?.url?.toString() ?: return true
                        if (!ArticleUrlPolicy.isAllowedInAppUrl(target)) {
                            if (request.isForMainFrame && ArticleUrlPolicy.isCleartextHttpUrl(target)) {
                                onError("Blocked redirect to unencrypted http:// page.")
                            }
                            return true
                        }
                        return false
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            onError("Page failed to load: ${error?.description ?: "Network error"}")
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: WebResourceResponse?
                    ) {
                        val code = errorResponse?.statusCode ?: 0
                        if (request?.isForMainFrame == true && code >= 400) {
                            onError("Publisher returned HTTP $code.")
                        }
                    }

                    override fun onReceivedSslError(
                        view: WebView?,
                        handler: SslErrorHandler?,
                        error: SslError?
                    ) {
                        handler?.cancel()
                        onError("SSL certificate verification failed. Connection cancelled for your safety.")
                    }
                }
                lastLoadedKey = "$url|$jsEnabled|$adBlockEnabled|$reloadTrigger"
                loadUrl(url)
                createdWebView = this
                onWebViewCreated(this)
            }
        },
        update = { webView ->
            webView.setBackgroundColor(backgroundArgb)
            configureSecureSettings(webView, darkTheme = darkTheme, jsEnabled = jsEnabled)
            val key = "$url|$jsEnabled|$adBlockEnabled|$reloadTrigger"
            if (lastLoadedKey != key) {
                lastLoadedKey = key
                webView.loadUrl(url)
            }
        }
    )
}

@Suppress("DEPRECATION")
@SuppressLint("SetJavaScriptEnabled")
private fun configureSecureSettings(
    webView: WebView,
    darkTheme: Boolean,
    jsEnabled: Boolean
) {
    webView.settings.apply {
        javaScriptEnabled = jsEnabled
        domStorageEnabled = jsEnabled
        allowFileAccess = false
        allowContentAccess = false
        allowFileAccessFromFileURLs = false
        allowUniversalAccessFromFileURLs = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        safeBrowsingEnabled = true
        builtInZoomControls = true
        displayZoomControls = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isAlgorithmicDarkeningAllowed = darkTheme
        }
    }
}
