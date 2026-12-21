package com.example.data

import com.example.model.ServerSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class LibreTranslateClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun translateAboutText(
        settings: ServerSettings,
        summary: String,
        description: String
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = settings.libreTranslateEndpoint()
            val apiKey = settings.libreTranslateApiKey.trim()

            val translatedSummary = if (summary.isNotBlank()) {
                translateSingleText(endpoint, apiKey, summary)
            } else ""

            val translatedDescription = if (description.isNotBlank()) {
                translateSingleText(endpoint, apiKey, description)
            } else ""

            translatedSummary to translatedDescription
        }
    }

    internal fun translateSingleText(
        endpoint: String,
        apiKey: String,
        text: String
    ): String {
        val firstAttempt = executeTranslateCall(endpoint, apiKey, text, sourceLang = "auto")
        if (firstAttempt.isSuccess) return firstAttempt.getOrThrow()

        // Some custom LibreTranslate deployments only allow explicit language codes like "en"
        val secondAttempt = executeTranslateCall(endpoint, apiKey, text, sourceLang = "en")
        return secondAttempt.getOrElse {
            throw (firstAttempt.exceptionOrNull() ?: it)
        }
    }

    private fun executeTranslateCall(
        endpoint: String,
        apiKey: String,
        text: String,
        sourceLang: String
    ): Result<String> = runCatching {
        val payload = JSONObject().apply {
            put("q", text)
            put("source", sourceLang)
            put("target", "es")
            put("format", "text")
            if (apiKey.isNotEmpty()) {
                put("api_key", apiKey)
            }
        }
        val request = Request.Builder()
            .url(endpoint)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(rawBody) }.getOrNull()
            if (!response.isSuccessful) {
                val errMsg = json?.optString("error")?.takeIf { it.isNotBlank() }
                    ?: "HTTP ${response.code}"
                throw IOException("Error LibreTranslate: $errMsg")
            }
            val translated = json?.optString("translatedText")?.takeIf { it.isNotBlank() }
                ?: throw IOException("Respuesta inesperada de LibreTranslate")
            translated
        }
    }
}
