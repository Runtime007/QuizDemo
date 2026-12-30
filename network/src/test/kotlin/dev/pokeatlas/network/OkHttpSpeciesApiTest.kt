package dev.pokeatlas.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.TimeUnit

class OkHttpSpeciesApiTest {
    private val server = MockWebServer()
    private val client = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build()
    private fun api(schema: Schema = Schema.CURRENT) =
        OkHttpSpeciesApi(client, schema, server.url("/graphql").toString())

    @Before fun start() = server.start()
    @After fun stop() = server.shutdown()

    private fun request(response: String, status: Int = 200, schema: Schema = Schema.CURRENT): List<SpeciesDto> {
        server.enqueue(MockResponse().setResponseCode(status).setBody(response))
        return runBlocking { api(schema).search("pika", 6, 7) }
    }

    @Test fun currentEndpointAndFieldsMatchPublicSchema() {
        assertEquals("https://graphql.pokeapi.co/v1beta2", Schema.CURRENT.url)
        request(emptyPage)
        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/graphql", recorded.path)
        assertTrue(recorded.getHeader("Content-Type")!!.startsWith("application/json"))
        val body = Json.parseToJsonElement(recorded.body.readUtf8()).jsonObject
        val query = body.getValue("query").jsonPrimitive.content
        assertTrue(query.contains("species: pokemonspecies("))
        assertTrue(query.contains("where: {name: {_ilike: \$pattern}}"))
        assertTrue(query.contains("order_by: {id: asc}"))
        assertTrue(query.contains("order_by: {slot: asc}"))
        assertFalse(query.contains("pokemon_v2_"))
        assertFalse(query.contains("pika"))
        assertEquals(Json.parseToJsonElement("""{"pattern":"%pika%","offset":6,"limit":7}"""), body["variables"])
    }

    @Test fun originalQuizEndpointAndAllRelationshipsAreSupported() {
        assertEquals("https://beta.pokeapi.co/graphql/v1beta", Schema.LEGACY.url)
        val result = request(pikachu, schema = Schema.LEGACY)
        assertEquals(25, result.single().id)
        val query = server.takeRequest().body.readUtf8()
        for (type in listOf("pokemonspecies(", "pokemoncolor ", "pokemons(", "pokemonabilities(", "ability ")) {
            assertTrue(query.contains("pokemon_v2_$type"))
        }
    }

    @Test fun searchTextIsAlwaysBoundAndWildcardsAreEscaped() {
        val input = "x%_\\\") { test"
        server.enqueue(MockResponse().setBody(emptyPage))
        runBlocking { api().search(input, 0, 4) }
        val body = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertFalse(body.getValue("query").jsonPrimitive.content.contains("test"))
        assertEquals("%x\\%\\_\\\\\") { test%", body.getValue("variables").jsonObject["pattern"]!!.jsonPrimitive.content)
    }

    @Test fun nestedAbilitiesAndOptionalMetadataDecode() {
        val species = request(pikachu).single()
        assertEquals(190, species.capture_rate)
        assertEquals("yellow", species.color?.name)
        assertEquals(listOf("pikachu", "pikachu-belle"), species.pokemon.map { it.name })
        assertEquals(listOf("static", "lightning-rod"),
            species.pokemon.first().abilities.map { it.ability?.name })
        assertNull(species.pokemon.last().abilities.single().ability)
    }

    @Test fun emptyArrayIsAValidResult() = assertTrue(request(emptyPage).isEmpty())

    @Test fun serverErrorIsNotAnEmptyPage() {
        val error = assertThrows(HttpException::class.java) { request("unavailable", 503) }
        assertEquals(503, error.status)
    }

    @Test fun rateLimitStatusIsPreserved() {
        assertEquals(429, assertThrows(HttpException::class.java) { request("", 429) }.status)
    }

    @Test fun errorsEvenWithPartialDataAreNotCachedAsSuccess() {
        assertThrows(GraphQlException::class.java) {
            request("""{"data":{"species":[]},"errors":[{"message":"access denied"}]}""")
        }
    }

    @Test fun missingOrMalformedDataIsAnError() {
        listOf("invalid", "{}", """{"data":null}""", """{"data":{"species":null}}""",
            """{"data":{"species":[{"id":"not-an-id"}]}}""").forEach {
            assertThrows(InvalidPayloadException::class.java) { request(it) }
        }
    }

    @Test fun disconnectDuringResponseFailsWithoutReturningPartialData() {
        server.enqueue(MockResponse().setBody(pikachu).setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY))
        val error = assertThrows(IOException::class.java) {
            runBlocking { api().search("pika", 0, 7) }
        }
        assertFalse(error is InvalidPayloadException)
        assertEquals(1, server.requestCount)
    }

    @Test fun cancellationCancelsOkHttpCall() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val pending = async(Dispatchers.IO) { api().search("eevee", 0, 7) }
        assertNotNull(server.takeRequest(4, TimeUnit.SECONDS))
        val call = client.dispatcher.runningCalls().single()
        pending.cancelAndJoin()
        assertTrue(call.isCanceled())
    }

    companion object {
        private const val emptyPage = """{"data":{"species":[]}}"""
        private const val pikachu = """{"data":{"species":[
            {"id":25,"name":"pikachu","capture_rate":190,"color":{"id":10,"name":"yellow"},
             "pokemon":[
                {"id":25,"name":"pikachu","abilities":[
                    {"id":54,"ability":{"name":"static"}},
                    {"id":55,"ability":{"name":"lightning-rod"}}]},
                {"id":10081,"name":"pikachu-belle","abilities":[{"ability":null}]}]}
            ]}}"""
    }
}
