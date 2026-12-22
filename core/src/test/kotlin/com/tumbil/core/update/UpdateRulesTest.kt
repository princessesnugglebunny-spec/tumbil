package com.tumbil.core.update

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Reading the release feed and comparing builds. */
class UpdateRulesTest {

    private val payload = """
        {
          "tag_name": "latest",
          "name": "Latest build \u00b7 124",
          "published_at": "2026-12-17T00:00:00Z",
          "assets": [
            {"name": "app-debug.apk", "browser_download_url": "https://example.test/app-debug.apk"},
            {"name": "app-release.apk", "browser_download_url": "https://example.test/app-release.apk"}
          ]
        }
    """.trimIndent()

    @Test
    fun `a release payload is read`() {
        val release = UpdateRules.releaseFrom(payload)!!
        assertEquals("latest", release.tag)
        assertEquals("Latest build \u00b7 124", release.name)
        assertEquals("https://example.test/app-debug.apk", release.apkUrl)
        assertEquals("2026-12-17T00:00:00Z", release.publishedAt)
    }

    @Test
    fun `the app apk wins over the bridge apk`() {
        val payload = """
            {"tag_name":"latest","name":"Latest build \u00b7 233","assets":[
              {"name":"bridge-debug.apk","browser_download_url":"https://example.test/bridge.apk"},
              {"name":"app-github-debug.apk","browser_download_url":"https://example.test/debug.apk"},
              {"name":"app-github-release.apk","browser_download_url":"https://example.test/release.apk"}
            ]}
        """.trimIndent()
        assertEquals("https://example.test/release.apk", UpdateRules.releaseFrom(payload)!!.apkUrl)
    }

    @Test
    fun `missing fields degrade`() {
        assertNull(UpdateRules.releaseFrom("""{"name":"no tag"}"""))
        assertNull(UpdateRules.releaseFrom("not json"))
        assertNull(UpdateRules.releaseFrom("[]"))
        val bare = UpdateRules.releaseFrom("""{"tag_name":"latest"}""")!!
        assertEquals("latest", bare.name)
        assertNull(bare.apkUrl)
    }

    @Test
    fun `build numbers are read from the end of the name`() {
        assertEquals(124, UpdateRules.buildNumber("Latest build \u00b7 124"))
        assertEquals(7, UpdateRules.buildNumber("  7 "))
        assertNull(UpdateRules.buildNumber("Latest build"))
        assertNull(UpdateRules.buildNumber(""))
    }

    @Test
    fun `only a greater build is an update`() {
        assertTrue(UpdateRules.isNewer(124, 125))
        assertFalse(UpdateRules.isNewer(125, 124))
        assertFalse(UpdateRules.isNewer(125, 125))
        assertFalse(UpdateRules.isNewer(125, null))
    }
}
