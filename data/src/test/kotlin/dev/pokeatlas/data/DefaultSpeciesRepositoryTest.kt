package dev.pokeatlas.data

import dev.pokeatlas.domain.*
import dev.pokeatlas.network.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource

class DefaultSpeciesRepositoryTest {
    private val key = PageRequest("pika", 2, 2)
    private fun row(id: Int) = SpeciesDto(id, "species-$id", 190, NamedDto("yellow"), emptyList())

    @Test fun lookaheadIsNotRenderedAndNextOffsetDoesNotSkipIt() = runTest {
        val repository = DefaultSpeciesRepository({ name, offset, limit ->
            assertEquals("pika", name)
            assertEquals(2, offset)
            assertEquals(3, limit)
            listOf(row(3), row(4), row(5))
        })
        val page = repository.search(key)
        assertEquals(listOf(3, 4), page.items.map { it.id })
        assertEquals(4, page.nextOffset)
    }

    @Test fun fullFinalPageDoesNotOfferAnEmptyNextPage() = runTest {
        val repository = DefaultSpeciesRepository({ _, _, _ -> listOf(row(3), row(4)) })
        assertNull(repository.search(key).nextOffset)
    }

    @Test fun emptySearchResultsAreCached() = runTest {
        var calls = 0
        val repository = DefaultSpeciesRepository({ _, _, _ -> calls++; emptyList() })
        assertEquals(SpeciesPage(emptyList(), null), repository.search(key))
        repository.search(key)
        assertEquals(1, calls)
    }

    @Test fun formsKeepTheirOwnAbilitiesAndDropNullsAndDuplicates() = runTest {
        val first = PokemonDto(25, "pikachu", listOf("static", " ", null, "static", " lightning-rod ")
            .map { AbilitySlotDto(it?.let(::NamedDto)) })
        val other = PokemonDto(81, "pikachu-belle", emptyList())
        val wire = row(25).copy(name = "pikachu", pokemon = listOf(first, first, other))
        val repository = DefaultSpeciesRepository({ _, _, _ -> listOf(wire) })
        assertEquals(Species(25, "pikachu", 190, SpeciesColor.YELLOW, listOf(
            Pokemon(25, "pikachu", listOf("static", "lightning-rod")),
            Pokemon(81, "pikachu-belle", emptyList()),
        )), repository.search(key).items.single())
    }

    @Test fun nullColorAndRateAndMissingFormsAreSafe() = runTest {
        val repository = DefaultSpeciesRepository({ _, _, _ -> listOf(row(1).copy(color = null, capture_rate = null)) })
        val species = repository.search(key).items.single()
        assertNull(species.captureRate)
        assertEquals(SpeciesColor.UNKNOWN, species.color)
        assertTrue(species.pokemon.isEmpty())
    }

    @Test fun invalidNamesAndIdsFailMapping() = runTest {
        for (item in listOf(row(0), row(1).copy(name = " "),
            row(1).copy(pokemon = listOf(PokemonDto(2, " ", emptyList()))),
            row(1).copy(pokemon = listOf(PokemonDto(0, "a", emptyList()))))) {
            val repository = DefaultSpeciesRepository({ _, _, _ -> listOf(item) })
            val failure = runCatching { repository.search(key) }.exceptionOrNull() as SearchException
            assertEquals(SearchError.INVALID_RESPONSE, failure.reason)
        }
    }

    @Test fun allTransportFailuresMapToActionableErrorsAndKeepCause() = runTest {
        val cases = mapOf(IOException() to SearchError.CONNECTION, HttpException(429) to SearchError.BUSY,
            HttpException(502) to SearchError.SERVICE, GraphQlException() to SearchError.SERVICE,
            InvalidPayloadException() to SearchError.INVALID_RESPONSE)
        for ((source, reason) in cases) {
            val repository = DefaultSpeciesRepository({ _, _, _ -> throw source })
            val failure = runCatching { repository.search(key) }.exceptionOrNull() as SearchException
            assertEquals(reason, failure.reason)
            assertSame(source, failure.cause)
        }
    }

    @Test fun failuresAreNotCachedAndRetryCanSucceed() = runTest {
        var failed = false
        val repository = DefaultSpeciesRepository({ _, _, _ ->
            if (!failed) {
                failed = true
                throw IOException()
            }
            listOf(row(1))
        })
        assertTrue(runCatching { repository.search(key) }.isFailure)
        assertEquals(1, repository.search(key).items.size)
    }

    @Test fun cancellationIsNotTranslatedIntoAnError() = runTest {
        val repository = DefaultSpeciesRepository({ _, _, _ -> throw CancellationException() })
        assertTrue(runCatching { repository.search(key) }.exceptionOrNull() is CancellationException)
    }

    @Test fun cacheSeparatesQueryOffsetAndPageSize() = runTest {
        var calls = 0
        val repository = DefaultSpeciesRepository({ _, _, _ -> listOf(row(++calls)) })
        for (request in listOf(key, key.copy(name = "abc"), key.copy(offset = 4), key.copy(size = 8))) {
            assertSame(repository.search(request), repository.search(request))
        }
        assertEquals(4, calls)
    }

    @Test fun ttlUsesMonotonicTime() {
        val clock = TestTimeSource()
        val cache = PageCache(clock = clock)
        cache[key] = SpeciesPage(emptyList(), null)
        clock += 9.minutes
        assertNotNull(cache[key])
        clock += 1.minutes
        assertNull(cache[key])
    }

    @Test fun cacheEvictsLeastRecentlyReadPage() {
        val cache = PageCache(capacity = 2)
        val second = key.copy(offset = 4)
        val page = SpeciesPage(emptyList(), null)
        cache[key] = page
        cache[second] = page
        assertSame(page, cache[key])
        cache[key.copy(offset = 6)] = page
        assertNull(cache[second])
        assertSame(page, cache[key])
    }
}
