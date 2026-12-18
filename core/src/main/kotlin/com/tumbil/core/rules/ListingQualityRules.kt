package com.tumbil.core.rules

import com.tumbil.core.model.Money

/** A listing's readiness with the reasons behind it. */
data class ListingQuality(
    val score: Int,
    val issues: List<String>,
    val ready: Boolean,
)

/**
 * Scores a listing before it goes live.
 *
 * Photos carry the most weight because they decide the click; copy and price
 * decide the message. [ready] is stricter than the score: the photo gate must
 * have passed and all five slots must be present.
 */
object ListingQualityRules {

    /** Score at which a listing is considered good. */
    const val READY_SCORE: Int = 80

    /** Scores [photoCount] photos, [qaPassed], the copy and the price position. */
    fun score(
        photoCount: Int,
        qaPassed: Boolean,
        title: String,
        description: String,
        price: Money?,
        comparableMedian: Money? = null,
    ): ListingQuality {
        require(photoCount >= 0) { "Photo count cannot be negative" }
        val issues = mutableListOf<String>()
        var points = 0

        points += photoCount.coerceAtMost(5) * 8
        if (photoCount < 5) issues += "Only $photoCount of 5 photos"
        if (qaPassed) points += 10 else issues += "Photo QA has not passed"

        val titleLength = title.trim().length
        when {
            titleLength == 0 -> issues += "No title"
            titleLength < 20 -> {
                points += 5
                issues += "Title is short"
            }
            titleLength > 80 -> {
                points += 5
                issues += "Title is long"
            }
            else -> points += 15
        }

        val copyLength = description.trim().length
        when {
            copyLength == 0 -> issues += "No description"
            copyLength < 40 -> {
                points += 5
                issues += "Description is thin"
            }
            copyLength < 120 -> points += 10
            else -> points += 15
        }

        when {
            price == null -> issues += "No price"
            comparableMedian == null -> points += 20
            price > comparableMedian.scaledBy(1.1) -> {
                points += 10
                issues += "Price is above the market"
            }
            else -> points += 20
        }

        val score = points.coerceIn(0, 100)
        val copyReady = titleLength in 20..80 && copyLength >= 40
        return ListingQuality(
            score = score,
            issues = issues,
            ready = score >= READY_SCORE && qaPassed && photoCount >= 5 && copyReady,
        )
    }
}
