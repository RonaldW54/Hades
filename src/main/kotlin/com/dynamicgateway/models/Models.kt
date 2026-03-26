package com.dynamicgateway.models

import org.jetbrains.exposed.dao.id.IntIdTable
import org.jetbrains.exposed.dao.id.LongIdTable
import org.jetbrains.exposed.sql.javatime.datetime
import org.jetbrains.exposed.sql.ReferenceOption
import java.time.LocalDateTime

object Users : IntIdTable("users") {
    val username = varchar("username", 50).uniqueIndex()
    val password = varchar("password", 255)
    val isConfirmed = bool("is_confirmed").default(false)
    val isActive = bool("is_active").default(true)
    val isLocked = bool("is_locked").default(false)
    val isSiteadmin = bool("is_siteadmin").default(false)
    val failedAttempts = integer("failed_attempts").default(0)
    val lastAccess = datetime("last_access").nullable()
}

object UserProfiles : IntIdTable("user_profiles") {
    val userId = reference("user_id", Users, onDelete = ReferenceOption.CASCADE).uniqueIndex()
    val email = varchar("email", 150).nullable()
    val fullName = varchar("full_name", 150).nullable()
    val phone = varchar("phone", 50).nullable()
    val avatarPath = varchar("avatar_path", 255).nullable()
}

object UserSessions : org.jetbrains.exposed.sql.Table("user_sessions") {
    val sessionId = varchar("session_id", 36)
    val userId = reference("user_id", Users, onDelete = ReferenceOption.CASCADE)
    val expiresAt = datetime("expires_at")

    // Wir definieren die sessionId explizit als den einzigen Primärschlüssel
    override val primaryKey = PrimaryKey(sessionId)
}

object Apps : IntIdTable("apps") {
    val name = varchar("name", 100)
    val alias = varchar("alias", 50).uniqueIndex()
    val internalUrl = varchar("internal_url", 255)
    val isActive = bool("is_active").default(true)
}

object UserAppAccess : IntIdTable("user_app_access") {
    val userId = reference("user_id", Users, onDelete = ReferenceOption.CASCADE)
    val appId = reference("app_id", Apps, onDelete = ReferenceOption.CASCADE)
    val appRole = varchar("app_role", 50).default("user")
    init { uniqueIndex(userId, appId) }
}

object ActivityLogs : LongIdTable("activity_logs") {
    val userId = reference("user_id", Users).nullable()
    val action = varchar("action", 50)
    val details = varchar("details", 255).nullable()
    val ipAddress = varchar("ip_address", 45).nullable()
    val createdAt = datetime("created_at").clientDefault { LocalDateTime.now() }
}

object PasswordTokens : IntIdTable("password_tokens") {
    val userId = reference("user_id", Users, onDelete = ReferenceOption.CASCADE)
    val token = varchar("token", 100).uniqueIndex()
    val expiresAt = datetime("expires_at")
    val isUsed = bool("is_used").default(false)
}