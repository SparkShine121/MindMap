package com.fkmindmap.app.data.model

data class Connection(
    val id: Int,
    val from: Int,
    val to: Int,
    val text: String = ""
)