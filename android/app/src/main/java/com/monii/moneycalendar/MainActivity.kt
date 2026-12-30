package com.monii.moneycalendar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monii.moneycalendar.presentation.navigation.MoniiNavGraph
import com.monii.moneycalendar.presentation.session.SessionViewModel
import com.monii.moneycalendar.presentation.theme.MoniiTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val sessionViewModel: SessionViewModel = hiltViewModel()
            val session by sessionViewModel.uiState.collectAsStateWithLifecycle()
            val view = LocalView.current

            if (!view.isInEditMode) {
                SideEffect {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !session.isDarkTheme
                    controller.isAppearanceLightNavigationBars = !session.isDarkTheme
                }
            }

            MoniiTheme(darkTheme = session.isDarkTheme) {
                MoniiNavGraph(
                    session = session,
                    sessionViewModel = sessionViewModel
                )
            }
        }
    }
}
