package com.dynamicgateway

import com.dynamicgateway.models.*
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.server.config.*
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.transactions.transaction

object DatabaseFactory {
    fun init(config: ApplicationConfig) {
        val driverClassName = "org.mariadb.jdbc.Driver"
        val jdbcURL = config.property("storage.jdbcURL").getString()
        val user = config.property("storage.user").getString()
        val password = config.property("storage.password").getString()

        val connectionPool = HikariDataSource(HikariConfig().apply {
            this.driverClassName = driverClassName
            this.jdbcUrl = jdbcURL
            this.username = user
            this.password = password
            this.maximumPoolSize = 3
            this.isAutoCommit = false
            this.transactionIsolation = "TRANSACTION_REPEATABLE_READ"
            validate()
        })

        Database.connect(connectionPool)

        transaction {
            // Initialisiert alle Tabellen-Objekte aus Models.kt
            SchemaUtils.create(
                Users, UserProfiles, UserSessions, Apps,
                UserGroups, UserGroupMembership, AppGroupAccess,
                ActivityLogs, PasswordTokens, UserAppAccess,
                ProfileFieldDefinitions, CmsContent, EditorConfigs
            )
        }
    }
}