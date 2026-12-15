package com.tumbil.core.rules

import com.tumbil.core.model.ListingDraft
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Values typed into the Marketplace create-listing form. */
@Serializable
data class PublishPayload(
    val title: String,
    val priceText: String,
    val description: String,
    val photoPaths: List<String> = emptyList(),
)

/**
 * Builds and validates the payload for pre-filling a Marketplace listing.
 *
 * Tumbil fills the form but never submits it: the operator reviews the values
 * in Facebook's own UI and taps Publish.
 */
object PublishRules {

    /** Marketplace's practical title limit. */
    const val MAX_TITLE: Int = 99

    /** Practical description limit. */
    const val MAX_DESCRIPTION: Int = 5000

    private val json = Json { encodeDefaults = true }

    /**
     * Builds a payload from a draft and its photo paths.
     *
     * Throws [IllegalArgumentException] when the draft has no price.
     */
    fun build(draft: ListingDraft, photoPaths: List<String>): PublishPayload {
        val price = draft.price
            ?: throw IllegalArgumentException("Set a price on the listing first")
        return PublishPayload(
            title = draft.title.trim().take(MAX_TITLE),
            priceText = price.plain(),
            description = draft.description.trim().take(MAX_DESCRIPTION),
            photoPaths = photoPaths,
        )
    }

    /** Returns every problem that would make the fill useless, empty when ready. */
    fun validate(payload: PublishPayload): List<String> = buildList {
        if (payload.title.isBlank()) add("Title is empty")
        if (payload.title.length > MAX_TITLE) add("Title is longer than $MAX_TITLE characters")
        val price = payload.priceText.toBigDecimalOrNull()
        if (price == null || price.signum() <= 0) add("Price must be a positive number")
        if (payload.description.isBlank()) add("Description is empty")
        if (payload.photoPaths.isEmpty()) add("Add at least one photo")
    }

    /** Encodes [payload] as JSON for the page script. */
    fun toJson(payload: PublishPayload): String =
        json.encodeToString(PublishPayload.serializer(), payload)
}
