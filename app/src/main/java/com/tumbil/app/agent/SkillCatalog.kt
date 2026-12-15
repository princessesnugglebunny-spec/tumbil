package com.tumbil.app.agent

import android.content.Context
import com.tumbil.core.skills.SkillCodec
import com.tumbil.core.skills.SkillEngine

/** Loads the bundled skill definitions from assets. */
class SkillCatalog(private val context: Context) {

    /**
     * Reads every JSON file under assets/skills.
     *
     * A malformed file is skipped rather than taking the whole catalogue down.
     */
    fun load(): SkillEngine {
        val files = context.assets.list("skills").orEmpty().filter { it.endsWith(".json") }
        val skills = files.mapNotNull { file ->
            runCatching {
                context.assets.open("skills/$file").bufferedReader().use { reader ->
                    SkillCodec.decode(reader.readText())
                }
            }.getOrNull()
        }
        return SkillEngine(skills)
    }
}
