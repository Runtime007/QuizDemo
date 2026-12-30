package dev.pokeatlas.sdui

import org.junit.Assert.*
import org.junit.Test

class LayoutCatalogTest {
    private fun resource(path: String) = checkNotNull(javaClass.getResourceAsStream(path))
        .bufferedReader().use { it.readText() }
    private val default = LayoutCatalog.bundled
    private val source = resource("/atlas/layout.json")
    private fun insertBeforeIntro(module: String) = LayoutCatalog.parse(
        source.replace("""{ "id": "intro",""", """$module, { "id": "intro","""),
    )

    @Test fun packagedLayoutIsSelfContainedAndValid() {
        val result = LayoutCatalog.parse(source)
        assertTrue(result.issues.isEmpty())
        assertEquals(listOf("logo", "search"), result.search.header.map { it.id })
        assertEquals(listOf("hero", "abilities"), result.detail.modules.map { it.id })
        assertEquals(default.search, result.search)
    }

    @Test fun demoFileChangesOrderAndActionAndSkipsFutureComponent() {
        val layout = LayoutCatalog.parse(resource("/demo.json"))
        assertEquals(listOf("tip", "popular", "intro"), layout.search.modules.take(3).map { it.id })
        assertEquals(Visibility.IDLE, layout.search.modules.first().visibility)
        assertEquals(SuggestionAction.PREFILL, layout.search.modules[1].action)
        assertEquals(listOf("mew", "ditto", "char"), layout.search.modules[1].examples)
        assertEquals(listOf("skills", "hero"), layout.detail.modules.map { it.id })
        assertEquals(listOf(LayoutIssue.SKIPPED_MODULE), layout.issues)
    }

    @Test fun malformedRootAndExcessivelyLargeInputFallBack() {
        for (text in listOf("", "{", "null", "[]", " ".repeat(LayoutCatalog.MAX_BYTES + 1),
            "错".repeat(LayoutCatalog.MAX_BYTES / 2))) {
            val layout = LayoutCatalog.parse(text)
            assertEquals(default.search, layout.search)
            assertEquals(default.detail, layout.detail)
            assertEquals(listOf(LayoutIssue.INVALID_DOCUMENT), layout.issues)
        }
    }

    @Test fun unsupportedRootVersionCannotPartiallyApply() {
        val result = LayoutCatalog.parse("""{"version":2,"pages":[]}""")
        assertEquals(listOf(LayoutIssue.UNSUPPORTED_VERSION), result.issues)
        assertEquals(default.search, result.search)
        assertEquals(default.detail, result.detail)
    }

    @Test fun invalidRequiredModuleOnlyRestoresItsPage() {
        for (missing in listOf("SEARCH_BAR", "SPECIES_CARD", "LOADING", "ERROR", "PAGINATION", "EMPTY")) {
            val result = LayoutCatalog.parse(resource("/demo.json").replace(missing, "FUTURE"))
            assertEquals(default.search, result.search)
            assertEquals("skills", result.detail.modules.first().id)
            assertTrue(LayoutIssue.INVALID_PAGE in result.issues)
        }
    }

    @Test fun pageVersionIsIndependentOfDocumentAndOtherPages() {
        val result = LayoutCatalog.parse(resource("/demo.json")
            .replace(""""pageId": "detail"""", """"pageId": "detail", "version": 2"""))
        assertEquals("tip", result.search.modules.first().id)
        assertEquals(default.detail, result.detail)
    }

    @Test fun requiredBackActionCannotBeRemoved() {
        val result = LayoutCatalog.parse(resource("/demo.json").replace("BACK", "NOTICE"))
        assertEquals(default.detail, result.detail)
        assertEquals("tip", result.search.modules.first().id)
    }

    @Test fun eachInvalidOptionalBlockIsIndependentlySkipped() {
        for (item in listOf(
            "null", "4", "[]", "{}", """{"type":"NOTICE","id":"my id","text":"hello"}""",
            """{"type":"NOTICE","id":"a","text":"  "}""",
            """{"type":"NOTICE","id":"a","text":"hello","version":2}""",
            """{"type":"BACK","id":"oops"}""",
            """{"type":"SEARCH_BAR","id":"misplaced"}""",
            """{"type":"SUGGESTIONS","id":"a","action":"RUN","examples":["ok"]}""",
            """{"type":"SUGGESTIONS","id":"a","examples":["bad query"]}""",
            """{"type":"NOTICE","id":"a","text":"hi","action":"SEARCH"}""",
        )) {
            val result = insertBeforeIntro(item)
            assertEquals(item, default.search, result.search)
            assertEquals(item, listOf(LayoutIssue.SKIPPED_MODULE), result.issues)
        }
    }

    @Test fun duplicateIdsIncludingHeaderAndMultipleSingletonsAreNotRendered() {
        val layout = insertBeforeIntro("""{"id":"search","type":"NOTICE","text":"x"},
            {"id":"intro-2","type":"INTRO"}""")
        assertEquals(2, layout.issues.size)
        val all = layout.search.header + layout.search.modules
        assertEquals(all.size, all.map { it.id }.distinct().size)
        assertEquals("intro-2", all.single { it.type == ComponentType.INTRO }.id)
    }

    @Test fun multipleNoticesAndUnrecognizedMetadataAreAllowed() {
        val layout = insertBeforeIntro("""{"id":"n","type":"NOTICE","text":"first","future":42},
            {"id":"m","type":"NOTICE","text":"second"}""")
        assertTrue(layout.issues.isEmpty())
        assertEquals(listOf("first", "second"), layout.search.modules.take(2).map { it.text })
    }

    @Test fun missingAndDuplicatePagesUseDefault() {
        val layout = LayoutCatalog.parse(source.replace("detail", "search"))
        assertEquals(listOf(LayoutIssue.INVALID_PAGE, LayoutIssue.INVALID_PAGE), layout.issues)
        assertEquals(default.search, layout.search)
        assertEquals(default.detail, layout.detail)
    }

    @Test fun excessiveModuleCountFallsBack() {
        val layout = insertBeforeIntro((1..33).joinToString(",") {
            """{"id":"n$it","type":"NOTICE","text":"x"}"""
        })
        assertEquals(default.search, layout.search)
        assertTrue(LayoutIssue.INVALID_PAGE in layout.issues)
    }
}
