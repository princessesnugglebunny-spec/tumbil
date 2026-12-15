package com.tumbil.core.model

import java.util.UUID

/** Supplies unique identifiers for new aggregates. */
fun interface IdGenerator {
    /** Returns a new unique identifier. */
    fun next(): String
}

/** Production [IdGenerator] backed by random UUIDs. */
class UuidIdGenerator : IdGenerator {
    override fun next(): String = UUID.randomUUID().toString()
}

/** Deterministic [IdGenerator] for tests and previews. */
class SequentialIdGenerator(private val prefix: String = "id") : IdGenerator {
    private var counter = 0

    override fun next(): String {
        counter += 1
        return "$prefix-$counter"
    }
}
