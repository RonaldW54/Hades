package com.dynamicgateway.models

import kotlinx.serialization.Serializable

@Serializable
data class AppMenuItem(
    val name: String,
    val alias: String,
    val role: String
)

@Serializable
data class HadesInitPackage(
    val username: String,
    val isSiteadmin: Boolean,
    val globalStats: Map<String, Int>,
    val apps: List<AppMenuItem>
)