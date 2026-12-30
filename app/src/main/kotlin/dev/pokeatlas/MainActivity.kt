package dev.pokeatlas

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.pokeatlas.feature.AtlasPageMapper
import dev.pokeatlas.feature.AtlasViewModel
import dev.pokeatlas.ui.AtlasApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lightBars = SystemBarStyle.light(Color.TRANSPARENT, Color.DKGRAY)
        enableEdgeToEdge(statusBarStyle = lightBars, navigationBarStyle = lightBars)
        val app = application as AtlasApplication
        lifecycleScope.launch {
            val layout = withContext(Dispatchers.IO) { app.layout }
            val model by viewModels<AtlasViewModel> {
                viewModelFactory {
                    initializer {
                        val preview = BuildConfig.DEBUG && intent.getBooleanExtra("preview_welcome", false)
                        AtlasViewModel(
                            search = app.searchSpecies,
                            firstLaunch = preview || app.onboarding.firstLaunch,
                            mapper = AtlasPageMapper(layout),
                            onWelcomeFinished = app.onboarding::markShown,
                        )
                    }
                }
            }
            setContent {
                val page = model.page.collectAsStateWithLifecycle()
                AtlasApp(page.value, model::dispatch, artwork = { id, modifier -> PokemonImage(id, modifier) })
            }
        }
    }
}
