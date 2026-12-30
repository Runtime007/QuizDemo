package dev.pokeatlas.feature

import dev.pokeatlas.domain.Pokemon
import dev.pokeatlas.domain.SearchError
import dev.pokeatlas.domain.Species
import dev.pokeatlas.domain.SpeciesColor
import dev.pokeatlas.sdui.LayoutCatalog
import org.junit.Assert.*
import org.junit.Test

class AtlasPageMapperTest {
    private val mapper = AtlasPageMapper()
    private val normal = Pokemon(25, "pikachu", listOf("static"))
    private val form = Pokemon(81, "pikachu-belle", listOf("lightning-rod"))
    private val species = Species(25, "pikachu", 190, SpeciesColor.YELLOW, listOf(normal, form))
    private val results = AtlasState(
        input = "new draft", query = "pika", status = SearchStatus.Ready,
        species = listOf(species), nextOffset = 1, searchId = 17,
    )

    @Test fun welcomeCannotExposeContentBeforeDismissal() {
        val page = mapper.map(AtlasState(welcome = true))
        assertEquals("welcome", page.pageId)
        assertTrue(page.header.isEmpty() && page.modules.isEmpty())
        assertNull(page.back)
    }

    @Test fun defaultSuggestionsSubmitAndBlankSearchIsDisabled() {
        val page = mapper.map(AtlasState(input = " "))
        assertEquals("search", page.pageId)
        assertEquals(Component.SearchBar(" ", false), page.header.last().content)
        assertEquals(Component.Intro, page.modules.first().content)
        val suggestions = page.modules.last().content as Component.Suggestions
        assertEquals(listOf("pika", "char", "eevee"), suggestions.items.map { it.name })
        assertEquals(AtlasAction.Example("pika"), suggestions.items.first().action)
    }

    @Test fun searchDraftAndSubmittedTitleAreIndependent() {
        val page = mapper.map(results)
        assertEquals(Component.SearchBar("new draft", true), page.header.last().content)
        assertEquals(Component.ResultsTitle("pika"), page.modules.first().content)
        assertEquals(17L, page.searchId)
        assertNull(page.back)
    }

    @Test fun firstLoadFailureAndNoMatchesHaveDistinctModules() {
        val initial = AtlasState(query = "pi", status = SearchStatus.Loading)
        assertEquals(Component.Loading(false), mapper.map(initial).modules.single().content)
        for (reason in SearchError.entries) {
            val error = initial.copy(status = SearchStatus.Failed(reason))
            assertEquals(Component.Error(reason), mapper.map(error).modules.single().content)
        }
        val empty = initial.copy(status = SearchStatus.Ready)
        assertEquals(Component.Empty("pi"), mapper.map(empty).modules.single().content)
    }

    @Test fun cardBoundActionsUseFormIdsAndPreserveColorAndRate() {
        val module = mapper.map(results).modules[1]
        assertEquals("species:25", module.id)
        val card = module.content as Component.SpeciesCard
        assertEquals(SpeciesColor.YELLOW, card.color)
        assertEquals(190, card.captureRate)
        assertEquals(AtlasAction.OpenPokemon(25), card.open)
        assertEquals(listOf("form:25", "form:81"), card.forms.map { it.id })
        assertEquals(Component.PokemonItem(form.name, AtlasAction.OpenPokemon(81)), card.forms.last().content)
    }

    @Test fun missingFormsHaveNoImpliedClick() {
        val state = results.copy(species = listOf(species.copy(pokemon = emptyList())))
        val card = mapper.map(state).modules[1].content as Component.SpeciesCard
        assertNull(card.open)
        assertTrue(card.forms.isEmpty())
    }

    @Test fun appendAndRetryKeepStableIdsAndReplaceOnlyTheFooter() {
        val before = mapper.map(results).modules
        val loading = mapper.map(results.copy(status = SearchStatus.Loading)).modules
        val error = mapper.map(results.copy(status = SearchStatus.Failed(SearchError.BUSY))).modules
        val end = mapper.map(results.copy(nextOffset = null, species = listOf(species, species.copy(id = 26)))).modules
        assertEquals(Component.Pagination(true), before.last().content)
        assertEquals(Component.Loading(true), loading.last().content)
        assertEquals(Component.Error(SearchError.BUSY), error.last().content)
        assertEquals(Component.Pagination(false), end.last().content)
        for (modules in listOf(loading, error, end)) assertEquals(before.take(2), modules.take(2))
        assertEquals(listOf("title", "species:25", "species:26", "more"), end.map { it.id })
    }

    @Test fun detailUsesSelectedPokemonAndHasNoResultsOrPagination() {
        val page = mapper.map(results.copy(selected = Selection(species, form)))
        assertEquals("detail", page.pageId)
        assertEquals(AtlasAction.Back, page.back)
        assertEquals(Component.Back, page.header.single().content)
        assertEquals(2, page.modules.size)
        assertEquals(Component.Hero(81, form.name, species.color, 190), page.modules.first().content)
        val abilities = page.modules.last().content as Component.Abilities
        assertEquals(Component.Ability("lightning-rod"), abilities.rows.single().content)
    }

    @Test fun overriddenOrderAndVisibilityAreReflectedInBoundPage() {
        val source = checkNotNull(javaClass.getResourceAsStream("/atlas/layout.json"))
            .bufferedReader().use { it.readText() }
        val custom = source.replace("""{ "id": "intro",""", """
            {"id":"hint","type":"NOTICE","text":"try again","visibility":"RESULTS"},
            { "id": "intro",""").replace(""""action": "SEARCH"""", """"action": "PREFILL"""")
        val dynamic = AtlasPageMapper(LayoutCatalog.parse(custom))
        val idle = dynamic.map(AtlasState())
        assertFalse(idle.modules.any { it.content is Component.Notice })
        val suggestions = idle.modules.last().content as Component.Suggestions
        assertEquals(AtlasAction.Edit("pika"), suggestions.items.first().action)
        assertEquals(Component.Notice("try again"), dynamic.map(results).modules.first().content)
    }
}
