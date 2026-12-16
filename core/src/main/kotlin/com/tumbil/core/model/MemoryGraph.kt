package com.tumbil.core.model

import kotlinx.serialization.Serializable

/** One remembered thing in the memory graph. */
@Serializable
data class MemoryNode(
    val id: String,
    val label: String,
)

/** A directed, labelled link between two remembered things. */
@Serializable
data class MemoryEdge(
    val id: String,
    val fromId: String,
    val toId: String,
    val relation: String,
)

/** Nodes and edges remembered by the agent. */
@Serializable
data class MemoryGraph(
    val nodes: List<MemoryNode> = emptyList(),
    val edges: List<MemoryEdge> = emptyList(),
)
