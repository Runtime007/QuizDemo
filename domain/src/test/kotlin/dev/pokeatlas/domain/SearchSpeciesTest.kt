package dev.pokeatlas.domain

import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class SearchSpeciesTest {
    private val requests = mutableListOf<PageRequest>()
    private val page = SpeciesPage(emptyList(), null)
    private val search = SearchSpecies({ requests.add(it); page })

    @Test fun normalizedNameFirstPageAndResultArePropagated() = runTest {
        assertSame(page, search("   PIka\n"))
        assertEquals(PageRequest("pika", 0, 6), requests.single())
    }

    @Test fun paginationPreservesOffsetAndCustomSize() = runTest {
        SearchSpecies({ requests.add(it); page }, pageSize = 3)("Mr-Mime", offset = 9)
        assertEquals(PageRequest("mr-mime", 9, 3), requests.single())
    }

    @Test fun whitespaceDoesNotReachRepository() = runTest {
        assertTrue(runCatching { search(" \t  ") }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(requests.isEmpty())
    }

    @Test fun invalidOffsetsAndSizesFailBeforeIo() {
        listOf(-1, Int.MAX_VALUE).forEach { offset ->
            assertThrows(IllegalArgumentException::class.java) { PageRequest("a", offset, 6) }
        }
        listOf(0, -1, 51).forEach { size ->
            assertThrows(IllegalArgumentException::class.java) { PageRequest("a", 0, size) }
        }
    }

    @Test fun allApiColorsAreRecognizedIgnoringCase() {
        for (color in SpeciesColor.entries) {
            assertEquals(color, SpeciesColor.fromWire("  ${color.name.lowercase()}  "))
        }
    }

    @Test fun absentOrNewColorHasAnExplicitFallback() {
        for (name in listOf(null, " ", "turquoise")) assertEquals(SpeciesColor.UNKNOWN, SpeciesColor.fromWire(name))
    }
}
