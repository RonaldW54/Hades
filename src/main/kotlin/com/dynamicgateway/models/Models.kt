package com.olympus

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

val olympusJson = Json { encodeDefaults = false; explicitNulls = false; ignoreUnknownKeys = true; isLenient = true }

@Serializable
data class HadesResponse(
    val header: String? = null,
    val main: String? = null,
    val sidebarLeft: String? = null,
    val sidebarRight: String? = null,
    val footer: String? = null,
    val window: HadesWindow? = null,
    val notify: HadesNotify? = null,
    val script: String? = null,
    val extra: Map<String, String>? = null
)

@Serializable
data class HadesWindow(val title: String, val content: String, val width: Int = 800, val height: Int = 600)

@Serializable
data class HadesNotify(val message: String, val type: String = "info")

@Serializable
data class ActionRequest(val action: String, val params: Map<String, String> = emptyMap()) {
    fun getString(key: String): String = params[key] ?: ""
    fun getInt(key: String): Int? = params[key]?.toIntOrNull()
    fun getBool(key: String): Boolean = params[key] == "1" || params[key]?.lowercase() == "true"
}

@Serializable
data class User(
    val id: Int, val username: String, val email: String, val fullName: String,
    val status: String, val role: String, val isConfirmed: Boolean,
    val isActive: Boolean, val isLocked: Boolean, val isSiteadmin: Boolean,
    val createdAt: String, val lastAccess: String, val updatedAt: String
)

fun formatGermanDate(date: LocalDateTime?): String = date?.format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")) ?: "Nie"