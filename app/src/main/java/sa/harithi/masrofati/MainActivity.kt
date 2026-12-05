package sa.harithi.masrofati

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sa.harithi.masrofati.navigation.AppNavDisplay
import sa.harithi.masrofati.ui.theme.AppPalette
import sa.harithi.masrofati.ui.theme.AppTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // تبقى شاشة البداية حتى تُقرأ تفضيلات المظهر، فلا يومض الثيم الخاطئ.
        splash.setKeepOnScreenCondition { viewModel.uiState.value is MainUiState.Loading }
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            when (val current = state) {
                MainUiState.Loading -> Unit
                is MainUiState.Ready -> AppTheme(
                    themeMode = current.settings.themeMode,
                    dynamicColor = current.settings.dynamicColor,
                    palette = AppPalette.fromName(current.settings.palette),
                ) {
                    AppNavDisplay()
                }
            }
        }
    }
}
