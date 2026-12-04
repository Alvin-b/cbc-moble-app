package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.ElimuApp
import com.example.ui.ElimuRoutes
import com.example.ui.ElimuViewModel
import com.example.ui.theme.ElimuTrackTheme
import com.example.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: ElimuViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            var currentRoute by remember { mutableStateOf<String?>(null) }

            val systemDark = isSystemInDarkTheme()
            val isDark = when (state.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val lightStatusContent = isDark || (state.user != null && currentRoute == ElimuRoutes.TODAY)

            LaunchedEffect(lightStatusContent, isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (lightStatusContent) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            ElimuTrackTheme(themeMode = state.themeMode) {
                ElimuApp(
                    state = state,
                    viewModel = viewModel,
                    onRouteChanged = { currentRoute = it }
                )
            }
        }
    }
}
