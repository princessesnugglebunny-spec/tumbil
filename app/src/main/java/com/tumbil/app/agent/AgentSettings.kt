package com.tumbil.app.agent

import kotlinx.serialization.json.Json

import kotlinx.serialization.encodeToString

import com.tumbil.app.mcp.McpServer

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
        val models: List<String> = emptyList(),
    ) {
        OPENAI("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini", listOf("gpt-4o-mini", "gpt-4o")),
        GROQ("Groq", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile", listOf("llama-3.3-70b-versatile")),
        OPENROUTER(
            "OpenRouter",
            "https://openrouter.ai/api/v1",
            "meta-llama/llama-3.1-8b-instruct",
            listOf("meta-llama/llama-3.1-8b-instruct"),
        ),
        OLLAMA("Ollama (local)", "http://127.0.0.1:11434/v1", "llama3.1", listOf("llama3.1")),
        ANTHROPIC(
            "Anthropic",
            "https://api.anthropic.com/v1",
            "claude-3-5-sonnet-latest",
            listOf("claude-3-5-sonnet-latest", "claude-3-5-haiku-latest"),
        ),
        GEMINI(
            "Google Gemini",
            "https://generativelanguage.googleapis.com/v1beta",
            "gemini-1.5-flash",
            listOf("gemini-1.5-flash", "gemini-1.5-pro"),
        ),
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

    /** Returns the optional cheaper model for extraction, or empty. */
    fun taskModel(): String = prefs.getString(KEY_TASK_MODEL, "").orEmpty()

    /** Saves the extraction model (empty clears it). */
    fun saveTaskModel(model: String) {
        prefs.edit().putString(KEY_TASK_MODEL, model.trim()).apply()
    }

    /** Returns the configured model or the provider default. */
    fun model(): String =
        prefs.getString(KEY_MODEL, null)?.takeIf { it.isNotBlank() } ?: provider().defaultModel

    /** Returns true when a key and model are present. */
    fun isConfigured(): Boolean = apiKey().isNotBlank() && model().isNotBlank()

    /** Returns the bridge MCP URL. */
    fun bridgeUrl(): String =
        prefs.getString(KEY_BRIDGE_URL, "").orEmpty().ifBlank { DEFAULT_BRIDGE_URL }

    /** Saves the bridge MCP URL. */
    fun saveBridgeUrl(url: String) {
        prefs.edit().putString(KEY_BRIDGE_URL, url.trim()).apply()
    }

    /** Returns the bridge MCP bearer token (empty when unset). */
    fun bridgeToken(): String = prefs.getString(KEY_BRIDGE_TOKEN, "").orEmpty()

    /** Saves the bridge MCP bearer token. */
    fun saveBridgeToken(token: String) {
        prefs.edit().putString(KEY_BRIDGE_TOKEN, token.trim()).apply()
    }

    private val mcpJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** Configured MCP servers, migrating the old single endpoint once. */
    fun mcpServers(): List<McpServer> {
        val raw = prefs.getString(KEY_MCP_SERVERS, null)
        if (raw != null) {
            return runCatching { mcpJson.decodeFromString<List<McpServer>>(raw) }.getOrDefault(emptyList())
        }
        val legacy = prefs.getString(KEY_MCP_URL, "").orEmpty()
        if (legacy.isBlank()) return emptyList()
        val migrated = listOf(
            McpServer(
                id = "mcp-legacy",
                name = "MCP",
                url = legacy,
                token = prefs.getString(KEY_MCP_TOKEN, "").orEmpty(),
            ),
        )
        saveMcpServers(migrated)
        return migrated
    }

    /** Persists the server list. */
    fun saveMcpServers(servers: List<McpServer>) {
        prefs.edit().putString(KEY_MCP_SERVERS, mcpJson.encodeToString(servers)).apply()
    }

    /** Adds a server and returns the new list. */
    fun addMcpServer(name: String, url: String, token: String): List<McpServer> {
        val server = McpServer(
            id = "mcp-${System.currentTimeMillis()}",
            name = name.trim().ifBlank { "MCP server" },
            url = url.trim(),
            token = token.trim(),
        )
        val servers = mcpServers() + server
        saveMcpServers(servers)
        return servers
    }

    /** Enables or disables one server. */
    fun setMcpEnabled(id: String, enabled: Boolean): List<McpServer> {
        val servers = mcpServers().map { if (it.id == id) it.copy(enabled = enabled) else it }
        saveMcpServers(servers)
        return servers
    }

    /** Removes one server. */
    fun deleteMcpServer(id: String): List<McpServer> {
        val servers = mcpServers().filterNot { it.id == id }
        saveMcpServers(servers)
        return servers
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
        const val KEY_TASK_MODEL = "task_model"
        const val KEY_MCP_URL = "mcp_url"
        const val KEY_MCP_SERVERS = "mcp_servers"
        const val KEY_BRIDGE_URL = "bridge_url"
        const val KEY_BRIDGE_TOKEN = "bridge_token"

        /** Loopback default of the bridge module. */
        const val DEFAULT_BRIDGE_URL = "http://127.0.0.1:38571"
        const val KEY_MCP_TOKEN = "mcp_token"
    }
}
