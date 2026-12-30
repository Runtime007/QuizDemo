package dev.pokeatlas.feature

import dev.pokeatlas.domain.*
import dev.pokeatlas.feature.AtlasAction.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

@OptIn(ExperimentalCoroutinesApi::class)
class AtlasViewModelTest {
    private val calls = mutableListOf<PageRequest>()
    private val pikachu = Pokemon(25, "pikachu", listOf("static", "lightning-rod"))
    private val belle = Pokemon(81, "pikachu-belle", listOf("lightning-rod"))
    private val first = Species(25, "pikachu", 190, SpeciesColor.YELLOW, listOf(pikachu, belle))
    private val second = Species(26, "raichu", 75, SpeciesColor.YELLOW, emptyList())
    private val page = SpeciesPage(listOf(first), 1)
    private val last = SpeciesPage(listOf(second), null)
    private val failure = SearchException(SearchError.CONNECTION, Exception())

    @Before fun setup() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun teardown() = Dispatchers.resetMain()

    private fun create(welcome: Boolean = false, answer: suspend (PageRequest) -> SpeciesPage = { page }) =
        AtlasViewModel(SearchSpecies({ calls.add(it); answer(it) }, 1), welcome)

    private val AtlasViewModel.ui get() = state.value
    private fun AtlasViewModel.submit(text: String) {
        dispatch(Edit(text))
        dispatch(Submit)
    }

    @Test fun welcomeBlocksSearchUntilDismissed() {
        val model = create(welcome = true)
        assertTrue(model.ui.welcome)
        model.submit("test")
        assertTrue(calls.isEmpty())
        model.dispatch(WelcomeFinished)
        model.dispatch(WelcomeFinished)
        assertEquals(AtlasState(), model.ui)
    }

    @Test fun repeatLaunchIsIdleAndDoesNotFetch() {
        val model = create()
        model.dispatch(NextPage)
        model.dispatch(Back)
        model.dispatch(Retry)
        model.dispatch(OpenPokemon(25))
        assertEquals(AtlasState(), model.ui)
        assertTrue(calls.isEmpty())
    }

    @Test fun blankAndWhitespaceCannotBeSubmitted() {
        val model = create()
        for (input in listOf("", "   ", "\n")) {
            model.submit(input)
            assertFalse(model.ui.canSubmit)
        }
        assertTrue(calls.isEmpty())
    }

    @Test fun typingAloneNeverRequestsData() {
        val model = create()
        model.dispatch(Edit("P"))
        model.dispatch(Edit("Pika"))
        assertTrue(model.ui.canSubmit)
        assertTrue(calls.isEmpty())
        model.dispatch(Submit)
        assertEquals(PageRequest("pika", 0, 1), calls.single())
        assertEquals(SearchStatus.Ready, model.ui.status)
    }

    @Test fun suggestionSubmitsExactlyOnce() {
        val model = create()
        model.dispatch(Example("pika"))
        assertEquals("pika", model.ui.query)
        assertEquals("pika", model.ui.input)
        assertEquals(1, calls.size)
    }

    @Test fun emptyPageIsDifferentFromIdle() {
        val model = create { SpeciesPage(emptyList(), null) }
        model.submit("unknown")
        assertEquals(SearchStatus.Ready, model.ui.status)
        assertTrue(model.ui.species.isEmpty())
        assertNull(model.ui.nextOffset)
    }

    @Test fun clearingResultsRestoresInitialModulesAndRestartsPagination() {
        val model = create { if (it.offset == 0) page else last }
        val home = model.page.value
        model.submit("pika")
        model.dispatch(NextPage)
        val previousSearch = model.ui.searchId
        model.dispatch(Edit(""))
        model.dispatch(NextPage)
        model.dispatch(Retry)
        assertNotEquals(previousSearch, model.ui.searchId)
        assertEquals(AtlasState(searchId = model.ui.searchId), model.ui)
        assertEquals(home.copy(searchId = model.ui.searchId), model.page.value)
        model.dispatch(Example("char"))
        assertEquals(listOf("pika", "pika", "char"), calls.map { it.name })
        assertEquals(listOf(0, 1, 0), calls.map { it.offset })
    }

    @Test fun blankEditClearsAnEmptyResultOrFailureAndDisablesRetry() {
        val model = create {
            if (it.name == "error") throw failure
            SpeciesPage(emptyList(), null)
        }
        for (query in listOf("missing", "error")) {
            model.submit(query)
            model.dispatch(Edit("  "))
            model.dispatch(Retry)
            assertEquals(SearchStatus.Idle, model.ui.status)
            assertTrue(model.ui.query.isEmpty())
            assertFalse(model.ui.canSubmit)
        }
        assertEquals(listOf("missing", "error"), calls.map { it.name })
    }

    @Test fun clearingCancelsAnInFlightAppendAndDropsThePreviousPage() {
        var cancelled = false
        val model = create {
            if (it.offset == 0) page else try { awaitCancellation() } finally { cancelled = true }
        }
        model.submit("pika")
        model.dispatch(NextPage)
        model.dispatch(Edit(""))
        assertTrue(cancelled)
        assertEquals(AtlasState(searchId = model.ui.searchId), model.ui)
    }

    @Test fun lateSuccessOrFailureAfterClearingCannotReplaceRecommendations() {
        for (fails in listOf(false, true)) {
            lateinit var response: Continuation<SpeciesPage>
            val model = create { suspendCoroutine { response = it } }
            model.submit("pika")
            model.dispatch(Edit(""))
            if (fails) response.resumeWithException(failure) else response.resume(page)
            assertEquals(AtlasState(searchId = model.ui.searchId), model.ui)
        }
    }

    @Test fun loadingRejectsDuplicateSubmitsNextAndRetryButStillAcceptsEdits() {
        val waiting = CompletableDeferred<SpeciesPage>()
        val model = create { waiting.await() }
        model.submit(" pika ")
        assertEquals(SearchStatus.Loading, model.ui.status)
        assertFalse(model.ui.canSubmit)
        model.dispatch(Submit)
        model.dispatch(NextPage)
        model.dispatch(Retry)
        model.dispatch(Edit("char"))
        assertTrue(model.ui.canSubmit)
        waiting.complete(page)
        assertEquals(1, calls.size)
        assertEquals("char", model.ui.input)
        assertEquals("pika", model.ui.query)
    }

    @Test fun appendUsesSubmittedNameAndPreservesDraft() {
        val model = create { if (it.offset == 0) page else last }
        model.submit("PIKA")
        model.dispatch(Edit("char"))
        model.dispatch(NextPage)
        model.dispatch(NextPage)
        assertEquals(listOf(PageRequest("pika", 0, 1), PageRequest("pika", 1, 1)), calls)
        assertEquals(listOf(first, second), model.ui.species)
        assertEquals("char", model.ui.input)
        assertNull(model.ui.nextOffset)
        assertEquals(1L, model.ui.searchId)
    }

    @Test fun lastPageWithOverlappingIdDoesNotDuplicateCards() {
        val model = create { if (it.offset == 0) page else SpeciesPage(listOf(first, second), null) }
        model.submit("a")
        model.dispatch(NextPage)
        assertEquals(listOf(first, second), model.ui.species)
    }

    @Test fun newSearchClearsOldListAndResetsPagination() {
        val waiting = CompletableDeferred<SpeciesPage>()
        val model = create { if (it.name == "a") page else waiting.await() }
        model.submit("a")
        model.submit("b")
        assertEquals(2L, model.ui.searchId)
        assertTrue(model.ui.species.isEmpty())
        assertNull(model.ui.nextOffset)
        assertEquals(0, calls.last().offset)
        waiting.complete(last)
        assertEquals(listOf(second), model.ui.species)
    }

    @Test fun firstPageRetryUsesFailedQueryEvenAfterEdit() {
        val model = create { if (calls.size == 1) throw failure else page }
        model.submit("a")
        assertEquals(SearchStatus.Failed(SearchError.CONNECTION), model.ui.status)
        model.dispatch(Edit("b"))
        model.dispatch(Retry)
        assertEquals(listOf("a", "a"), calls.map { it.name })
        assertEquals("b", model.ui.input)
        assertEquals(SearchStatus.Ready, model.ui.status)
    }

    @Test fun appendFailureKeepsRowsAndRetryRepeatsOnlyFailedOffset() {
        val model = create {
            when (calls.size) {
                1 -> page
                2 -> throw failure
                else -> last
            }
        }
        model.submit("a")
        model.dispatch(NextPage)
        assertEquals(listOf(first), model.ui.species)
        assertEquals(1, model.ui.nextOffset)
        assertTrue(model.ui.status is SearchStatus.Failed)
        model.dispatch(NextPage)
        model.dispatch(Retry)
        assertEquals(listOf(0, 1, 1), calls.map { it.offset })
        assertEquals(listOf(first, second), model.ui.species)
    }

    @Test fun selectionUsesFormIdAndBackRestoresExactStateWithoutIo() {
        val model = create()
        model.submit("pi")
        val before = model.ui
        model.dispatch(OpenPokemon(999))
        assertNull(model.ui.selected)
        model.dispatch(OpenPokemon(81))
        assertEquals(Selection(first, belle), model.ui.selected)
        model.dispatch(Edit("ignored"))
        model.dispatch(Submit)
        model.dispatch(Back)
        assertEquals(before, model.ui)
        assertEquals(1, calls.size)
    }

    @Test fun pageArrivalDoesNotPopOpenDetailOrTriggerDuplicateAppend() {
        val waiting = CompletableDeferred<SpeciesPage>()
        val model = create { if (it.offset == 0) page else waiting.await() }
        model.submit("a")
        model.dispatch(NextPage)
        model.dispatch(NextPage)
        model.dispatch(OpenPokemon(25))
        waiting.complete(last)
        assertEquals(pikachu, model.ui.selected?.pokemon)
        model.dispatch(Back)
        assertEquals(listOf(first, second), model.ui.species)
        assertEquals(2, calls.size)
    }

    @Test fun newQueryCancelsInFlightWork() {
        var cancelled = false
        val model = create {
            if (it.name == "a") {
                try { awaitCancellation() } finally { cancelled = true }
            }
            last
        }
        model.submit("a")
        model.submit("b")
        assertTrue(cancelled)
        assertEquals(listOf(second), model.ui.species)
    }

    @Test fun evenNonCooperativeLateSuccessOrFailureCannotOverwriteNewResults() {
        for (fails in listOf(false, true)) {
            lateinit var old: Continuation<SpeciesPage>
            val model = create {
                if (it.name == "a") suspendCoroutine { previous -> old = previous } else last
            }
            model.submit("a")
            model.submit("b")
            if (fails) old.resumeWithException(failure) else old.resume(page)
            assertEquals("b", model.ui.query)
            assertEquals(SearchStatus.Ready, model.ui.status)
            assertEquals(listOf(second), model.ui.species)
        }
    }
}
