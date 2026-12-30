package dev.pokeatlas.feature

import dev.pokeatlas.domain.Species
import dev.pokeatlas.sdui.ComponentType
import dev.pokeatlas.sdui.LayoutCatalog
import dev.pokeatlas.sdui.ModuleSpec
import dev.pokeatlas.sdui.SuggestionAction
import dev.pokeatlas.sdui.Visibility

/** Local stand-in for a page service. Bind business data in template order, preserving stable row IDs. */
class AtlasPageMapper(private val layouts: LayoutCatalog = LayoutCatalog.bundled) {
    fun map(state: AtlasState): PageModel {
        if (state.welcome) return PageModel("welcome", state.searchId, emptyList(), emptyList())
        val selected = state.selected
        val layout = if (selected == null) layouts.search else layouts.detail
        fun bind(specs: List<ModuleSpec>): List<ModuleModel> = buildList {
            for (spec in specs) bindSpec(spec, state)
        }
        return PageModel(
            layout.pageId, state.searchId, bind(layout.header), bind(layout.modules),
            back = if (selected == null) null else AtlasAction.Back,
        )
    }

    private fun MutableList<ModuleModel>.bindSpec(spec: ModuleSpec, state: AtlasState) {
        val hasResults = state.species.isNotEmpty()
        val idle = state.status == SearchStatus.Idle
        val selection = state.selected
        val component = when (spec.type) {
            ComponentType.BRAND -> Component.Brand
            ComponentType.SEARCH_BAR -> Component.SearchBar(state.input, state.canSubmit)
            ComponentType.INTRO -> Component.Intro.takeIf { idle }
            ComponentType.SUGGESTIONS -> if (idle) {
                Component.Suggestions(spec.examples.map { name ->
                    val action = when (spec.action) {
                        SuggestionAction.SEARCH -> AtlasAction.Example(name)
                        SuggestionAction.PREFILL -> AtlasAction.Edit(name)
                    }
                    Suggestion(name, action)
                })
            } else null
            ComponentType.NOTICE -> {
                val visible = when (spec.visibility) {
                    Visibility.ALWAYS -> true
                    Visibility.IDLE -> idle
                    Visibility.RESULTS -> hasResults
                }
                if (visible) Component.Notice(spec.text) else null
            }
            ComponentType.RESULTS_TITLE -> if (hasResults) Component.ResultsTitle(state.query) else null
            ComponentType.SPECIES_CARD -> {
                for (species in state.species) {
                    add(ModuleModel("${spec.id}:${species.id}", species.card()))
                }
                return
            }
            ComponentType.LOADING -> if (state.status == SearchStatus.Loading) Component.Loading(hasResults) else null
            ComponentType.ERROR -> (state.status as? SearchStatus.Failed)?.let { Component.Error(it.error) }
            ComponentType.EMPTY -> if (state.status == SearchStatus.Ready && !hasResults) {
                Component.Empty(state.query)
            } else null
            ComponentType.PAGINATION -> if (state.status == SearchStatus.Ready && hasResults) {
                Component.Pagination(state.nextOffset != null)
            } else null
            ComponentType.BACK -> Component.Back
            ComponentType.POKEMON_HERO -> selection?.let {
                Component.Hero(it.pokemon.id, it.pokemon.name, it.species.color, it.species.captureRate)
            }
            ComponentType.ABILITIES -> selection?.let {
                Component.Abilities(it.pokemon.abilities.map { ability ->
                    ModuleModel("ability:$ability", Component.Ability(ability))
                })
            }
        } ?: return
        add(ModuleModel(spec.id, component))
    }

    private fun Species.card() = Component.SpeciesCard(
        id, name, color, captureRate,
        open = pokemon.firstOrNull { it.name == name }?.let { AtlasAction.OpenPokemon(it.id) },
        forms = pokemon.map {
            ModuleModel("form:${it.id}", Component.PokemonItem(it.name, AtlasAction.OpenPokemon(it.id)))
        },
    )
}
