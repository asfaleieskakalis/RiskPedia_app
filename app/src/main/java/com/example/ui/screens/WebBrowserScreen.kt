package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.UrlSanitizer
import com.example.data.WebAppConfig
import com.example.ui.WebAppUiState
import com.example.ui.WebAppViewModel
import com.example.ui.WebCommand
import com.example.ui.components.BookmarksSheet
import com.example.ui.components.SettingsSheet
import com.example.ui.theme.SemanticSuccess
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

private val ALLOWED_EXTERNAL_SCHEMES = setOf("https", "http", "tel", "mailto", "geo", "sms")

@Composable
fun WebBrowserScreen(
    uiState: WebAppUiState,
    commands: SharedFlow<WebCommand>,
    viewModel: WebAppViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val cacheClearedMsg = stringResource(R.string.settings_cache_cleared)
    val shareTitle = stringResource(R.string.share_chooser_title)

    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showFullscreenMenu by remember { mutableStateOf(false) }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var defaultUserAgent by remember { mutableStateOf("") }
    var pendingFileChooserCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val latestConfig by rememberUpdatedState(uiState.config)

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        val callback = pendingFileChooserCallback
        pendingFileChooserCallback = null
        callback?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
    }

    // Intercept system back button for in-app menus or WebView history
    BackHandler(enabled = showFullscreenMenu || uiState.browser.canGoBack) {
        when {
            showFullscreenMenu -> showFullscreenMenu = false
            webViewRef?.canGoBack() == true -> webViewRef?.goBack()
        }
    }

    // Handle one-shot ViewModel WebView commands
    LaunchedEffect(commands) {
        commands.collect { command ->
            val wv = webViewRef ?: return@collect
            when (command) {
                is WebCommand.LoadUrl -> {
                    if (UrlSanitizer.isWebUrl(command.url)) {
                        wv.loadUrl(command.url)
                    }
                }
                WebCommand.Reload -> wv.reload()
                WebCommand.StopLoading -> wv.stopLoading()
                WebCommand.GoBack -> if (wv.canGoBack()) wv.goBack()
                WebCommand.GoForward -> if (wv.canGoForward()) wv.goForward()
                WebCommand.ClearCacheAndCookies -> {
                    wv.clearCache(true)
                    wv.clearHistory()
                    CookieManager.getInstance().removeAllCookies(null)
                    CookieManager.getInstance().flush()
                    scope.launch { snackbarHostState.showSnackbar(cacheClearedMsg) }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFileChooserCallback?.onReceiveValue(null)
            pendingFileChooserCallback = null
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    val config = uiState.config
    val browser = uiState.browser

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (!config.isFullscreenMode) {
                RiskPediaTopBar(
                    title = uiState.displayTitle,
                    currentUrl = uiState.activeUrl,
                    progress = browser.progress,
                    isLoading = browser.isLoading,
                    onShareClick = {
                        sharePage(context, uiState.displayTitle, uiState.activeUrl, shareTitle)
                    },
                    onSettingsClick = { showSettingsSheet = true }
                )
            }
        },
        bottomBar = {
            if (!config.isFullscreenMode) {
                RiskPediaBottomBar(
                    canGoBack = browser.canGoBack,
                    canGoForward = browser.canGoForward,
                    isLoading = browser.isLoading,
                    bookmarkCount = config.bookmarks.size,
                    onBack = { viewModel.goBack() },
                    onForward = { viewModel.goForward() },
                    onHome = { viewModel.navigateHome() },
                    onReloadOrStop = { viewModel.reloadOrStop() },
                    onBookmarks = { showBookmarksSheet = true }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(
                    if (config.isFullscreenMode) {
                        Modifier
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    } else {
                        Modifier
                    }
                )
        ) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("main_webview"),
                factory = { ctx ->
                    createHardenedWebView(
                        context = ctx,
                        initialUrl = uiState.initialLoadUrl,
                        onDefaultUaCaptured = { defaultUserAgent = it },
                        getLatestConfig = { latestConfig },
                        onPageStarted = { url, back, forward ->
                            viewModel.onPageStarted(url, back, forward)
                        },
                        onPageFinished = { url, title, back, forward ->
                            viewModel.onPageFinished(url, title, back, forward)
                        },
                        onProgress = { viewModel.onProgressChanged(it) },
                        onTitle = { viewModel.onTitleReceived(it) },
                        onError = { viewModel.onMainFrameError(it) },
                        onLaunchExternalUri = { uri -> openExternalUriSafely(ctx, uri) },
                        onOpenFileChooser = { callback ->
                            pendingFileChooserCallback?.onReceiveValue(null)
                            pendingFileChooserCallback = callback
                            try {
                                filePickerLauncher.launch("*/*")
                                true
                            } catch (_: ActivityNotFoundException) {
                                pendingFileChooserCallback = null
                                callback.onReceiveValue(null)
                                false
                            }
                        }
                    ).also { created ->
                        webViewRef = created
                        applyDynamicWebSettings(created, config, defaultUserAgent)
                    }
                },
                update = { webView ->
                    applyDynamicWebSettings(webView, config, defaultUserAgent)
                }
            )

            // Slim top progress indicator in Fullscreen Mode
            if (config.isFullscreenMode && browser.isLoading && browser.hasCompletedInitialLoad) {
                LinearProgressIndicator(
                    progress = { (browser.progress / 100f).coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.TopCenter),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                )
            }

            // Branded RiskPedia Initial Loading Splash Overlay
            AnimatedVisibility(
                visible = !browser.hasCompletedInitialLoad && !browser.hasLoadError,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                RiskPediaSplashOverlay(progress = browser.progress)
            }

            // Friendly Offline / Error Overlay
            AnimatedVisibility(
                visible = browser.hasLoadError,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                OfflineErrorOverlay(
                    errorDetail = browser.errorDetail,
                    onRetry = { viewModel.reloadOrStop() },
                    onOpenInBrowser = {
                        val active = uiState.activeUrl
                        if (UrlSanitizer.isWebUrl(active)) {
                            openExternalUriSafely(context, Uri.parse(active))
                        }
                    }
                )
            }

            // Discreet Floating Menu for Fullscreen App Mode
            if (config.isFullscreenMode) {
                FullscreenFloatingControls(
                    expanded = showFullscreenMenu,
                    canGoBack = browser.canGoBack,
                    isLoading = browser.isLoading,
                    onToggleExpanded = { showFullscreenMenu = !showFullscreenMenu },
                    onBack = {
                        showFullscreenMenu = false
                        viewModel.goBack()
                    },
                    onHome = {
                        showFullscreenMenu = false
                        viewModel.navigateHome()
                    },
                    onReload = {
                        showFullscreenMenu = false
                        viewModel.reloadOrStop()
                    },
                    onBookmarks = {
                        showFullscreenMenu = false
                        showBookmarksSheet = true
                    },
                    onShare = {
                        showFullscreenMenu = false
                        sharePage(context, uiState.displayTitle, uiState.activeUrl, shareTitle)
                    },
                    onSettings = {
                        showFullscreenMenu = false
                        showSettingsSheet = true
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                )
            }
        }
    }

    if (showBookmarksSheet) {
        BookmarksSheet(
            bookmarks = config.bookmarks,
            currentUrl = uiState.activeUrl,
            onSaveCurrentPage = { viewModel.saveCurrentPageBookmark() },
            onSelectBookmark = { viewModel.openBookmark(it) },
            onDeleteBookmark = { viewModel.removeBookmark(it) },
            onDismiss = { showBookmarksSheet = false }
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            config = config,
            onSelectTheme = { viewModel.setAccentTheme(it) },
            onToggleFullscreen = { viewModel.setFullscreenMode(it) },
            onToggleDesktopMode = { viewModel.setDesktopMode(it) },
            onToggleExternalLinks = { viewModel.setOpenExternalLinksInBrowser(it) },
            onTogglePinchZoom = { viewModel.setPinchZoomEnabled(it) },
            onClearCache = { viewModel.clearCacheAndCookies() },
            onOpenInExternalBrowser = {
                val active = uiState.activeUrl
                if (UrlSanitizer.isWebUrl(active)) {
                    openExternalUriSafely(context, Uri.parse(active))
                }
            },
            onDismiss = { showSettingsSheet = false }
        )
    }
}

@Composable
private fun RiskPediaSplashOverlay(progress: Int) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0D1F3C),
                        Color(0xFF102A52)
                    )
                )
            )
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 10.dp,
                color = Color(0xFF0D1F3C),
                modifier = Modifier.size(96.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_riskpedia_emblem_1795466648828),
                    contentDescription = stringResource(R.string.cd_brand_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.brand_domain),
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF93C5FD)
            )

            Spacer(modifier = Modifier.height(28.dp))

            LinearProgressIndicator(
                progress = { (progress / 100f).coerceIn(0.12f, 1f) },
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(4.dp)
                    .clip(CircleShape),
                color = Color(0xFF38BDF8),
                trackColor = Color.White.copy(alpha = 0.16f)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.splash_loading),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f)
            )
        }
    }
}

@Composable
private fun RiskPediaTopBar(
    title: String,
    currentUrl: String,
    progress: Int,
    isLoading: Boolean,
    onShareClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val isHttps = currentUrl.startsWith("https://", ignoreCase = true)
    val hostText = remember(currentUrl) { UrlSanitizer.extractDisplayHost(currentUrl) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_riskpedia_emblem_1795466648828),
                    contentDescription = stringResource(R.string.cd_brand_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isHttps) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = stringResource(R.string.cd_secure_lock),
                                tint = SemanticSuccess,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = hostText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onShareClick,
                    modifier = Modifier.testTag("top_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.cd_share),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.testTag("top_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (isLoading) {
                LinearProgressIndicator(
                    progress = { (progress / 100f).coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            } else {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }
    }
}

@Composable
private fun RiskPediaBottomBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    isLoading: Boolean,
    bookmarkCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onReloadOrStop: () -> Unit,
    onBookmarks: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = canGoBack,
                    modifier = Modifier.testTag("nav_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = if (canGoBack) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        }
                    )
                }

                IconButton(
                    onClick = onForward,
                    enabled = canGoForward,
                    modifier = Modifier.testTag("nav_forward_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = stringResource(R.string.cd_forward),
                        tint = if (canGoForward) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        }
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    IconButton(
                        onClick = onHome,
                        modifier = Modifier.testTag("nav_home_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = stringResource(R.string.cd_home),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                IconButton(
                    onClick = onReloadOrStop,
                    modifier = Modifier.testTag("nav_reload_button")
                ) {
                    Icon(
                        imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                        contentDescription = stringResource(
                            if (isLoading) R.string.cd_stop else R.string.cd_refresh
                        ),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(
                    onClick = onBookmarks,
                    modifier = Modifier.testTag("nav_bookmarks_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (bookmarkCount > 0) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ) {
                                    Text(text = bookmarkCount.coerceAtMost(99).toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = stringResource(R.string.cd_bookmarks),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenFloatingControls(
    expanded: Boolean,
    canGoBack: Boolean,
    isLoading: Boolean,
    onToggleExpanded: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onReload: () -> Unit,
    onBookmarks: () -> Unit,
    onShare: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            ),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 })
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shadowElevation = 6.dp,
                tonalElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, enabled = canGoBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                    IconButton(onClick = onHome) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = stringResource(R.string.cd_home)
                        )
                    }
                    IconButton(onClick = onReload) {
                        Icon(
                            imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh)
                        )
                    }
                    IconButton(onClick = onBookmarks) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = stringResource(R.string.cd_bookmarks)
                        )
                    }
                    IconButton(onClick = onShare) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.cd_share)
                        )
                    }
                    IconButton(onClick = onSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_settings)
                        )
                    }
                }
            }
        }

        SmallFloatingActionButton(
            onClick = onToggleExpanded,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .size(48.dp)
                .testTag("fullscreen_menu_fab")
        ) {
            Icon(
                imageVector = if (expanded) Icons.Rounded.Close else Icons.Rounded.Apps,
                contentDescription = stringResource(R.string.cd_menu)
            )
        }
    }
}

@Composable
private fun OfflineErrorOverlay(
    errorDetail: String?,
    onRetry: () -> Unit,
    onOpenInBrowser: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_offline_state_1795466142585),
                contentDescription = stringResource(R.string.cd_offline_illustration),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(22.dp))
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.offline_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.offline_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (!errorDetail.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = errorDetail,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("offline_retry_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.offline_retry),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onOpenInBrowser,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("offline_open_browser_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.offline_open_browser),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
private fun createHardenedWebView(
    context: Context,
    initialUrl: String,
    onDefaultUaCaptured: (String) -> Unit,
    getLatestConfig: () -> WebAppConfig,
    onPageStarted: (url: String?, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    onPageFinished: (url: String?, title: String?, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    onProgress: (Int) -> Unit,
    onTitle: (String?) -> Unit,
    onError: (String?) -> Unit,
    onLaunchExternalUri: (Uri) -> Unit,
    onOpenFileChooser: (ValueCallback<Array<Uri>>) -> Boolean
): WebView {
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        val defaultUa = settings.userAgentString
        onDefaultUaCaptured(defaultUa)

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            allowFileAccess = false
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
            }
        }

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val targetUri = request?.url ?: return true
                val urlString = targetUri.toString()

                if (UrlSanitizer.isBlockedScheme(urlString)) {
                    return true
                }

                if (UrlSanitizer.isExternalActionScheme(urlString)) {
                    onLaunchExternalUri(targetUri)
                    return true
                }

                if (UrlSanitizer.isWebUrl(urlString)) {
                    val cfg = getLatestConfig()
                    if (cfg.openExternalLinksInBrowser &&
                        !UrlSanitizer.isSameDomain(cfg.homeUrl, urlString)
                    ) {
                        onLaunchExternalUri(targetUri)
                        return true
                    }
                    return false
                }

                onLaunchExternalUri(targetUri)
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                onPageStarted(url, view?.canGoBack() == true, view?.canGoForward() == true)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                onPageFinished(
                    url,
                    view?.title,
                    view?.canGoBack() == true,
                    view?.canGoForward() == true
                )
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    onError(error?.description?.toString())
                }
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                super.onProgressChanged(view, newProgress)
                onProgress(newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                super.onReceivedTitle(view, title)
                onTitle(title)
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                val callback = filePathCallback ?: return false
                return onOpenFileChooser(callback)
            }
        }

        if (UrlSanitizer.isWebUrl(initialUrl)) {
            loadUrl(initialUrl)
        }
    }
}

private fun applyDynamicWebSettings(
    webView: WebView,
    config: WebAppConfig,
    defaultUserAgent: String
) {
    webView.settings.apply {
        setSupportZoom(config.pinchZoomEnabled)
        builtInZoomControls = config.pinchZoomEnabled
        displayZoomControls = false

        val desiredUa = if (config.isDesktopMode) DESKTOP_USER_AGENT else defaultUserAgent
        if (desiredUa.isNotBlank() && userAgentString != desiredUa) {
            userAgentString = desiredUa
        }
    }
}

private fun openExternalUriSafely(context: Context, uri: Uri) {
    val scheme = uri.scheme?.lowercase()
    if (scheme == null || scheme !in ALLOWED_EXTERNAL_SCHEMES) {
        return
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No app installed to handle this scheme; fail safely without crashing
    }
}

private fun sharePage(context: Context, title: String, url: String, chooserTitle: String) {
    if (!UrlSanitizer.isWebUrl(url)) return
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, if (title.isNotBlank()) "$title\n$url" else url)
    }
    try {
        context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
    } catch (_: ActivityNotFoundException) {
        // Ignore safely
    }
}
