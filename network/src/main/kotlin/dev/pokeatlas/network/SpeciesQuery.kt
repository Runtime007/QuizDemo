package dev.pokeatlas.network

import kotlinx.serialization.Serializable

enum class Schema(internal val url: String, internal val prefix: String) {
    CURRENT("https://graphql.pokeapi.co/v1beta2", ""),
    LEGACY("https://beta.pokeapi.co/graphql/v1beta", "pokemon_v2_"),
}

// Only a fixed schema prefix varies. Search text is always passed through GraphQL variables.
internal fun Schema.document() = """
    query SearchSpecies(${'$'}pattern: String!, ${'$'}offset: Int!, ${'$'}limit: Int!) {
      species: ${prefix}pokemonspecies(
        where: {name: {_ilike: ${'$'}pattern}}
        order_by: {id: asc}
        offset: ${'$'}offset
        limit: ${'$'}limit
      ) {
        id
        name
        capture_rate
        color: ${prefix}pokemoncolor { id name }
        pokemon: ${prefix}pokemons(order_by: {id: asc}) {
          id
          name
          abilities: ${prefix}pokemonabilities(order_by: {slot: asc}) {
            id
            ability: ${prefix}ability { name }
          }
        }
      }
    }
""".trimIndent()

@Serializable
internal data class SearchRequest(val query: String, val variables: Variables)

@Serializable
internal data class Variables(val pattern: String, val offset: Int, val limit: Int)

internal fun substringPattern(name: String) = buildString {
    append('%')
    for (character in name) {
        if (character in "\\%_") append('\\')
        append(character)
    }
    append('%')
}
