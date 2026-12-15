package com.tumbil.core.skills

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One variable a skill can fill from the spoken command. */
@Serializable
data class SkillVariable(
    val key: String,
    val description: String = "",
    val extractFrom: String = "trigger",
)

/** One action in a skill's template. */
@Serializable
data class SkillAction(
    val action: String,
    val text: String? = null,
    val value: String? = null,
    @SerialName("package") val packageName: String? = null,
    val label: String? = null,
    val hint: String? = null,
    @SerialName("timeout_ms") val timeoutMs: Int? = null,
)

/**
 * A reusable phone command: trigger phrases, variables and an action template.
 *
 * Skills let the assistant do common multi-step tasks without asking a model,
 * and give a model a hint about the steps when it is available.
 */
@Serializable
data class Skill(
    val id: String,
    val name: String,
    val version: String = "1.0",
    val triggerPhrases: List<String>,
    val variables: List<SkillVariable> = emptyList(),
    val llmHint: String = "",
    val actionTemplate: List<SkillAction> = emptyList(),
    val successVerification: String = "",
    val tags: List<String> = emptyList(),
)
