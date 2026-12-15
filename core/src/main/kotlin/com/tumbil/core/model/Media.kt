package com.tumbil.core.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** One QA photo attached to a job. Files live in app-private storage. */
@Serializable
data class PhotoAsset(
    val id: String,
    val jobId: String,
    val slot: PhotoSlot,
    val filename: String,
    val path: String = "",
    val validated: Boolean = false,
    val width: Int? = null,
    val height: Int? = null,
    val capturedAt: Instant,
)

/** A Marketplace listing draft assembled from stock and job state. */
@Serializable
data class ListingDraft(
    val id: String,
    val jobId: String,
    val stockItemId: String,
    val title: String,
    val description: String,
    val price: Money? = null,
    val photoIds: List<String> = emptyList(),
    val exported: Boolean = false,
    val createdAt: Instant,
)
