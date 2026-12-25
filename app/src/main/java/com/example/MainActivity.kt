package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.WebAppViewModel
import com.example.ui.screens.WebBrowserScreen
import com.example.ui.theme.WebAppTheme

class MainActivity : ComponentActivity() {

    private val viewModel: WebAppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            viewModel.handleDeepLink(intent?.dataString)
        }

        setContent {
            RiskPediaAppRoot(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleDeepLink(intent.dataString)
    }
}

@Composable
private fun RiskPediaAppRoot(viewModel: WebAppViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    WebAppTheme(accentTheme = uiState.activeTheme) {
        WebBrowserScreen(
            uiState = uiState,
            commands = viewModel.commands,
            viewModel = viewModel
        )
    }
}
