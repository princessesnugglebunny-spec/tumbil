package com.tumbil.app.marketplace

import android.content.Context
import com.tumbil.core.rules.CityIndex
import com.tumbil.core.rules.GeoPoint
import java.io.BufferedInputStream
import java.io.IOException
import java.util.zip.GZIPInputStream
import org.json.JSONObject

/** Loads the bundled AU/NZ city coordinates used for distance filtering. */
object CityTables {

    /** Reads `places-au` and `places-nz` into a [CityIndex]. */
    fun load(context: Context): CityIndex {
        val markets = mutableMapOf<String, Map<String, GeoPoint>>()
        val points = mutableMapOf<String, GeoPoint>()
        listOf("au" to "AU", "nz" to "NZ").forEach { (file, market) ->
            val table = read(context, "marketplace/places-$file.json")
            markets[market] = table
            table.forEach { (key, point) -> points.putIfAbsent(key, point) }
        }
        return CityIndex(points = points, markets = markets)
    }

    /**
     * Reads one `{ "city|ST": [lat, lon] }` table with lowercase keys.
     *
     * The file may be stored gzipped in the source tree or already expanded by
     * the APK packager, so both are accepted.
     */
    private fun read(context: Context, path: String): Map<String, GeoPoint> {
        val text = openAsset(context, path).use { raw ->
            val buffered = BufferedInputStream(raw)
            buffered.mark(2)
            val first = buffered.read()
            val second = buffered.read()
            buffered.reset()
            if (first == 0x1f && second == 0x8b) {
                GZIPInputStream(buffered).bufferedReader().readText()
            } else {
                buffered.bufferedReader().readText()
            }
        }
        val json = JSONObject(text)
        return json.keys().asSequence().associate { key ->
            val pair = json.getJSONArray(key)
            key.lowercase() to GeoPoint(pair.getDouble(0), pair.getDouble(1))
        }
    }

    /** Opens `path.gz` when present, otherwise `path`. */
    @Suppress("SwallowedException") // A missing gzip is the normal fallback, not an error.
    private fun openAsset(context: Context, path: String): java.io.InputStream = try {
        context.assets.open("$path.gz")
    } catch (error: IOException) {
        context.assets.open(path)
    }
}
