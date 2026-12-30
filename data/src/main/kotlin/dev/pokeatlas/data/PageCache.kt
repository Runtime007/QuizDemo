package dev.pokeatlas.data

import dev.pokeatlas.domain.PageRequest
import dev.pokeatlas.domain.SpeciesPage
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

/** Bounded, process-local cache of complete pages. No queries are written to disk. */
class PageCache(
    private val capacity: Int = 24,
    private val ttl: Duration = 10.minutes,
    private val clock: TimeSource = TimeSource.Monotonic,
) {
    private data class Entry(val page: SpeciesPage, val time: kotlin.time.TimeMark)
    private val pages = LinkedHashMap<PageRequest, Entry>(capacity, 0.75f, true)

    @Synchronized
    operator fun get(key: PageRequest): SpeciesPage? {
        val entry = pages[key] ?: return null
        if (entry.time.elapsedNow() < ttl) return entry.page
        pages.remove(key)
        return null
    }

    @Synchronized
    operator fun set(key: PageRequest, page: SpeciesPage) {
        pages[key] = Entry(page, clock.markNow())
        if (pages.size > capacity) pages.remove(pages.keys.first())
    }
}
