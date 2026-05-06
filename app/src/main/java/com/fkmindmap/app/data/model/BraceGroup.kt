package com.fkmindmap.app.data.model

data class BraceGroup(
    val id: Int,
    val nodeIds: List<Int>,
    val summaryNodeId: Int,
    val text: String = "概括节点"
)
