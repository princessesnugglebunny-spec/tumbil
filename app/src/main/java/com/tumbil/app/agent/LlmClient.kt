package com.tumbil.app.agent

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** One chat-completion provider. */
interface LlmProvider {
    /** Sends a system and user message and returns the assistant text. */
    suspend fun complete(system: String, user: String): Result<String>
}

/** OpenAI-compatible chat completions: OpenAI, Groq, OpenRouter, Ollama, custom. */
class OpenAiCompatibleProvider(
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String,
) : LlmProvider {

    override suspend fun complete(system: String, user: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("model", model)
                put("temperature", 0.2)
                put(
                    "messages",
                    JSONArray().apply {
                        put(JSONObject().apply { put("role", "system"); put("content", system) })
                        put(JSONObject().apply { put("role", "user"); put("content", user) })
                    },
                )
            }.toString()
            val request = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/chat/completions")
                .apply { if (apiKey.isNotBlank()) header("Authorization", "Bearer $apiKey") }
                .post(payload.toRequestBody(JSON))
                .build()
            CLIENT.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error("Provider ${response.code}: ${body.take(200)}")
                JSONObject(body)
                    .getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
            }
        }
    }

    private companion object {
        val JSON = "application/json".toMediaType()
        val CLIENT: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
    }
}

/** Anthropic messages API. */
class AnthropicProvider(
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String,
) : LlmProvider {

    override suspend fun complete(system: String, user: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("model", model)
                put("max_tokens", 1024)
                put("system", system)
                put(
                    "messages",
                    JSONArray().apply {
                        put(JSONObject().apply { put("role", "user"); put("content", user) })
                    },
                )
            }.toString()
            val request = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/messages")
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .post(payload.toRequestBody(JSON))
                .build()
            CLIENT.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error("Provider ${response.code}: ${body.take(200)}")
                JSONObject(body).getJSONArray("content").getJSONObject(0).getString("text")
            }
        }
    }

    private companion object {
        val JSON = "application/json".toMediaType()
        val CLIENT: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
    }
}

/** Google Gemini generateContent. */
class GeminiProvider(
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String,
) : LlmProvider {

    override suspend fun complete(system: String, user: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put(
                    "system_instruction",
                    JSONObject().apply {
                        put("parts", JSONArray().apply { put(JSONObject().apply { put("text", system) }) })
                    },
                )
                put(
                    "contents",
                    JSONArray().apply {
                        put(
                            JSONObject().apply {
                                put("role", "user")
                                put("parts", JSONArray().apply { put(JSONObject().apply { put("text", user) }) })
                            },
                        )
                    },
                )
            }.toString()
            val url = "${baseUrl.trimEnd('/')}/models/$model:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(payload.toRequestBody(JSON))
                .build()
            CLIENT.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error("Provider ${response.code}: ${body.take(200)}")
                JSONObject(body)
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
            }
        }
    }

    private companion object {
        val JSON = "application/json".toMediaType()
        val CLIENT: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
    }
}

/** Chooses the provider saved in [AgentSettings] and runs completions. */
class LlmClient(private val settings: AgentSettings) {

    /** Returns true when a key and model are configured. */
    fun isConfigured(): Boolean = settings.isConfigured()

    /** Human label of the active provider. */
    fun providerLabel(): String = settings.provider().label

    /** Model name of the active provider. */
    fun modelLabel(): String = settings.model()

    /** Runs one completion with the configured provider. */
    suspend fun complete(system: String, user: String, modelOverride: String? = null): Result<String> =
        provider(modelOverride).complete(system, user)

    /**
     * Runs an extraction with the cheaper task model when one is configured.
     *
     * Falls back to the main model.
     */
    suspend fun extract(system: String, user: String): Result<String> =
        complete(system, user, settings.taskModel().takeIf { it.isNotBlank() })

    /** Builds the provider for the current settings, optionally another model. */
    private fun provider(modelOverride: String? = null): LlmProvider {
        val model = modelOverride?.takeIf { it.isNotBlank() } ?: settings.model()
        return when (settings.provider()) {
            AgentSettings.Provider.ANTHROPIC ->
                AnthropicProvider(settings.baseUrl(), settings.apiKey(), model)
            AgentSettings.Provider.GEMINI ->
                GeminiProvider(settings.baseUrl(), settings.apiKey(), model)
            else ->
                OpenAiCompatibleProvider(settings.baseUrl(), settings.apiKey(), model)
        }
    }
}
