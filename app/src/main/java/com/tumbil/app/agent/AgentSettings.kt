package com.tumbil.app.agent

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Encrypted storage for LLM provider configuration.
 *
 * API keys never touch plain SharedPreferences or the workspace snapshot.
 */
class AgentSettings(context: Context) {

    /** Provider presets; every one speaks an OpenAI-compatible or native API. */
    enum class Provider(
        val label: String,
        val defaultBaseUrl: String,
        val defaultModel: String,
    ) {
        OPENAI("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
        GROQ("Groq", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile"),
        OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1", "meta-llama/llama-3.1-8b-instruct"),
        OLLAMA("Ollama (local)", "http://127.0.0.1:11434/v1", "llama3.1"),
        ANTHROPIC("Anthropic", "https://api.anthropic.com/v1", "claude-3-5-sonnet-latest"),
        GEMINI("Google Gemini", "https://generativelanguage.googleapis.com/v1beta", "gemini-1.5-flash"),
        CUSTOM("Custom (OpenAI-compatible)", "", ""),
    }

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context.applicationContext,
        "tumbil_agent",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    /** Returns the selected provider preset. */
    fun provider(): Provider =
        Provider.entries.firstOrNull { it.name == prefs.getString(KEY_PROVIDER, null) } ?: Provider.GROQ

    /** Returns the configured base URL or the provider default. */
    fun baseUrl(): String =
        prefs.getString(KEY_BASE_URL, null)?.takeIf { it.isNotBlank() } ?: provider().defaultBaseUrl

    /** Returns the stored API key (empty when unset). */
    fun apiKey(): String = prefs.getString(KEY_API_KEY, "").orEmpty()

    /** Returns the configured model or the provider default. */
    fun model(): String =
        prefs.getString(KEY_MODEL, null)?.takeIf { it.isNotBlank() } ?: provider().defaultModel

    /** Returns true when a key and model are present. */
    fun isConfigured(): Boolean = apiKey().isNotBlank() && model().isNotBlank()

    /** Returns whether messaging notifications may be captured into the inbox. */
    fun captureEnabled(): Boolean = prefs.getBoolean(KEY_CAPTURE, true)

    /** Pauses or resumes messaging capture. */
    fun saveCaptureEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CAPTURE, enabled).apply()
    }

    /** Returns the MCP server endpoint, or empty. */
    fun mcpEndpoint(): String = prefs.getString(KEY_MCP_URL, "").orEmpty()

    /** Returns the MCP bearer token, or empty. */
    fun mcpToken(): String = prefs.getString(KEY_MCP_TOKEN, "").orEmpty()

    /** Saves the MCP connection. */
    fun saveMcp(endpoint: String, token: String) {
        prefs.edit().putString(KEY_MCP_URL, endpoint).putString(KEY_MCP_TOKEN, token).apply()
    }

    /** Persists a provider configuration. */
    fun save(provider: Provider, baseUrl: String, apiKey: String, model: String) {
        prefs.edit()
            .putString(KEY_PROVIDER, provider.name)
            .putString(KEY_BASE_URL, baseUrl)
            .putString(KEY_API_KEY, apiKey)
            .putString(KEY_MODEL, model)
            .apply()
    }

    private companion object {
        const val KEY_PROVIDER = "provider"
        const val KEY_BASE_URL = "base_url"
        const val KEY_API_KEY = "api_key"
        const val KEY_MODEL = "model"
        const val KEY_CAPTURE = "capture_messages"
        const val KEY_MCP_URL = "mcp_url"
        const val KEY_MCP_TOKEN = "mcp_token"
    }
}
