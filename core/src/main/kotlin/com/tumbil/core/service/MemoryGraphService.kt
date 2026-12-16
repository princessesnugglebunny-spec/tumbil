package com.tumbil.core.service

import com.tumbil.core.model.MemoryEdge
import com.tumbil.core.model.MemoryGraph
import com.tumbil.core.model.MemoryNode

/**
 * A small knowledge graph of things the agent remembers.
 *
 * Nodes are lazily created from labels and ids are derived from the normalised
 * text, so remembering the same link twice is a no-op and two devices can
 * merge their graphs without id collisions.
 */
class MemoryGraphService(private val agent: AgentRepository) {

    /** Records subject --relation--> object and returns the edge. */
    fun remember(subject: String, relation: String, objectValue: String): MemoryEdge {
        require(subject.isNotBlank()) { "Subject is required" }
        require(relation.isNotBlank()) { "Relation is required" }
        require(objectValue.isNotBlank()) { "Object is required" }
        val from = nodeFor(subject)
        val to = nodeFor(objectValue)
        agent.saveMemoryNode(from)
        agent.saveMemoryNode(to)
        val edge = MemoryEdge(
            id = "${from.id}|${key(relation)}|${to.id}",
            fromId = from.id,
            toId = to.id,
            relation = normalise(relation),
        )
        agent.saveMemoryEdge(edge)
        return edge
    }

    /** Returns the whole stored graph. */
    fun graph(): MemoryGraph = MemoryGraph(nodes = agent.memoryNodes(), edges = agent.memoryEdges())

    /**
     * Describes links whose relation or endpoints match [query].
     *
     * Returns readable lines such as `Westinghouse fridge --takes part--> door seal`.
     */
    fun contextFor(query: String, limit: Int = 5): List<String> {
        require(limit > 0) { "Limit must be positive" }
        val terms = query.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length > 2 }
            .toSet()
        if (terms.isEmpty()) return emptyList()
        val graph = graph()
        val byId = graph.nodes.associateBy { it.id }
        return graph.edges
            .mapNotNull { edge ->
                val from = byId[edge.fromId] ?: return@mapNotNull null
                val to = byId[edge.toId] ?: return@mapNotNull null
                val haystack = "${from.label} ${to.label} ${edge.relation}".lowercase()
                if (terms.none { it in haystack }) return@mapNotNull null
                "${from.label} --${edge.relation}--> ${to.label}"
            }
            .distinct()
            .take(limit)
    }

    /** Removes one link (its nodes stay). */
    fun forget(edgeId: String) {
        agent.deleteMemoryEdge(edgeId)
    }

    /** Finds the node for [label] or builds it from the normalised text. */
    private fun nodeFor(label: String): MemoryNode {
        val id = "node-" + normalise(label).replace(Regex("[^a-z0-9]+"), "-").trim('-')
        return agent.memoryNodes().firstOrNull { it.id == id } ?: MemoryNode(id, label.trim())
    }

    /** Lowercases and collapses whitespace. */
    private fun normalise(text: String): String =
        text.trim().lowercase().replace(Regex("\\s+"), " ")

    /** Relation part of an edge id. */
    private fun key(relation: String): String =
        normalise(relation).replace(Regex("[^a-z0-9]+"), "-")
}
