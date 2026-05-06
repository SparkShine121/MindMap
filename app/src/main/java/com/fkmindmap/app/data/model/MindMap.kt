package com.fkmindmap.app.data.model

data class MindMap(
    val id: String,
    val name: String,
    val nodes: List<Node>,
    val connections: List<Connection>,
    val braceGroups: List<BraceGroup> = emptyList(),
    val createdAt: Long,
    val updatedAt: Long
)