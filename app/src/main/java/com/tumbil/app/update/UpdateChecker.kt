package com.tumbil.app.update

import com.tumbil.core.update.RemoteRelease
import com.tumbil.core.update.UpdateRules
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Where builds are published. */
object Distribution {

    /** API endpoint of the rolling release. */
    const val RELEASE_API =
        "https://api.github.com/repos/princessesnugglebunny-spec/tumbil/releases/tags/latest"

    /** Human page for the rolling release. */
    const val RELEASE_PAGE =
        "https://github.com/princessesnugglebunny-spec/tumbil/releases/tag/latest"
}

/** Fetches the latest published build from the rolling release. */
class UpdateChecker {

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /** Returns the release, or a failure with a readable message. */
    suspend fun check(): Result<RemoteRelease> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(Distribution.RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Update check failed (${response.code})")
                UpdateRules.releaseFrom(response.body?.string().orEmpty())
                    ?: error("Could not read the release")
            }
        }
    }
}
