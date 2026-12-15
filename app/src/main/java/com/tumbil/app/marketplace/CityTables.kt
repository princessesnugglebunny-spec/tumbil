package com.tumbil.app.marketplace

import android.content.Context
import com.tumbil.core.rules.CityIndex
import com.tumbil.core.rules.GeoPoint
import java.util.zip.GZIPInputStream
import org.json.JSONObject

/** Loads the bundled AU/NZ city coordinates used for distance filtering. */
object CityTables {

    /** Reads `places-au.json.gz` and `places-nz.json.gz` into a [CityIndex]. */
    fun load(context: Context): CityIndex {
        val markets = mutableMapOf<String, Map<String, GeoPoint>>()
        val points = mutableMapOf<String, GeoPoint>()
        listOf("au" to "AU", "nz" to "NZ").forEach { (file, market) ->
            val table = read(context, "marketplace/places-$file.json.gz")
            markets[market] = table
            table.forEach { (key, point) -> points.putIfAbsent(key, point) }
        }
        return CityIndex(points = points, markets = markets)
    }

    /** Reads one gzipped `{ "city|ST": [lat, lon] }` table with lowercase keys. */
    private fun read(context: Context, path: String): Map<String, GeoPoint> {
        val text = GZIPInputStream(context.assets.open(path)).bufferedReader().use { it.readText() }
        val json = JSONObject(text)
        return json.keys().asSequence().associate { key ->
            val pair = json.getJSONArray(key)
            key.lowercase() to GeoPoint(pair.getDouble(0), pair.getDouble(1))
        }
    }
}
