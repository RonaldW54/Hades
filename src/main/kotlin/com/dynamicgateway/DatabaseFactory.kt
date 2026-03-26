package com.dynamicgateway

import com.dynamicgateway.models.*
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.server.config.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import at.favre.lib.crypto.bcrypt.BCrypt
import java.time.LocalDateTime

object DatabaseFactory {
    fun init(config: ApplicationConfig) {
        // 1. Verbindungseinstellungen aus der application.conf laden
        val dbConfig = HikariConfig().apply {
            driverClassName = "org.mariadb.jdbc.Driver"
            jdbcUrl = config.property("storage.jdbcURL").getString()
            username = config.property("storage.user").getString()
            password = config.property("storage.password").getString()
            maximumPoolSize = 3
            isAutoCommit = false
            transactionIsolation = "TRANSACTION_REPEATABLE_READ"
            validate()
        }

        // 2. Den Connection-Pool bei Exposed registrieren
        val dataSource = HikariDataSource(dbConfig)
        Database.connect(dataSource)

        // 3. Die Datenbank-Struktur und Initialdaten verwalten
        transaction {
            // SCHRITT A: Tabellen erstellen (Der Bauplan)
            // createMissingTablesAndColumns prüft jede Tabelle einzeln.
            SchemaUtils.createMissingTablesAndColumns(
                Users,
                UserProfiles,
                PasswordTokens,
                Apps,
                UserAppAccess,
                ActivityLogs,
                UserSessions
            )

            // SCHRITT B: Initial-User (Master-Admin) anlegen, falls die DB leer ist
            if (Users.selectAll().empty()) {
                val adminPasswordHash = BCrypt.withDefaults().hashToString(12, "admin123".toCharArray())

                // Den technischen User für Zerberus anlegen
                val adminId = Users.insertAndGetId {
                    it[username] = "admin"
                    it[password] = adminPasswordHash
                    it[isConfirmed] = true  // Admin muss sich nicht selbst freischalten
                    it[isActive] = true
                    it[isSiteadmin] = true  // Er bekommt den roten Balken
                }

                // Das menschliche Profil für Hades anlegen (1:1 Beziehung)
                UserProfiles.insert {
                    it[userId] = adminId
                    it[email] = "admin@zerberus.local"
                    it[fullName] = "System Administrator"
                }

                println("⚠️ SYSTEM-CHECK: Master-Admin wurde erfolgreich angelegt.")
            }
        }
    }
}