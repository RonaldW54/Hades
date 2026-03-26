package com.dynamicgateway

import at.favre.lib.crypto.bcrypt.BCrypt
import com.dynamicgateway.models.*
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.server.config.*
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction

object DatabaseFactory {
    fun init(config: ApplicationConfig) {
        val hikariConfig = HikariConfig().apply {
            driverClassName = "org.mariadb.jdbc.Driver"
            jdbcUrl = config.property("storage.jdbcURL").getString()
            username = config.property("storage.user").getString()
            password = config.property("storage.password").getString()
            maximumPoolSize = 3
            isAutoCommit = false
            transactionIsolation = "TRANSACTION_REPEATABLE_READ"
            validate()
        }

        Database.connect(HikariDataSource(hikariConfig))

        transaction {
            SchemaUtils.createMissingTablesAndColumns(Users, UserSessions, Apps, UserAppAccess)
            if (Users.selectAll().count() == 0L) {
                Users.insert {
                    it[Users.username] = "admin"
                    it[Users.password] = BCrypt.withDefaults().hashToString(12, "admin123".toCharArray())
                    it[Users.isSiteadmin] = true
                }
                println("⚠️ SYSTEM: Masteradmin wurde angelegt!")
            }
        }
    }
}