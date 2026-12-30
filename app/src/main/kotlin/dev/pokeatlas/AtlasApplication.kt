package dev.pokeatlas

import android.app.Application
import android.content.SharedPreferences
import androidx.core.content.edit
import dev.pokeatlas.data.DefaultSpeciesRepository
import dev.pokeatlas.domain.SearchSpecies
import dev.pokeatlas.network.OkHttpSpeciesApi
import dev.pokeatlas.network.Schema

class AtlasApplication : Application() {
    val layout by lazy {
        LayoutSource(if (BuildConfig.DEBUG) filesDir.resolve("atlas-layout.json") else null).load()
    }

    val searchSpecies by lazy {
        val schema = if (BuildConfig.LEGACY_POKE_API) Schema.LEGACY else Schema.CURRENT
        SearchSpecies(DefaultSpeciesRepository(OkHttpSpeciesApi(schema)))
    }

    internal val onboarding by lazy { Onboarding(getSharedPreferences("onboarding", MODE_PRIVATE)) }
}

internal class Onboarding(private val preferences: SharedPreferences) {
    val firstLaunch: Boolean get() = !preferences.getBoolean("shown", false)

    fun markShown() {
        preferences.edit { putBoolean("shown", true) }
    }
}
