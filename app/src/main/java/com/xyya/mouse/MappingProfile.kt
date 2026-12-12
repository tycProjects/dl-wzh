package com.xyya.mouse

data class MappingProfile(
    val id: Long,
    val name: String,
    val packageName: String = "",
    val bindings: Map<String, String> = emptyMap()
)
