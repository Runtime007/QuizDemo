package dev.pokeatlas.network

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resumeWithException

@Serializable
private data class Envelope(val data: SearchData? = null, val errors: List<JsonElement>? = null)

@Serializable
private data class SearchData(val species: List<SpeciesDto>?)

class OkHttpSpeciesApi internal constructor(
    private val client: Call.Factory,
    schema: Schema,
    private val endpoint: String = schema.url,
) : SpeciesApi {
    constructor(schema: Schema = Schema.CURRENT) : this(
        OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build(),
        schema,
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val document = schema.document()

    override suspend fun search(name: String, offset: Int, limit: Int): List<SpeciesDto> {
        val payload = SearchRequest(document, Variables(substringPattern(name), offset, limit))
        val request = Request.Builder().url(endpoint)
            .post(json.encodeToString(payload).toRequestBody("application/json".toMediaType()))
            .build()
        return client.newCall(request).awaitSpecies()
    }

    private suspend fun Call.awaitSpecies(): List<SpeciesDto> =
        suspendCancellableCoroutine { result ->
            result.invokeOnCancellation { cancel() }
            enqueue(object : Callback {
                override fun onResponse(call: Call, response: Response) {
                    // Parse and close the response on OkHttp's worker before resuming the caller.
                    result.resumeWith(runCatching { response.use(::decodePage) })
                }

                override fun onFailure(call: Call, e: IOException) = result.resumeWithException(e)
            })
        }

    private fun decodePage(response: Response): List<SpeciesDto> {
        if (!response.isSuccessful) throw HttpException(response.code)
        val body = response.body?.string() ?: throw InvalidPayloadException()
        val envelope = try {
            json.decodeFromString<Envelope>(body)
        } catch (error: SerializationException) {
            throw InvalidPayloadException(error)
        }
        if (!envelope.errors.isNullOrEmpty()) throw GraphQlException()
        return envelope.data?.species ?: throw InvalidPayloadException()
    }
}
