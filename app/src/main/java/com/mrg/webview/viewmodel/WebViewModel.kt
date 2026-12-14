package com.mrg.webview.viewmodel

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mrg.webview.model.UserAgentMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.UnsupportedEncodingException
import java.net.URLEncoder

sealed interface BrowserAction {
    data class LoadUrl(val url: String) : BrowserAction
    data object Reload : BrowserAction
    data object GoBack : BrowserAction
    data object GoForward : BrowserAction
    data object ClearWebsiteData : BrowserAction
}

class WebViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        const val DEFAULT_HOME_URL = "https://m.facebook.com"
        private const val PREFS_NAME = "webview"
        private const val KEY_HOME_URL = "home_url"
        private const val KEY_UA_MODE = "ua_mode"
        private const val KEY_UA_CUSTOM = "ua_custom"
    }

    private val prefs: SharedPreferences =
        application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _homeUrl = MutableStateFlow(
        prefs.getString(KEY_HOME_URL, DEFAULT_HOME_URL) ?: DEFAULT_HOME_URL
    )
    val homeUrl: StateFlow<String> = _homeUrl.asStateFlow()

    private val _currentUrl = MutableStateFlow(_homeUrl.value)
    val currentUrl: StateFlow<String> = _currentUrl.asStateFlow()

    private val _urlInput = MutableStateFlow(_homeUrl.value)
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _isUrlFocused = MutableStateFlow(false)
    val isUrlFocused: StateFlow<Boolean> = _isUrlFocused.asStateFlow()

    private val _progress = MutableStateFlow(0)
    val progress: StateFlow<Int> = _progress.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _canGoBack = MutableStateFlow(false)
    val canGoBack: StateFlow<Boolean> = _canGoBack.asStateFlow()

    private val _canGoForward = MutableStateFlow(false)
    val canGoForward: StateFlow<Boolean> = _canGoForward.asStateFlow()

    private val _userAgentMode = MutableStateFlow(
        UserAgentMode.fromId(prefs.getInt(KEY_UA_MODE, 0))
    )
    val userAgentMode: StateFlow<UserAgentMode> = _userAgentMode.asStateFlow()

    private val _customUserAgent = MutableStateFlow(
        prefs.getString(KEY_UA_CUSTOM, "") ?: ""
    )
    val customUserAgent: StateFlow<String> = _customUserAgent.asStateFlow()

    private val _showClearDataDialog = MutableStateFlow(false)
    val showClearDataDialog: StateFlow<Boolean> = _showClearDataDialog.asStateFlow()

    private val _showUserAgentDialog = MutableStateFlow(false)
    val showUserAgentDialog: StateFlow<Boolean> = _showUserAgentDialog.asStateFlow()

    private val _showCustomUserAgentDialog = MutableStateFlow(false)
    val showCustomUserAgentDialog: StateFlow<Boolean> = _showCustomUserAgentDialog.asStateFlow()

    private val _browserActions = MutableSharedFlow<BrowserAction>()
    val browserActions: SharedFlow<BrowserAction> = _browserActions.asSharedFlow()

    private val _toastEvents = MutableSharedFlow<String>()
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    fun onUrlInputChanged(newText: String) {
        _urlInput.value = newText
    }

    fun onUrlFocusChanged(isFocused: Boolean) {
        _isUrlFocused.value = isFocused
        if (!isFocused) {
            _urlInput.value = _currentUrl.value
        }
    }

    fun submitUrlInput() {
        val input = _urlInput.value.trim()
        if (input.isEmpty()) return

        val targetUrl = when {
            input.startsWith("http://", ignoreCase = true) ||
                input.startsWith("https://", ignoreCase = true) -> input
            !input.contains(" ") && input.contains(".") -> "https://$input"
            else -> {
                try {
                    "https://www.google.com/search?q=" + URLEncoder.encode(input, "UTF-8")
                } catch (e: UnsupportedEncodingException) {
                    _homeUrl.value
                }
            }
        }
        _urlInput.value = targetUrl
        emitBrowserAction(BrowserAction.LoadUrl(targetUrl))
    }

    fun loadHome() {
        val home = _homeUrl.value
        _urlInput.value = home
        emitBrowserAction(BrowserAction.LoadUrl(home))
    }

    fun setHomeUrlFromCurrent() {
        val current = _currentUrl.value
        if (current.startsWith("http://") || current.startsWith("https://")) {
            _homeUrl.value = current
            prefs.edit().putString(KEY_HOME_URL, current).apply()
            emitToast("Halaman ini jadi halaman awal")
        }
    }

    fun reload() {
        emitBrowserAction(BrowserAction.Reload)
    }

    fun goBack() {
        if (_canGoBack.value) {
            emitBrowserAction(BrowserAction.GoBack)
        }
    }

    fun goForward() {
        if (_canGoForward.value) {
            emitBrowserAction(BrowserAction.GoForward)
        }
    }

    fun requestClearDataDialog() {
        _showClearDataDialog.value = true
    }

    fun dismissClearDataDialog() {
        _showClearDataDialog.value = false
    }

    fun confirmClearData() {
        _showClearDataDialog.value = false
        emitBrowserAction(BrowserAction.ClearWebsiteData)
    }

    fun requestUserAgentDialog() {
        _showUserAgentDialog.value = true
    }

    fun dismissUserAgentDialog() {
        _showUserAgentDialog.value = false
    }

    fun selectUserAgentMode(mode: UserAgentMode) {
        _showUserAgentDialog.value = false
        if (mode == UserAgentMode.CUSTOM) {
            _showCustomUserAgentDialog.value = true
        } else {
            setUserAgentModeInternal(mode)
        }
    }

    fun dismissCustomUserAgentDialog() {
        _showCustomUserAgentDialog.value = false
    }

    fun saveCustomUserAgent(customUa: String) {
        _showCustomUserAgentDialog.value = false
        val trimmed = customUa.trim()
        if (trimmed.isEmpty()) {
            emitToast("User agent kosong, tidak diubah")
            return
        }
        _customUserAgent.value = trimmed
        prefs.edit().putString(KEY_UA_CUSTOM, trimmed).apply()
        setUserAgentModeInternal(UserAgentMode.CUSTOM)
    }

    private fun setUserAgentModeInternal(mode: UserAgentMode) {
        _userAgentMode.value = mode
        prefs.edit().putInt(KEY_UA_MODE, mode.id).apply()
        val label = mode.label.replace("…", "")
        emitToast("User agent: $label")
        emitBrowserAction(BrowserAction.Reload)
    }

    fun getEffectiveUserAgentString(): String? {
        return when (_userAgentMode.value) {
            UserAgentMode.DEFAULT -> null
            UserAgentMode.DESKTOP -> UserAgentMode.DESKTOP_UA
            UserAgentMode.IPHONE -> UserAgentMode.IPHONE_UA
            UserAgentMode.CUSTOM -> {
                val custom = _customUserAgent.value.trim()
                if (custom.isEmpty()) null else custom
            }
        }
    }

    fun onPageStarted(url: String) {
        _isLoading.value = true
        _progress.value = 10
        _currentUrl.value = url
        if (!_isUrlFocused.value) {
            _urlInput.value = url
        }
    }

    fun onPageFinished(url: String, canBack: Boolean, canForward: Boolean) {
        _isLoading.value = false
        _progress.value = 100
        _currentUrl.value = url
        if (!_isUrlFocused.value) {
            _urlInput.value = url
        }
        _canGoBack.value = canBack
        _canGoForward.value = canForward
    }

    fun onProgressChanged(progress: Int) {
        _progress.value = progress
        _isLoading.value = progress in 1..99
    }

    fun onClearDataCompleted() {
        _urlInput.value = _homeUrl.value
        _currentUrl.value = _homeUrl.value
        _canGoBack.value = false
        _canGoForward.value = false
        emitToast("Data website sudah dibersihkan")
    }

    fun emitToast(message: String) {
        viewModelScope.launch {
            _toastEvents.emit(message)
        }
    }

    private fun emitBrowserAction(action: BrowserAction) {
        viewModelScope.launch {
            _browserActions.emit(action)
        }
    }
}
