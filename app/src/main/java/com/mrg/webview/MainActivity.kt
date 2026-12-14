package com.mrg.webview

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.mrg.webview.ui.BrowserScreen
import com.mrg.webview.ui.theme.WebViewTheme
import com.mrg.webview.viewmodel.WebViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: WebViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            WebViewTheme {
                BrowserScreen(viewModel = viewModel)
            }
        }
    }
}
