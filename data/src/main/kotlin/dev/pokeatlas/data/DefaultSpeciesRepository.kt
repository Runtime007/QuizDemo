package dev.pokeatlas.data

import dev.pokeatlas.domain.PageRequest
import dev.pokeatlas.domain.Pokemon
import dev.pokeatlas.domain.SearchError
import dev.pokeatlas.domain.SearchException
import dev.pokeatlas.domain.Species
import dev.pokeatlas.domain.SpeciesColor
import dev.pokeatlas.domain.SpeciesPage
import dev.pokeatlas.domain.SpeciesRepository
import dev.pokeatlas.network.GraphQlException
import dev.pokeatlas.network.HttpException
import dev.pokeatlas.network.InvalidPayloadException
import dev.pokeatlas.network.SpeciesApi
import dev.pokeatlas.network.SpeciesDto
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException

class DefaultSpeciesRepository(
    private val api: SpeciesApi,
    private val cache: PageCache = PageCache(),
) : SpeciesRepository {
    override suspend fun search(request: PageRequest): SpeciesPage {
        cache[request]?.let { return it }
        try {
            // One lookahead row avoids an extra request on exact multiples of the page size.
            val rows = api.search(request.name, request.offset, request.size + 1)
            currentCoroutineContext().ensureActive()
            val page = SpeciesPage(
                items = rows.take(request.size).map { it.toDomain() },
                nextOffset = if (rows.size > request.size) request.offset + request.size else null,
            )
            cache[request] = page
            return page
        } catch (error: IOException) {
            val reason = when (error) {
                is HttpException -> if (error.status == 429) SearchError.BUSY else SearchError.SERVICE
                is GraphQlException -> SearchError.SERVICE
                is InvalidPayloadException -> SearchError.INVALID_RESPONSE
                else -> SearchError.CONNECTION
            }
            throw SearchException(reason, error)
        }
    }
}

private fun SpeciesDto.toDomain(): Species {
    if (id <= 0 || name.isBlank()) throw InvalidPayloadException()
    return Species(
        id = id,
        name = name.trim(),
        captureRate = capture_rate,
        color = SpeciesColor.fromWire(color?.name),
        pokemon = pokemon.distinctBy { it.id }.map { entry ->
            if (entry.id <= 0 || entry.name.isBlank()) throw InvalidPayloadException()
            Pokemon(
                id = entry.id,
                name = entry.name.trim(),
                abilities = entry.abilities.mapNotNull { it.ability?.name?.trim() }
                    .filter { it.isNotEmpty() }.distinct(),
            )
        },
    )
}
