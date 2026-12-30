package dev.pokeatlas

import dev.pokeatlas.sdui.LayoutCatalog
import dev.pokeatlas.sdui.LayoutIssue
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LayoutSourceTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun noOverrideOrMissingFileUsesBundledTemplate() {
        assertSame(LayoutCatalog.bundled, LayoutSource(null).load())
        assertSame(LayoutCatalog.bundled, LayoutSource(temp.root.resolve("missing")).load())
    }

    @Test fun oversizedOverrideIsRejectedBeforeParsing() {
        val file = temp.newFile().apply { writeText(" ".repeat(LayoutCatalog.MAX_BYTES + 1)) }
        assertSame(LayoutCatalog.bundled, LayoutSource(file).load())
    }

    @Test fun invalidFileStillProducesBothPages() {
        val file = temp.newFile().apply { writeText("{") }
        val layout = LayoutSource(file).load()
        assertEquals(listOf(LayoutIssue.INVALID_DOCUMENT), layout.issues)
        assertEquals(LayoutCatalog.bundled.search, layout.search)
        assertEquals(LayoutCatalog.bundled.detail, layout.detail)
    }

    @Test fun aValidPrivateFileOverridesTheBundledTemplate() {
        val json = checkNotNull(javaClass.getResourceAsStream("/atlas/layout.json"))
            .bufferedReader().use { it.readText() }
        val file = temp.newFile().apply { writeText(json.replace("pika", "mew")) }
        val layout = LayoutSource(file).load()
        assertEquals("mew", layout.search.modules.first { it.id == "suggestions" }.examples.first())
        assertTrue(layout.issues.isEmpty())
    }
}
