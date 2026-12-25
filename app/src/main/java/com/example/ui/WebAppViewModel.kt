package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SiteBookmark
import com.example.data.SiteConstants
import com.example.data.UrlSanitizer
import com.example.data.WebAppConfig
import com.example.data.WebAppPreferencesRepository
import com.example.ui.theme.AppAccentTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface WebCommand {
    data class LoadUrl(val url: String) : WebCommand
    data object Reload : WebCommand
    data object StopLoading : WebCommand
    data object GoBack : WebCommand
    data object GoForward : WebCommand
    data object ClearCacheAndCookies : WebCommand
}

data class BrowserRuntimeState(
    val currentUrl: String = SiteConstants.HOME_URL,
    val pageTitle: String = "",
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val progress: Int = 0,
    val isLoading: Boolean = true,
    val hasCompletedInitialLoad: Boolean = false,
    val hasLoadError: Boolean = false,
    val errorDetail: String? = null
)

data class WebAppUiState(
    val config: WebAppConfig = WebAppConfig(),
    val browser: BrowserRuntimeState = BrowserRuntimeState(),
    val initialLoadUrl: String = SiteConstants.HOME_URL
) {
    val activeTheme: AppAccentTheme
        get() = config.accentTheme

    val displayTitle: String
        get() = browser.pageTitle.ifBlank { SiteConstants.APP_TITLE }

    val activeUrl: String
        get() = browser.currentUrl.ifBlank { SiteConstants.HOME_URL }
}

class WebAppViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = WebAppPreferencesRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(WebAppUiState())
    val uiState: StateFlow<WebAppUiState> = _uiState.asStateFlow()

    private val _commands = MutableSharedFlow<WebCommand>(extraBufferCapacity = 8)
    val commands: SharedFlow<WebCommand> = _commands.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.configFlow.collect { config ->
                _uiState.update { it.copy(config = config) }
            }
        }
    }

    fun handleDeepLink(rawUrl: String?) {
        if (rawUrl.isNullOrBlank()) return
        if (!UrlSanitizer.isWebUrl(rawUrl)) return
        if (!UrlSanitizer.isSameDomain(SiteConstants.HOME_URL, rawUrl)) return

        _uiState.update {
            it.copy(
                initialLoadUrl = rawUrl,
                browser = it.browser.copy(
                    currentUrl = rawUrl,
                    hasLoadError = false,
                    errorDetail = null
                )
            )
        }
        _commands.tryEmit(WebCommand.LoadUrl(rawUrl))
    }

    fun setAccentTheme(theme: AppAccentTheme) {
        viewModelScope.launch { repository.updateAccentTheme(theme) }
    }

    fun setFullscreenMode(enabled: Boolean) {
        viewModelScope.launch { repository.updateFullscreenMode(enabled) }
    }

    fun setDesktopMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateDesktopMode(enabled)
            _commands.tryEmit(WebCommand.Reload)
        }
    }

    fun setOpenExternalLinksInBrowser(enabled: Boolean) {
        viewModelScope.launch { repository.updateOpenExternalLinksInBrowser(enabled) }
    }

    fun setPinchZoomEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updatePinchZoomEnabled(enabled) }
    }

    fun saveCurrentPageBookmark() {
        val state = _uiState.value
        val url = state.activeUrl
        if (!UrlSanitizer.isWebUrl(url)) return
        val title = state.browser.pageTitle
            .ifBlank { UrlSanitizer.extractDisplayHost(url) }
        viewModelScope.launch {
            repository.addBookmark(SiteBookmark(title = title, url = url))
        }
    }

    fun removeBookmark(url: String) {
        viewModelScope.launch { repository.removeBookmark(url) }
    }

    fun openBookmark(url: String) {
        if (!UrlSanitizer.isWebUrl(url)) return
        _uiState.update {
            it.copy(browser = it.browser.copy(hasLoadError = false, errorDetail = null))
        }
        _commands.tryEmit(WebCommand.LoadUrl(url))
    }

    fun navigateHome() {
        _uiState.update {
            it.copy(browser = it.browser.copy(hasLoadError = false, errorDetail = null))
        }
        _commands.tryEmit(WebCommand.LoadUrl(SiteConstants.HOME_URL))
    }

    fun goBack() {
        _commands.tryEmit(WebCommand.GoBack)
    }

    fun goForward() {
        _commands.tryEmit(WebCommand.GoForward)
    }

    fun reloadOrStop() {
        if (_uiState.value.browser.isLoading && !_uiState.value.browser.hasLoadError) {
            _commands.tryEmit(WebCommand.StopLoading)
        } else {
            _uiState.update {
                it.copy(browser = it.browser.copy(hasLoadError = false, errorDetail = null))
            }
            _commands.tryEmit(WebCommand.Reload)
        }
    }

    fun clearCacheAndCookies() {
        _commands.tryEmit(WebCommand.ClearCacheAndCookies)
    }

    fun onPageStarted(url: String?, canGoBack: Boolean, canGoForward: Boolean) {
        _uiState.update { state ->
            state.copy(
                browser = state.browser.copy(
                    currentUrl = url ?: state.browser.currentUrl,
                    canGoBack = canGoBack,
                    canGoForward = canGoForward,
                    isLoading = true,
                    hasLoadError = false,
                    errorDetail = null
                )
            )
        }
    }

    fun onPageFinished(url: String?, title: String?, canGoBack: Boolean, canGoForward: Boolean) {
        _uiState.update { state ->
            state.copy(
                browser = state.browser.copy(
                    currentUrl = url ?: state.browser.currentUrl,
                    pageTitle = title?.takeIf { it.isNotBlank() && !it.startsWith("http") }
                        ?: state.browser.pageTitle,
                    canGoBack = canGoBack,
                    canGoForward = canGoForward,
                    progress = 100,
                    isLoading = false,
                    hasCompletedInitialLoad = true
                )
            )
        }
    }

    fun onProgressChanged(progress: Int) {
        _uiState.update { state ->
            state.copy(
                browser = state.browser.copy(
                    progress = progress,
                    isLoading = progress in 1..99,
                    hasCompletedInitialLoad = state.browser.hasCompletedInitialLoad || progress >= 85
                )
            )
        }
    }

    fun onTitleReceived(title: String?) {
        val clean = title?.trim().orEmpty()
        if (clean.isNotBlank() && !clean.startsWith("http")) {
            _uiState.update { state ->
                state.copy(browser = state.browser.copy(pageTitle = clean))
            }
        }
    }

    fun onMainFrameError(description: String?) {
        _uiState.update { state ->
            state.copy(
                browser = state.browser.copy(
                    isLoading = false,
                    hasCompletedInitialLoad = true,
                    hasLoadError = true,
                    errorDetail = description?.takeIf { it.isNotBlank() }
                )
            )
        }
    }
}
