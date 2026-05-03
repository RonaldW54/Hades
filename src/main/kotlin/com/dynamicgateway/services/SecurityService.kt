package com.dynamicgateway.services

import com.dynamicgateway.models.Users
import at.favre.lib.crypto.bcrypt.BCrypt
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.transactions.transaction

/**
 * Der zentrale Sicherheitsdienst von Zerberus/Hades.
 * Nur hier werden Passwörter verarbeitet.
 */
object SecurityService {

    /**
     * Erzeugt einen sicheren Hash (Cost 12) und schreibt ihn in die Datenbank.
     * @param uId Die ID des Benutzers
     * @param plainPassword Das neue Passwort im Klartext
     */
    fun updatePassword(uId: Int, plainPassword: String) {
        // 1. Passwort hashen (Zerberus-Standard: Cost 12)
        val hash = BCrypt.withDefaults().hashToString(12, plainPassword.toCharArray())

        // 2. In die Datenbank schreiben
        transaction {
            Users.update({ Users.id eq uId }) {
                it[password] = hash
            }
        }

        println("🔐 SECURITY: Passwort für User-ID $uId wurde erfolgreich aktualisiert.")
    }
}