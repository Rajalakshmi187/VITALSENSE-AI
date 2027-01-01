package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.firebase.configureAppCheck
import com.example.ui.MainViewModel
import com.example.ui.navigation.VitalSenseAppNav
import com.example.ui.theme.VitalSenseTheme
import java.util.Locale

private class LocalizedActivityContextWrapper(
    baseActivity: ComponentActivity,
    private val localizedContext: Context
) : ContextWrapper(baseActivity) {
    override fun getResources(): Resources = localizedContext.resources
    override fun getAssets(): AssetManager = localizedContext.assets
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase ops.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val appContainer = (application as VitalSenseApplication).container

        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(appContainer)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val baseConfig = LocalConfiguration.current
            val languageCode = uiState.prefs.language.code

            val localizedContext = remember(this@MainActivity, languageCode) {
                val locale = Locale.forLanguageTag(languageCode)
                Locale.setDefault(locale)
                val config = Configuration(this@MainActivity.resources.configuration).apply {
                    setLocale(locale)
                }
                val configContext = this@MainActivity.createConfigurationContext(config)
                LocalizedActivityContextWrapper(this@MainActivity, configContext)
            }
            val localizedConfig = remember(baseConfig, languageCode) {
                Configuration(baseConfig).apply {
                    setLocale(Locale.forLanguageTag(languageCode))
                }
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfig,
                LocalResources provides localizedContext.resources,
                LocalActivityResultRegistryOwner provides this@MainActivity,
                LocalOnBackPressedDispatcherOwner provides this@MainActivity
            ) {
                VitalSenseTheme(themeMode = uiState.prefs.themeMode) {
                    VitalSenseAppNav(
                        uiState = uiState,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}
