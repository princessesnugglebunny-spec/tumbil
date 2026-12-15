package com.tumbil.core.skills

import kotlinx.serialization.json.Json

/** Reads a bundled skill definition. */
object SkillCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** Decodes [text] into a [Skill]; throws on malformed JSON. */
    fun decode(text: String): Skill = json.decodeFromString(Skill.serializer(), text)

    /** Encodes [skill] back to pretty JSON. */
    fun encode(skill: Skill): String = json.encodeToString(Skill.serializer(), skill)
}

/** Replaces `{key}` placeholders in [template] with values from [variables]. */
fun fillVariables(template: String, variables: Map<String, String>): String =
    variables.entries.fold(template) { text, (key, value) -> text.replace("{$key}", value) }
