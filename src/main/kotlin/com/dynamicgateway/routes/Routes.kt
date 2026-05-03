package com.dynamicgateway.routes

import com.dynamicgateway.models.*
import com.dynamicgateway.views.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.sessions.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import at.favre.lib.crypto.bcrypt.BCrypt
import io.ktor.http.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.util.*

fun Application.configureLoginRouting() {

    /**
     * Hilfsfunktion: Lädt alle für die Registrierung markierten dynamischen Felder.
     */
    fun getRegFields(): List<FieldDefinition> = transaction {
        ProfileFieldDefinitions.selectAll()
            .where { (ProfileFieldDefinitions.showInRegistration eq true) and (ProfileFieldDefinitions.isActive eq true) }
            .map {
                FieldDefinition(
                    it[ProfileFieldDefinitions.id].value, it[ProfileFieldDefinitions.fieldKey],
                    it[ProfileFieldDefinitions.label], it[ProfileFieldDefinitions.fieldType],
                    it[ProfileFieldDefinitions.accessLevel], it[ProfileFieldDefinitions.isRequired],
                    it[ProfileFieldDefinitions.isActive], it[ProfileFieldDefinitions.showInRegistration],
                    it[ProfileFieldDefinitions.isRequiredInRegistration], it[ProfileFieldDefinitions.appId]
                )
            }
    }

    routing {

        // 1. UI: Login-Fenster anfordern
        post("/ui/login") {
            call.respond(HadesResponse(window = HadesWindow("Anmelden", renderLoginSnippet(), 350)))
        }

        // 2. UI: Registrierungs-Fenster anfordern (inkl. dynamischer Felder)
        post("/ui/register") {
            val fields = getRegFields()
            call.respond(HadesResponse(window = HadesWindow("Mitglied werden", renderRegisterSnippet(fields), 450, 650)))
        }

        // 3. LOGIK: Login verarbeiten
        post("/login") {
            val params = call.receiveParameters()
            val uName = params["username"] ?: ""
            val uPass = params["password"] ?: ""

            val userRow = transaction {
                Users.selectAll().where { Users.username eq uName }.singleOrNull()
            }

            if (userRow != null) {
                // Sicherheits-Check A: Ist das Konto gesperrt?
                if (userRow[Users.isLocked]) {
                    call.respond(HadesResponse(notify = HadesNotify("Konto gesperrt. Bitte Administration kontaktieren.", "error")))
                    return@post
                }

                // Sicherheits-Check B: Ist der Antrag bereits bestätigt und aktiv?
                if (!userRow[Users.isConfirmed] || !userRow[Users.isActive]) {
                    call.respond(HadesResponse(window = HadesWindow("Antrag offen", "<div style='padding:20px'>Ihr Mitgliedsantrag wird derzeit noch geprüft. Sie erhalten Zugriff, sobald ein Administrator Ihr Profil freigeschaltet hat.</div>", 400, 200)))
                    return@post
                }

                // Passwort-Verifizierung (BCrypt)
                val hash = userRow[Users.password]
                if (BCrypt.verifyer().verify(uPass.toCharArray(), hash.toCharArray()).verified) {
                    val newSessionId = UUID.randomUUID().toString()

                    transaction {
                        // Alte Sessions löschen (optional, für Single-Login)
                        UserSessions.deleteWhere { userId eq userRow[Users.id] }

                        // Neue Session in DB registrieren
                        UserSessions.insert {
                            it[sessionId] = newSessionId
                            it[userId] = userRow[Users.id]
                            it[expiresAt] = LocalDateTime.now().plusDays(30)
                        }
                    }

                    // Ktor-Session setzen und Frontend initialisieren
                    call.sessions.set(ZerberusSession(newSessionId))
                    call.respond(HadesResponse(script = "Hades.widgets=[]; Hades.init();"))
                    return@post
                }
            }

            // Fallback: Fehlermeldung im Login-Fenster
            call.respond(HadesResponse(window = HadesWindow("Anmelden", renderLoginSnippet("Ungültige Zugangsdaten"))))
        }

        // 4. LOGIK: Registrierung verarbeiten
        post("/register") {
            val params = call.receiveParameters()
            val uName = params["username"] ?: ""
            val uPass = params["password"] ?: ""

            // Dynamische Felder (Präfix 'dyn_') aus den Parametern extrahieren
            val dynamicData = mutableMapOf<String, String>()
            params.entries().forEach { (key, values) ->
                if (key.startsWith("dyn_")) {
                    dynamicData[key.removePrefix("dyn_")] = values.first()
                }
            }

            val result = transaction {
                if (Users.selectAll().where { Users.username eq uName }.any()) {
                    "exists"
                } else {
                    // Passwort-Hoheit: Hades hasht mit BCrypt Cost 12
                    val hash = BCrypt.withDefaults().hashToString(12, uPass.toCharArray())

                    val newId = Users.insertAndGetId {
                        it[username] = uName
                        it[password] = hash
                        it[isConfirmed] = false // Standard: Unbestätigt
                        it[isActive] = false    // Standard: Inaktiv
                        it[isLocked] = false
                        it[isSiteadmin] = false
                        it[createdAt] = LocalDateTime.now()
                    }

                    UserProfiles.insert {
                        it[userId] = newId.value
                        it[fullName] = params["fullname"] ?: ""
                        it[email] = params["email"] ?: ""
                        it[additionalData] = Json.encodeToString(dynamicData)
                        it[updatedAt] = LocalDateTime.now()
                    }
                    "success"
                }
            }

            if (result == "success") {
                call.respond(HadesResponse(
                    script = "Hades.closeWindow();",
                    notify = HadesNotify("Antrag erfolgreich gestellt. Wir prüfen Ihre Angaben.", "info")
                ))
            } else {
                // Bei Fehler: Formular mit Fehlermeldung erneut senden
                call.respond(HadesResponse(window = HadesWindow("Mitglied werden", renderRegisterSnippet(getRegFields(), "Benutzername bereits vergeben"), 450, 650)))
            }
        }

        // 5. LOGIK: Logout verarbeiten
        post("/logout") {
            val session = call.sessions.get<ZerberusSession>()
            if (session != null) {
                transaction {
                    UserSessions.deleteWhere { sessionId eq session.id }
                }
                call.sessions.clear<ZerberusSession>()
            }
            // Harter Reload, um alle Vue-Zustände zu löschen
            call.respond(HadesResponse(script = "window.location.reload();"))
        }
    }
}