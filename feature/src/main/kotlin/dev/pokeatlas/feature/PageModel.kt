package dev.pokeatlas.feature

import dev.pokeatlas.domain.SearchError
import dev.pokeatlas.domain.SpeciesColor

/** Immutable, already bound presentation data. Renderers never read AtlasState or parse JSON. */
data class PageModel(
    val pageId: String,
    val searchId: Long,
    val header: List<ModuleModel>,
    val modules: List<ModuleModel>,
    val back: AtlasAction.Back? = null,
)

data class ModuleModel(val id: String, val content: Component)

data class Suggestion(val name: String, val action: AtlasAction)

sealed interface Component {
    data object Brand : Component
    data class SearchBar(val input: String, val canSubmit: Boolean) : Component
    data object Intro : Component
    data class Suggestions(val items: List<Suggestion>) : Component
    data class Notice(val text: String) : Component
    data class ResultsTitle(val query: String) : Component

    data class SpeciesCard(
        val id: Int,
        val name: String,
        val color: SpeciesColor,
        val captureRate: Int?,
        val open: AtlasAction.OpenPokemon?,
        val forms: List<ModuleModel>,
    ) : Component

    data class PokemonItem(val name: String, val open: AtlasAction.OpenPokemon) : Component
    data class Loading(val append: Boolean) : Component
    data class Error(val reason: SearchError) : Component
    data class Empty(val query: String) : Component
    data class Pagination(val hasMore: Boolean) : Component
    data object Back : Component
    data class Hero(val id: Int, val name: String, val color: SpeciesColor, val captureRate: Int?) : Component
    data class Abilities(val rows: List<ModuleModel>) : Component
    data class Ability(val name: String) : Component
}

/** Events from all renderers enter the same reducer, including nested rows and system back. */
fun interface ActionDispatcher {
    fun dispatch(action: AtlasAction)
}
