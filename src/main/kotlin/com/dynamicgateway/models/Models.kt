package com.dynamicgateway.models

import org.jetbrains.exposed.dao.id.IntIdTable
import org.jetbrains.exposed.sql.javatime.datetime
import java.time.LocalDateTime
import org.jetbrains.exposed.sql.Table

object Users : IntIdTable("users") {
    val username = varchar("username", 50).uniqueIndex()
    val password = varchar("password", 255)
    val isSiteadmin = bool("is_siteadmin").default(false)

    // NEU: Status-Felder
    val isConfirmed = bool("is_confirmed").default(false) // Wartet auf Admin
    val isActive = bool("is_active").default(true)        // Kann vom Admin gesperrt werden

    val createdAt = datetime("created_at").clientDefault { LocalDateTime.now() }
    val updatedAt = datetime("updated_at").clientDefault { LocalDateTime.now() }
    val lastAccess = datetime("last_access").nullable()
}

object UserSessions : Table("user_sessions") {
    val sessionId = varchar("session_id", 36)
    val userId = reference("user_id", Users)
    val expiresAt = datetime("expires_at")
    override val primaryKey = PrimaryKey(sessionId)
}

object Apps : IntIdTable("apps") {
    val name = varchar("name", 100)
    val alias = varchar("alias", 50).uniqueIndex()
    val internalUrl = varchar("internal_url", 255)
    val isActive = bool("is_active").default(true)
}

object UserAppAccess : IntIdTable("user_app_access") {
    val userId = reference("user_id", Users)
    val appId = reference("app_id", Apps)
    val appRole = varchar("app_role", 50).default("user")
    init { uniqueIndex(userId, appId) }
}

// Die neue Protokoll-Tabelle
object ActivityLogs : org.jetbrains.exposed.dao.id.LongIdTable("activity_logs") {
    val userId = reference("user_id", Users).nullable()
    val action = varchar("action", 50)
    val details = varchar("details", 255).nullable()
    val ipAddress = varchar("ip_address", 45).nullable()
    val createdAt = datetime("created_at").clientDefault { java.time.LocalDateTime.now() }
}