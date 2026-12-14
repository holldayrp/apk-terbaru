package com.mrg.webview.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.mrg.webview.model.UserAgentMode
import com.mrg.webview.ui.theme.AccentCyan
import com.mrg.webview.ui.theme.PrimaryBlue
import com.mrg.webview.viewmodel.BrowserAction
import com.mrg.webview.viewmodel.WebViewModel
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BrowserScreen(
    viewModel: WebViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val currentUrl by viewModel.currentUrl.collectAsState()
    val urlInput by viewModel.urlInput.collectAsState()
    val isUrlFocused by viewModel.isUrlFocused.collectAsState()
    val progress by viewModel.progress.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val canGoBack by viewModel.canGoBack.collectAsState()
    val userAgentMode by viewModel.userAgentMode.collectAsState()
    val customUserAgent by viewModel.customUserAgent.collectAsState()

    val showClearDataDialog by viewModel.showClearDataDialog.collectAsState()
    val showUserAgentDialog by viewModel.showUserAgentDialog.collectAsState()
    val showCustomUserAgentDialog by viewModel.showCustomUserAgentDialog.collectAsState()

    // File chooser state for HTML <input type="file">
    var filePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = filePathCallback
        if (callback != null) {
            val results = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            callback.onReceiveValue(results)
            filePathCallback = null
        }
    }

    // System back handler
    BackHandler(enabled = canGoBack) {
        viewModel.goBack()
    }

    // Toast event collection
    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collectLatest { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    // WebView reference holder
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }

    // Action collector for WebViewModel -> WebView
    LaunchedEffect(viewModel) {
        viewModel.browserActions.collectLatest { action ->
            val webView = webViewInstance ?: return@collectLatest
            when (action) {
                is BrowserAction.LoadUrl -> {
                    webView.loadUrl(action.url)
                }
                is BrowserAction.Reload -> {
                    // Reapply user agent before reload
                    webView.settings.userAgentString = viewModel.getEffectiveUserAgentString()
                    webView.reload()
                }
                is BrowserAction.GoBack -> {
                    if (webView.canGoBack()) {
                        webView.goBack()
                    }
                }
                is BrowserAction.GoForward -> {
                    if (webView.canGoForward()) {
                        webView.goForward()
                    }
                }
                is BrowserAction.ClearWebsiteData -> {
                    webView.stopLoading()
                    webView.clearCache(true)
                    webView.clearHistory()
                    webView.clearFormData()
                    webView.clearSslPreferences()
                    WebStorage.getInstance().deleteAllData()
                    val cookieManager = CookieManager.getInstance()
                    cookieManager.removeAllCookies {
                        cookieManager.flush()
                        webView.post {
                            viewModel.onClearDataCompleted()
                            webView.loadUrl(viewModel.homeUrl.value)
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PrimaryBlue)
            .statusBarsPadding()
    ) {
        // --- Top Navigation & Address Bar ---
        Surface(
            color = PrimaryBlue,
            contentColor = Color.White,
            shadowElevation = 4.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Back Button
                    IconButton(
                        onClick = {
                            keyboardController?.hide()
                            viewModel.goBack()
                        },
                        enabled = canGoBack,
                        modifier = Modifier
                            .testTag("nav_back_button")
                            .size(44.dp)
                            .alpha(if (canGoBack) 1f else 0.45f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = Color.White
                        )
                    }

                    // Home Button (Click -> home, Long click -> set as home)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .combinedClickable(
                                onClick = {
                                    keyboardController?.hide()
                                    viewModel.loadHome()
                                },
                                onLongClick = {
                                    viewModel.setHomeUrlFromCurrent()
                                }
                            )
                            .testTag("nav_home_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = "Halaman awal (tekan lama untuk jadikan halaman awal)",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Address Bar / URL input
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { viewModel.onUrlInputChanged(it) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("url_input_bar"),
                        placeholder = {
                            Text(
                                text = "Ketik alamat atau cari...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 13.sp,
                                color = Color.Gray
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color(0xFFF1F5F9),
                            focusedTextColor = Color(0xFF1E293B),
                            unfocusedTextColor = Color(0xFF1E293B),
                            focusedBorderColor = AccentCyan,
                            unfocusedBorderColor = Color.Transparent,
                            cursorColor = PrimaryBlue
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                viewModel.submitUrlInput()
                            }
                        ),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = PrimaryBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (urlInput.isNotEmpty() && isUrlFocused) {
                                IconButton(
                                    onClick = { viewModel.onUrlInputChanged("") },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Hapus teks",
                                        tint = Color.Gray,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    // Reload Button
                    IconButton(
                        onClick = {
                            keyboardController?.hide()
                            viewModel.reload()
                        },
                        modifier = Modifier
                            .testTag("nav_reload_button")
                            .size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Muat ulang",
                            tint = Color.White
                        )
                    }

                    // Clear Data Button (Trash)
                    IconButton(
                        onClick = {
                            keyboardController?.hide()
                            viewModel.requestClearDataDialog()
                        },
                        modifier = Modifier
                            .testTag("nav_clear_data_button")
                            .size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus data website",
                            tint = Color.White
                        )
                    }

                    // User Agent Button
                    IconButton(
                        onClick = {
                            keyboardController?.hide()
                            viewModel.requestUserAgentDialog()
                        },
                        modifier = Modifier
                            .testTag("nav_user_agent_button")
                            .size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Pengaturan User Agent",
                            tint = Color.White
                        )
                    }
                }

                // Progress Bar
                AnimatedVisibility(
                    visible = isLoading && progress < 100,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = AccentCyan,
                        trackColor = PrimaryBlue.copy(alpha = 0.5f)
                    )
                }
            }
        }

        // --- WebView Content ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
        ) {
            AndroidView(
                factory = { ctx ->
                    createConfiguredWebView(
                        context = ctx,
                        viewModel = viewModel,
                        onShowFileChooserRequest = { callback, params ->
                            filePathCallback?.onReceiveValue(null)
                            filePathCallback = callback
                            try {
                                fileChooserLauncher.launch(params.createIntent())
                            } catch (e: Exception) {
                                filePathCallback = null
                            }
                        }
                    ).also {
                        webViewInstance = it
                        it.loadUrl(viewModel.homeUrl.value)
                    }
                },
                update = { webView ->
                    // Keep user agent in sync
                    val targetUa = viewModel.getEffectiveUserAgentString()
                    if (webView.settings.userAgentString != targetUa) {
                        webView.settings.userAgentString = targetUa
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    // --- Dialogs ---

    // 1. Clear Website Data Confirmation Dialog
    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissClearDataDialog() },
            title = {
                Text(
                    text = "Hapus data website?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Cache, cookie, penyimpanan lokal, dan riwayat akan dihapus. " +
                        "Kamu akan keluar (logout) dari semua website yang sedang login."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.confirmClearData() },
                    modifier = Modifier.testTag("confirm_clear_button")
                ) {
                    Text(
                        text = "Hapus",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissClearDataDialog() },
                    modifier = Modifier.testTag("cancel_clear_button")
                ) {
                    Text("Batal")
                }
            }
        )
    }

    // 2. User Agent Selection Dialog
    if (showUserAgentDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissUserAgentDialog() },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Devices,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "User Agent",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column {
                    UserAgentMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .selectable(
                                    selected = (mode == userAgentMode),
                                    onClick = { viewModel.selectUserAgentMode(mode) },
                                    role = Role.RadioButton
                                )
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = (mode == userAgentMode),
                                onClick = null
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissUserAgentDialog() },
                    modifier = Modifier.testTag("cancel_ua_button")
                ) {
                    Text("Batal")
                }
            }
        )
    }

    // 3. Custom User Agent Input Dialog
    if (showCustomUserAgentDialog) {
        var customInput by remember {
            mutableStateOf(
                if (customUserAgent.isNotEmpty()) customUserAgent
                else webViewInstance?.settings?.userAgentString ?: ""
            )
        }

        AlertDialog(
            onDismissRequest = { viewModel.dismissCustomUserAgentDialog() },
            title = {
                Text(
                    text = "User Agent Kustom",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = "Masukkan string User Agent kustom untuk dikirim ke website:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    OutlinedTextField(
                        value = customInput,
                        onValueChange = { customInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_ua_input"),
                        placeholder = { Text("Tempel user agent di sini") },
                        minLines = 2,
                        maxLines = 5
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.saveCustomUserAgent(customInput) },
                    modifier = Modifier.testTag("apply_custom_ua_button")
                ) {
                    Text(
                        text = "Pakai",
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissCustomUserAgentDialog() }
                ) {
                    Text("Batal")
                }
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewInstance?.destroy()
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredWebView(
    context: Context,
    viewModel: WebViewModel,
    onShowFileChooserRequest: (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams) -> Unit
): WebView {
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = false
            userAgentString = viewModel.getEffectiveUserAgentString()
        }

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(this, true)

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    return false
                }
                // External schemes (tel:, mailto:, whatsapp:, intent:, etc.)
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(
                        context,
                        "Tidak ada aplikasi untuk membuka tautan ini",
                        Toast.LENGTH_SHORT
                    ).show()
                } catch (e: Exception) {
                    Toast.makeText(
                        context,
                        "Gagal membuka tautan",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                return true
            }

            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                viewModel.onPageStarted(url)
            }

            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                viewModel.onPageFinished(url, view.canGoBack(), view.canGoForward())
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                super.onReceivedError(view, request, error)
                if (request.isForMainFrame) {
                    Toast.makeText(
                        context,
                        "Gagal memuat halaman. Periksa koneksi internet.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                super.onProgressChanged(view, newProgress)
                viewModel.onProgressChanged(newProgress)
            }

            override fun onShowFileChooser(
                view: WebView,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams
            ): Boolean {
                onShowFileChooserRequest(filePathCallback, fileChooserParams)
                return true
            }
        }

        setDownloadListener { url, _, _, _, _ ->
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
            } catch (ignored: Exception) {
            }
        }
    }
}
