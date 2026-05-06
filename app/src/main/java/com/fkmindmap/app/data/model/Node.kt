package com.fkmindmap.app.data.model

data class Node(
    val id: Int,
    val text: String,
    val x: Float,
    val y: Float,
    val parentId: Int?,
    val children: List<Int>,
    val depth: Int,
    val remark: String? = null,
    val imagePath: String? = null,
    val isSummarized: Boolean = false,
    val isCenter: Boolean = false,
    val isBraceSummary: Boolean = false
)