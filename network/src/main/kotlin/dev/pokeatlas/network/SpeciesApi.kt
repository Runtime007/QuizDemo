package dev.pokeatlas.network

import kotlinx.serialization.Serializable
import java.io.IOException

fun interface SpeciesApi {
    suspend fun search(name: String, offset: Int, limit: Int): List<SpeciesDto>
}

@Serializable
data class SpeciesDto(
    val id: Int,
    val name: String,
    val capture_rate: Int?,
    val color: NamedDto?,
    val pokemon: List<PokemonDto>,
)

@Serializable
data class PokemonDto(val id: Int, val name: String, val abilities: List<AbilitySlotDto>)

@Serializable
data class AbilitySlotDto(val ability: NamedDto?)

@Serializable
data class NamedDto(val name: String)

class HttpException(val status: Int) : IOException("HTTP $status")
class GraphQlException : IOException("GraphQL returned errors")
class InvalidPayloadException(cause: Throwable? = null) : IOException("Malformed response", cause)
