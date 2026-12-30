package dev.pokeatlas.domain

data class PageRequest(val name: String, val offset: Int, val size: Int) {
    init {
        require(name.isNotBlank())
        require(size in 1..50)
        require(offset in 0..(Int.MAX_VALUE - size))
    }
}

data class SpeciesPage(val items: List<Species>, val nextOffset: Int?)

enum class SearchError { CONNECTION, BUSY, SERVICE, INVALID_RESPONSE }
class SearchException(val reason: SearchError, cause: Throwable) : Exception(reason.name, cause)

fun interface SpeciesRepository {
    /** Returns a page for a normalized query. Recoverable failures throw [SearchException]. */
    suspend fun search(request: PageRequest): SpeciesPage
}

class SearchSpecies(private val repository: SpeciesRepository, private val pageSize: Int = 6) {
    suspend operator fun invoke(name: String, offset: Int = 0): SpeciesPage =
        repository.search(PageRequest(name.trim().lowercase(), offset, pageSize))
}
