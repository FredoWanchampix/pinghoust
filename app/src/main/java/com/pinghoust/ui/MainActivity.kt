package com.pinghoust.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pinghoust.ui.theme.PinGhostTheme

/**
 * Единственная активити приложения. Тема и язык берутся из состояния,
 * поэтому смена настроек перестраивает интерфейс сразу, без перезапуска.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val viewModel: MainViewModel = viewModel()
            val state by viewModel.state.collectAsState()
            PinGhostTheme(variant = state.themeVariant, mode = state.themeMode) {
                MainScreen(viewModel)
            }
        }
    }
}
