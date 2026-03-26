package com.dynamicgateway.routes

import com.dynamicgateway.models.*
import com.dynamicgateway.views.*
import io.ktor.server.application.*
import io.ktor.server.html.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.sessions.*
import io.ktor.server.request.*
import kotlinx.html.*
import at.favre.lib.crypto.bcrypt.BCrypt
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.LocalDateTime
import java.util.UUID

fun Application.configureLoginRouting() {
    routing {
        // Root leitet zum Dashboard oder Login
        get("/") {
            // Wir liefern IMMER die Shell aus. Vue entscheidet dann (initHades), ob Gast oder User.
            call.respondHtml { hadesShell("Willkommen") }
        }

        // Login Seite
        get("/login") {
            call.respondHtml {
                publicLayout("Anmeldung") {
                    h2 { +"Zerberus Login" }
                    // FIX: Einfaches FormMethod.post ohne Schnickschnack
                    form(action = "/login", method = FormMethod.post) {
                        input(type = InputType.text, name = "username") {
                            placeholder = "Benutzername"
                            attributes["required"] = "true"
                        }
                        input(type = InputType.password, name = "password") {
                            placeholder = "Passwort"
                            attributes["required"] = "true"
                        }
                        button(type = ButtonType.submit, classes = "btn-primary") { +"Einloggen" }
                    }
                }
            }
        }

        // Login Logik
        post("/login") {
            val params = call.receiveParameters()
            val uN = params["username"] ?: ""
            val uP = params["password"] ?: ""

            val authResult = transaction {
                val user = Users.selectAll().where { Users.username eq uN }.singleOrNull()
                if (user == null) return@transaction null

                val isCorrect = BCrypt.verifyer().verify(uP.toCharArray(), user[Users.password].toCharArray()).verified
                if (isCorrect) user[Users.id].value else null
            }

            if (authResult != null) {
                val newSid = UUID.randomUUID().toString()
                transaction {
                    UserSessions.insert {
                        it[sessionId] = newSid
                        it[userId] = authResult
                        it[expiresAt] = LocalDateTime.now().plusDays(30)
                    }
                }
                call.sessions.set(ZerberusSession(id = newSid))
                call.respondRedirect("/dashboard")
            } else {
                call.respondRedirect("/login?error=true")
            }
        }

        // Logout
        get("/logout") {
            val session = call.sessions.get<ZerberusSession>()
            if (session != null) {
                transaction { UserSessions.deleteWhere { sessionId eq session.id } }
                call.sessions.clear<ZerberusSession>()
            }
            call.respondRedirect("/login")
        }
    }
}