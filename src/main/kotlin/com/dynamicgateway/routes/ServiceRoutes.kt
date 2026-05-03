package com.dynamicgateway.routes

import com.dynamicgateway.models.*
import com.dynamicgateway.services.AuditService
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import at.favre.lib.crypto.bcrypt.BCrypt
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.*
import java.util.concurrent.ConcurrentHashMap

/**
 * Datenstruktur für eingehende Log-Anfragen von Services.
 */
@Serializable
data class InternalLogRequest(
    val userId: Int?,
    val action: String,
    val logType: String = "INFO",
    val details: String? = null,
    val ipAddress: String? = null
)

/**
 * RAM-Speicher für die flüchtigen Service-Tokens (DTH).
 */
object ServiceRegistry {
    // Token (UUID) -> Service Alias (z.B. "minos")
    val activeTokens = ConcurrentHashMap<String, String>()
}

fun Route.serviceRoutes() {
    route("/internal") {

        // 1. Handshake: Service meldet sich an und erhält flüchtigen Token
        post("/handshake") {
            val params = call.receive<Map<String, String>>()
            val serviceAlias = params["alias"] ?: "unknown"

            val isValid = transaction {
                Apps.selectAll().where {
                    (Apps.alias eq serviceAlias) and (Apps.isActive eq true)
                }.any()
            }

            if (isValid) {
                val newToken = UUID.randomUUID().toString()
                ServiceRegistry.activeTokens[newToken] = serviceAlias
                println("? HADES [DTH]: Handshake erfolgreich für '$serviceAlias'.")
                call.respond(mapOf("token" to newToken))
            } else {
                println("?? HADES [DTH]: Handshake verweigert für '$serviceAlias'.")
                call.respond(HttpStatusCode.Forbidden)
            }
        }

        // 2. Zentrales Logging: Services schicken Audit-Logs an Hades
        post("/log") {
            val token = call.request.headers["X-Hades-Token"]
            val serviceAlias = ServiceRegistry.activeTokens[token]

            if (serviceAlias != null) {
                val logReq = call.receive<InternalLogRequest>()
                // AuditService übernimmt das Schreiben in die DB
                AuditService.log(
                    uId = logReq.userId,
                    act = logReq.action,
                    type = logReq.logType,
                    det = "[$serviceAlias] ${logReq.details ?: ""}",
                    ip = logReq.ipAddress
                )
                call.respond(HttpStatusCode.OK)
            } else {
                call.respond(HttpStatusCode.Unauthorized)
            }
        }

        // 3. Passwort-Reset: Delegierte Passwort-Änderung (Master of Identity)
        post("/set-user-password") {
            val token = call.request.headers["X-Hades-Token"]
            if (ServiceRegistry.activeTokens.containsKey(token)) {
                val data = call.receive<Map<String, String>>()
                val uId = data["userId"]?.toIntOrNull()
                val newPass = data["password"]

                if (uId != null && newPass != null) {
                    // BCrypt Hash mit Cost 12 erzeugen
                    val hashed = BCrypt.withDefaults().hashToString(12, newPass.toCharArray())

                    transaction {
                        Users.update({ Users.id eq uId }) {
                            it[password] = hashed
                        }
                    }
                    println("? ZERBERUS: Passwort für User-ID $uId wurde aktualisiert.")
                    call.respond(HttpStatusCode.OK)
                } else {
                    call.respond(HttpStatusCode.BadRequest)
                }
            } else {
                call.respond(HttpStatusCode.Unauthorized)
            }
        }
    }
}