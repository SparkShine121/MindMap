package com.fkmindmap.app.data.model

data class Folder(
    val id: String,
    val name: String,
    val parentId: String? = null
)