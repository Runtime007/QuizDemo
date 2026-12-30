package dev.pokeatlas.feature

import dev.pokeatlas.domain.Pokemon
import dev.pokeatlas.domain.SearchError
import dev.pokeatlas.domain.Species

sealed interface AtlasAction {
    data object WelcomeFinished : AtlasAction
    data class Edit(val text: String) : AtlasAction
    data object Submit : AtlasAction
    data class Example(val name: String) : AtlasAction
    data object NextPage : AtlasAction
    data object Retry : AtlasAction
    data class OpenPokemon(val id: Int) : AtlasAction
    data object Back : AtlasAction
}

sealed interface SearchStatus {
    data object Idle : SearchStatus
    data object Loading : SearchStatus
    data object Ready : SearchStatus
    data class Failed(val error: SearchError) : SearchStatus
}

data class Selection(val species: Species, val pokemon: Pokemon)

data class AtlasState(
    val welcome: Boolean = false,
    val input: String = "",
    val query: String = "",
    val status: SearchStatus = SearchStatus.Idle,
    val species: List<Species> = emptyList(),
    val nextOffset: Int? = null,
    val selected: Selection? = null,
    val searchId: Long = 0,
) {
    val canSubmit: Boolean
        get() = input.isNotBlank() &&
            (status != SearchStatus.Loading || !input.trim().equals(query, ignoreCase = true))
}
