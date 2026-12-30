package dev.pokeatlas

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.pokeatlas.domain.*
import dev.pokeatlas.feature.AtlasPageMapper
import dev.pokeatlas.feature.AtlasViewModel
import dev.pokeatlas.sdui.LayoutCatalog
import dev.pokeatlas.ui.AtlasApp
import dev.pokeatlas.ui.R
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AtlasFlowTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun label(id: Int) = context.getString(id)
    private val input get() = compose.onNode(hasSetTextAction())
    private val search get() = compose.onNodeWithText(label(R.string.search))
    private val list get() = compose.onNode(hasScrollToIndexAction())
    private val requests = mutableListOf<PageRequest>()
    private fun row(id: Int) = Species(id, "species-$id", 190, SpeciesColor.YELLOW, listOf(
        Pokemon(id, "form-$id", listOf("static", "lightning-rod")),
    ))

    private fun render(
        welcome: Boolean = false,
        mapper: AtlasPageMapper = AtlasPageMapper(),
        onWelcomeFinished: () -> Unit = {},
        answer: suspend (PageRequest) -> SpeciesPage,
    ) {
        val model = AtlasViewModel(SearchSpecies({ requests.add(it); answer(it) }), welcome, mapper, onWelcomeFinished)
        compose.setContent { AtlasApp(model.page.collectAsState().value, model::dispatch) }
    }

    @Test fun welcomeAppearsOnlyOnceAndDismissesItself() {
        val testStore = context.getSharedPreferences("test-onboarding", Context.MODE_PRIVATE)
        testStore.edit().clear().apply()
        compose.mainClock.autoAdvance = false
        val onboarding = Onboarding(testStore)
        render(onboarding.firstLaunch, onWelcomeFinished = onboarding::markShown) { error("Unexpected fetch") }
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText(label(R.string.welcome)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.brand)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.welcome_message)).assertIsDisplayed()
        compose.mainClock.advanceTimeBy(1900)
        compose.onNodeWithText(label(R.string.welcome)).assertIsDisplayed()
        assertTrue(onboarding.firstLaunch)
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.autoAdvance = true
        search.assertIsDisplayed()
        assertFalse(Onboarding(testStore).firstLaunch)
        context.deleteSharedPreferences("test-onboarding")
    }

    @Test fun emptyInputAndWhitespaceDisableSearchAndTypingWaitsForSubmit() {
        render { error("Unexpected fetch") }
        search.assertIsNotEnabled()
        input.performTextInput("  ")
        search.assertIsNotEnabled()
        input.performTextReplacement("Pika")
        search.assertIsEnabled()
        compose.onNodeWithContentDescription(label(R.string.clear)).performClick()
        search.assertIsNotEnabled()
        assertTrue(requests.isEmpty())
    }

    @Test fun clearButtonRestoresRecommendationsAtTheTopAfterScrollingResults() {
        render { SpeciesPage((1..6).map(::row), 6) }
        compose.onNodeWithText("char").performClick()
        list.performScrollToNode(hasText(label(R.string.more)))
        compose.onNodeWithContentDescription(label(R.string.clear)).performClick()
        search.assertIsNotEnabled()
        compose.onNodeWithText(label(R.string.explore)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.more)).assertDoesNotExist()
        compose.onNodeWithText("form-6").assertDoesNotExist()
        compose.onNodeWithText("eevee").performScrollTo().performClick()
        assertEquals(listOf("char", "eevee"), requests.map { it.name })
        assertEquals(listOf(0, 0), requests.map { it.offset })
    }

    @Test fun deletingTheLastCharacterWhileLoadingRestoresHomeAndKeepsTypingFocus() {
        val answer = CompletableDeferred<SpeciesPage>()
        render { answer.await() }
        input.performTextInput("a")
        search.performClick()
        compose.onNodeWithText(label(R.string.loading)).assertIsDisplayed()
        input.performClick().performTextClearance()
        answer.complete(SpeciesPage(listOf(row(1)), null))
        compose.onNodeWithText(label(R.string.explore)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.loading)).assertDoesNotExist()
        compose.onNodeWithText("form-1").assertDoesNotExist()
        search.assertIsNotEnabled()
        input.assertIsFocused().performTextInput("pi")
        input.assertTextContains("pi")
        assertEquals(1, requests.size)
    }

    @Test fun loadingThenEmptyResultRendersForKeyboardSubmit() {
        val answer = CompletableDeferred<SpeciesPage>()
        render { answer.await() }
        input.performTextInput("missing")
        input.performImeAction()
        compose.onNodeWithText(label(R.string.loading)).assertIsDisplayed()
        answer.complete(SpeciesPage(emptyList(), null))
        compose.onNodeWithText(context.getString(R.string.no_results, "missing")).assertIsDisplayed()
        assertEquals("missing", requests.single().name)
    }

    @Test fun firstResultIsAtTopEvenAfterAnAsynchronousSearch() {
        val answer = CompletableDeferred<SpeciesPage>()
        render { answer.await() }
        input.performTextInput("char")
        search.performClick()
        compose.onNodeWithText(label(R.string.loading)).assertIsDisplayed()
        answer.complete(SpeciesPage((1..6).map(::row), 6))
        compose.onNodeWithText("species-1").assertIsDisplayed()
        compose.onNodeWithText("form-1").assertIsDisplayed()
        compose.onNodeWithText(label(R.string.more)).assertIsNotDisplayed()
    }

    @Test fun paginationAndBackRestoreExactRowAndAvoidRefetch() {
        render {
            if (it.offset == 0) SpeciesPage((1..6).map(::row), 6)
            else SpeciesPage((7..10).map(::row), null)
        }
        input.performTextInput("char")
        search.performClick()
        list.performScrollToNode(hasText(label(R.string.more)))
        compose.onNodeWithText(label(R.string.more)).performClick()
        list.performScrollToNode(hasText("form-9"))
        val form = compose.onNodeWithText("form-9")
        val bounds = form.fetchSemanticsNode().boundsInRoot
        form.performClick()
        compose.onNodeWithText(label(R.string.abilities)).assertIsDisplayed()
        compose.onNodeWithText("static").assertExists()
        compose.onNodeWithText("lightning-rod").assertExists()
        compose.onNodeWithContentDescription(label(R.string.back)).performClick()
        form.assertIsDisplayed()
        assertEquals(bounds, form.fetchSemanticsNode().boundsInRoot)
        input.assertTextContains("char")
        assertEquals(listOf(0, 6), requests.map { it.offset })
    }

    @Test fun failedAppendCanBeRetriedWithoutReplacingExistingResults() {
        render {
            when (requests.size) {
                1 -> SpeciesPage(listOf(row(1)), 1)
                2 -> throw SearchException(SearchError.CONNECTION, Exception())
                else -> SpeciesPage(listOf(row(2)), null)
            }
        }
        input.performTextInput("pi")
        search.performClick()
        compose.onNodeWithText(label(R.string.more)).performClick()
        compose.onNodeWithText(label(R.string.offline)).assertIsDisplayed()
        compose.onNodeWithText("form-1").assertIsDisplayed()
        compose.onNodeWithText(label(R.string.retry)).performClick()
        compose.onNodeWithText("form-2").assertIsDisplayed()
        compose.onNodeWithText("form-1").assertIsDisplayed()
        assertEquals(listOf(0, 1, 1), requests.map { it.offset })
    }

    @Test fun selectingDifferentFormsShowsOnlyThatFormsAbilitiesAndSystemBackWorks() {
        val species = row(25).copy(pokemon = listOf(
            Pokemon(25, "pikachu", listOf("static")),
            Pokemon(81, "pikachu-belle", listOf("lightning-rod")),
        ))
        render { SpeciesPage(listOf(species), null) }
        input.performTextInput("pika")
        search.performClick()
        compose.onNodeWithText("pikachu-belle").performClick()
        compose.onNodeWithText("lightning-rod").assertExists()
        compose.onNodeWithText("static").assertDoesNotExist()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        compose.onNodeWithText("pikachu").performClick()
        compose.onNodeWithText("static").assertExists()
        compose.onNodeWithText("lightning-rod").assertDoesNotExist()
        assertEquals(1, requests.size)
    }

    @Test fun sameApkCanReorderComponentsAndPrefillInsteadOfSubmitting() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val layout = LayoutCatalog.parse(assets.open("demo.json").bufferedReader().use { it.readText() })
        render(mapper = AtlasPageMapper(layout)) { SpeciesPage(listOf(row(25)), null) }
        val suggestion = compose.onNodeWithText("mew")
        suggestion.assertIsDisplayed()
        val intro = compose.onNodeWithText(label(R.string.explore))
        assertTrue(suggestion.fetchSemanticsNode().boundsInRoot.top < intro.fetchSemanticsNode().boundsInRoot.top)
        suggestion.performClick()
        input.assertTextContains("mew")
        assertTrue(requests.isEmpty())
        search.performClick()
        compose.onNodeWithText("form-25").performClick()
        val ability = compose.onNodeWithText("static").fetchSemanticsNode().boundsInRoot
        val hero = compose.onNodeWithText("form-25").fetchSemanticsNode().boundsInRoot
        assertTrue(ability.top < hero.top)
        compose.onNodeWithContentDescription(label(R.string.back)).performClick()
        compose.onNodeWithText("form-25").assertIsDisplayed()
        compose.onNodeWithContentDescription(label(R.string.clear)).performClick()
        suggestion.assertIsDisplayed().performClick()
        input.assertTextContains("mew")
        assertEquals(1, requests.size)
    }

    @Test fun unsupportedDocumentStillOffersWorkingSearchAndDetail() {
        val invalid = LayoutCatalog.parse("""{"version":999,"pages":[]}""")
        render(mapper = AtlasPageMapper(invalid)) { SpeciesPage(listOf(row(1)), null) }
        input.performTextInput("a")
        search.performClick()
        compose.onNodeWithText("form-1").performClick()
        compose.onNodeWithText("lightning-rod").assertExists()
        compose.onNodeWithContentDescription(label(R.string.back)).performClick()
        input.assertTextContains("a")
    }
}
