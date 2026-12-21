package com.balloon.vault.data.remote

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable
data class GeminiGenerateRequest(
    @SerialName("systemInstruction")
    val systemInstruction: GeminiContent? = null,
    @SerialName("contents")
    val contents: List<GeminiContent>,
    @SerialName("generationConfig")
    val generationConfig: GeminiGenerationConfig? = null
)

@Serializable
data class GeminiContent(
    @SerialName("role")
    val role: String? = null,
    @SerialName("parts")
    val parts: List<GeminiPart>
)

@Serializable
data class GeminiPart(
    @SerialName("text")
    val text: String? = null,
    @SerialName("thought")
    val thought: Boolean? = null,
    @SerialName("thoughtSignature")
    val thoughtSignature: String? = null
)

@Serializable
data class GeminiGenerationConfig(
    @SerialName("maxOutputTokens")
    val maxOutputTokens: Int = 4096,
    @SerialName("temperature")
    val temperature: Float = 0.7f
)

@Serializable
data class GeminiStreamChunk(
    @SerialName("candidates")
    val candidates: List<GeminiCandidate>? = null,
    @SerialName("usageMetadata")
    val usageMetadata: GeminiUsageMetadata? = null,
    @SerialName("modelVersion")
    val modelVersion: String? = null,
    @SerialName("error")
    val error: GeminiApiErrorPayload? = null
)

@Serializable
data class GeminiCandidate(
    @SerialName("content")
    val content: GeminiContent? = null,
    @SerialName("finishReason")
    val finishReason: String? = null
)

@Serializable
data class GeminiUsageMetadata(
    @SerialName("promptTokenCount")
    val promptTokenCount: Int = 0,
    @SerialName("candidatesTokenCount")
    val candidatesTokenCount: Int = 0,
    @SerialName("thoughtsTokenCount")
    val thoughtsTokenCount: Int = 0,
    @SerialName("totalTokenCount")
    val totalTokenCount: Int = 0,
    @SerialName("serviceTier")
    val serviceTier: String? = null
)

@Serializable
data class GeminiErrorEnvelope(
    @SerialName("error")
    val error: GeminiApiErrorPayload? = null
)

@Serializable
data class GeminiApiErrorPayload(
    @SerialName("code")
    val code: Int? = null,
    @SerialName("message")
    val message: String? = null,
    @SerialName("status")
    val status: String? = null
)

@Serializable
data class GeminiModelInfo(
    @SerialName("name")
    val name: String = "",
    @SerialName("displayName")
    val displayName: String = "Gemini Helium",
    @SerialName("inputTokenLimit")
    val inputTokenLimit: Int = 1_048_576,
    @SerialName("outputTokenLimit")
    val outputTokenLimit: Int = 65_536
)

sealed class TokenValidationResult {
    data object Idle : TokenValidationResult()
    data object Validating : TokenValidationResult()
    data class Valid(
        val modelDisplayName: String,
        val tierDescription: String,
        val pingMs: Long
    ) : TokenValidationResult()

    data class Invalid(val reason: String) : TokenValidationResult()
    data class RateLimited(val message: String) : TokenValidationResult()
    data class NetworkError(val message: String) : TokenValidationResult()
}

sealed class GeminiStreamEvent {
    data class PartialText(
        val accumulatedText: String,
        val totalTokensSoFar: Int
    ) : GeminiStreamEvent()

    data class Completed(
        val fullText: String,
        val totalTokensUsed: Int,
        val promptTokens: Int,
        val outputTokens: Int,
        val finishReason: String?
    ) : GeminiStreamEvent()
}

sealed class GeminiApiException(override val message: String) : Exception(message) {
    class InvalidApiKey(msg: String = "Invalid Gemini API key. Update your key in Settings.") :
        GeminiApiException(msg)

    class RateLimited(msg: String = "Rate limit reached (HTTP 429). Wait a moment and tap Retry.") :
        GeminiApiException(msg)

    class NetworkFailure(msg: String) : GeminiApiException(msg)
    class ServerError(val code: Int, msg: String) : GeminiApiException(msg)
}

class GeminiApiClient(
    private val httpClient: OkHttpClient = defaultOkHttpClient()
) {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    /**
     * Live zero-token validation against `models/gemini-helium` measuring real round-trip ping.
     */
    suspend fun validateApiKey(rawKey: String): TokenValidationResult = withContext(Dispatchers.IO) {
        val apiKey = rawKey.trim()
        if (apiKey.length < 12) {
            return@withContext TokenValidationResult.Invalid("API key appears incomplete.")
        }

        val request = Request.Builder()
            .url("$BASE_URL/models/$MODEL_HELIUM")
            .header("x-goog-api-key", apiKey)
            .header("Accept", "application/json")
            .get()
            .build()

        val startNs = System.nanoTime()
        try {
            httpClient.newCall(request).execute().use { response ->
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                val bodyText = response.body?.string().orEmpty()

                when {
                    response.isSuccessful -> {
                        val info = runCatching {
                            json.decodeFromString<GeminiModelInfo>(bodyText)
                        }.getOrNull()
                        val display = if (info?.displayName?.isNotBlank() == true) {
                            "${info.displayName} (Default)"
                        } else {
                            "Gemini Helium (Default)"
                        }
                        TokenValidationResult.Valid(
                            modelDisplayName = display,
                            tierDescription = "Google AI Studio Free Tier\n(No credit card needed)",
                            pingMs = elapsedMs
                        )
                    }

                    response.code == 429 -> {
                        TokenValidationResult.RateLimited("Rate limited (429) — token is recognized.")
                    }

                    response.code in listOf(400, 401, 403) -> {
                        val errMsg = parseApiErrorMessage(bodyText)
                            ?: "API key rejected (${response.code}). Verify your Google AI Studio key."
                        TokenValidationResult.Invalid(errMsg)
                    }

                    else -> {
                        TokenValidationResult.NetworkError("Unexpected HTTP ${response.code} from Gemini API.")
                    }
                }
            }
        } catch (e: IOException) {
            TokenValidationResult.NetworkError("Network unreachable: ${e.localizedMessage ?: "check connection"}")
        } catch (e: Exception) {
            TokenValidationResult.NetworkError(e.localizedMessage ?: "Validation failed")
        }
    }

    /**
     * Streams `streamGenerateContent?alt=sse` from `gemini-helium` off the main thread,
     * coalescing incoming deltas into 40ms frames (30-50ms spec) to prevent UI recomposition lag.
     */
    fun streamGenerateContent(
        apiKey: String,
        requestPayload: GeminiGenerateRequest,
        throttleWindowMs: Long = 40L
    ): Flow<GeminiStreamEvent> = callbackFlow {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            close(GeminiApiException.InvalidApiKey("Missing Gemini API key."))
            return@callbackFlow
        }

        val jsonBody = json.encodeToString(GeminiGenerateRequest.serializer(), requestPayload)
        val httpRequest = Request.Builder()
            .url("$BASE_URL/models/$MODEL_HELIUM:streamGenerateContent?alt=sse")
            .header("x-goog-api-key", cleanKey)
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val call = httpClient.newCall(httpRequest)

        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!call.isCanceled()) {
                    close(
                        GeminiApiException.NetworkFailure(
                            "Connection interrupted: ${e.localizedMessage ?: "check your network"}"
                        )
                    )
                } else {
                    close()
                }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        val errBody = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                        val parsedMsg = parseApiErrorMessage(errBody)
                        val ex = when {
                            resp.code == 429 -> GeminiApiException.RateLimited(
                                parsedMsg ?: "Gemini free-tier rate limit hit (429). Tap Retry in a few seconds."
                            )
                            resp.code in listOf(400, 401, 403) &&
                                (errBody.contains("API_KEY", ignoreCase = true) || resp.code in listOf(401, 403)) ->
                                GeminiApiException.InvalidApiKey(
                                    parsedMsg ?: "Invalid or expired Gemini API key."
                                )
                            else -> GeminiApiException.ServerError(
                                resp.code,
                                parsedMsg ?: "Gemini request failed (HTTP ${resp.code})."
                            )
                        }
                        close(ex)
                        return
                    }

                    val source = resp.body?.source()
                    if (source == null) {
                        close(GeminiApiException.NetworkFailure("Empty stream response from Gemini."))
                        return
                    }

                    val accumulated = StringBuilder()
                    var lastEmitMs = 0L
                    var unemittedChars = false
                    var latestTotalTokens = 0
                    var latestPromptTokens = 0
                    var latestOutputTokens = 0
                    var finalFinishReason: String? = null

                    try {
                        while (!source.exhausted() && !call.isCanceled()) {
                            val line = source.readUtf8Line() ?: break
                            if (!line.startsWith("data:")) continue
                            val dataPayload = line.removePrefix("data:").trim()
                            if (dataPayload.isEmpty() || dataPayload == "[DONE]") continue

                            val chunk = runCatching {
                                json.decodeFromString<GeminiStreamChunk>(dataPayload)
                            }.getOrNull() ?: continue

                            chunk.error?.let { apiErr ->
                                val code = apiErr.code ?: 500
                                if (code == 429) {
                                    close(GeminiApiException.RateLimited(apiErr.message ?: "Rate limit exceeded."))
                                } else {
                                    close(GeminiApiException.ServerError(code, apiErr.message ?: "Stream error."))
                                }
                                return
                            }

                            chunk.usageMetadata?.let { usage ->
                                latestPromptTokens = usage.promptTokenCount
                                latestOutputTokens = usage.candidatesTokenCount + usage.thoughtsTokenCount
                                latestTotalTokens = if (usage.totalTokenCount > 0) {
                                    usage.totalTokenCount
                                } else {
                                    latestPromptTokens + latestOutputTokens
                                }
                            }

                            val candidate = chunk.candidates?.firstOrNull()
                            if (candidate?.finishReason != null) {
                                finalFinishReason = candidate.finishReason
                            }

                            candidate?.content?.parts?.forEach { part ->
                                // Skip internal reasoning thought parts; append only visible answer text
                                if (part.thought != true && !part.text.isNullOrEmpty()) {
                                    accumulated.append(part.text)
                                    unemittedChars = true
                                }
                            }

                            val nowMs = nowElapsedMs()
                            if (unemittedChars && (nowMs - lastEmitMs >= throttleWindowMs)) {
                                trySend(
                                    GeminiStreamEvent.PartialText(
                                        accumulatedText = accumulated.toString(),
                                        totalTokensSoFar = latestTotalTokens
                                    )
                                )
                                lastEmitMs = nowMs
                                unemittedChars = false
                            }
                        }

                        if (!call.isCanceled()) {
                            val finalText = accumulated.toString()
                            if (unemittedChars && finalText.isNotEmpty()) {
                                trySend(
                                    GeminiStreamEvent.PartialText(
                                        accumulatedText = finalText,
                                        totalTokensSoFar = latestTotalTokens
                                    )
                                )
                            }
                            trySend(
                                GeminiStreamEvent.Completed(
                                    fullText = finalText,
                                    totalTokensUsed = latestTotalTokens,
                                    promptTokens = latestPromptTokens,
                                    outputTokens = latestOutputTokens,
                                    finishReason = finalFinishReason
                                )
                            )
                            close()
                        } else {
                            close()
                        }
                    } catch (e: IOException) {
                        if (!call.isCanceled()) {
                            close(
                                GeminiApiException.NetworkFailure(
                                    "Stream interrupted: ${e.localizedMessage ?: "connection lost"}"
                                )
                            )
                        } else {
                            close()
                        }
                    }
                }
            }
        })

        awaitClose {
            call.cancel()
        }
    }.flowOn(Dispatchers.IO)

    private fun parseApiErrorMessage(rawBody: String): String? {
        if (rawBody.isBlank()) return null
        return runCatching {
            json.decodeFromString<GeminiErrorEnvelope>(rawBody).error?.message
        }.getOrNull()
    }

    private fun nowElapsedMs(): Long {
        return try {
            val clock = SystemClock.elapsedRealtime()
            if (clock > 0L) clock else System.nanoTime() / 1_000_000L
        } catch (_: Throwable) {
            // Unit tests running on host JVM without Android SystemClock
            System.nanoTime() / 1_000_000L
        }
    }

    companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        const val MODEL_HELIUM = "gemini-helium"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
