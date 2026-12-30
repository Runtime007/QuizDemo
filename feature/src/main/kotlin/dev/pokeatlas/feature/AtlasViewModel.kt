package dev.pokeatlas.feature

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.pokeatlas.domain.SearchException
import dev.pokeatlas.domain.SearchSpecies
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AtlasViewModel(
    private val search: SearchSpecies,
    firstLaunch: Boolean,
    mapper: AtlasPageMapper = AtlasPageMapper(),
    private val onWelcomeFinished: () -> Unit = {},
) : ViewModel() {
    private val mutableState = MutableStateFlow(AtlasState(welcome = firstLaunch))
    val state = mutableState.asStateFlow()
    val page = state.map(mapper::map)
        .stateIn(viewModelScope, SharingStarted.Eagerly, mapper.map(state.value))
    private var request: Job? = null

    /** Single main-thread entry point for UI events. The draft and submitted query are independent. */
    fun dispatch(action: AtlasAction) {
        val current = state.value
        if (current.welcome) {
            if (action == AtlasAction.WelcomeFinished) {
                mutableState.value = current.copy(welcome = false)
                onWelcomeFinished()
            }
            return
        }
        if (current.selected != null) {
            if (action == AtlasAction.Back) mutableState.value = current.copy(selected = null)
            return
        }
        when (action) {
            is AtlasAction.Edit -> edit(current, action.text)
            is AtlasAction.Example -> submit(current.copy(input = action.name))
            AtlasAction.Submit -> submit(current)
            AtlasAction.NextPage -> if (current.status == SearchStatus.Ready) {
                current.nextOffset?.let { load(current, it) }
            }
            AtlasAction.Retry -> if (current.status is SearchStatus.Failed) {
                load(current, current.nextOffset ?: 0)
            }
            is AtlasAction.OpenPokemon -> current.species.firstNotNullOfOrNull { species ->
                species.pokemon.find { it.id == action.id }?.let { Selection(species, it) }
            }?.let { mutableState.value = current.copy(selected = it) }
            AtlasAction.WelcomeFinished, AtlasAction.Back -> Unit
        }
    }

    private fun edit(current: AtlasState, text: String) {
        if (text.isBlank() && current.status != SearchStatus.Idle) {
            request?.cancel()
            request = null
            mutableState.value = AtlasState(input = text, searchId = current.searchId + 1)
        } else {
            mutableState.value = current.copy(input = text)
        }
    }

    private fun submit(current: AtlasState) {
        if (!current.canSubmit) return
        val text = current.input.trim()
        load(AtlasState(input = text, query = text, searchId = current.searchId + 1), offset = 0)
    }

    private fun load(base: AtlasState, offset: Int) {
        request?.cancel()
        mutableState.value = base.copy(status = SearchStatus.Loading)
        request = viewModelScope.launch {
            try {
                val page = search(base.query, offset)
                ensureActive()
                // Keep edits and navigation that happened while the page was in flight.
                mutableState.value = state.value.copy(
                    status = SearchStatus.Ready,
                    species = (base.species + page.items).distinctBy { it.id },
                    nextOffset = page.nextOffset,
                )
            } catch (failure: SearchException) {
                ensureActive()
                mutableState.value = state.value.copy(status = SearchStatus.Failed(failure.reason))
            }
        }
    }
}
