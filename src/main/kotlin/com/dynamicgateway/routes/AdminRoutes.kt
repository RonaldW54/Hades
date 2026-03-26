package com.dynamicgateway.Routes

// 1. IMPORTS (Müssen ganz oben stehen!)
import com.dynamicgateway.models.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.sessions.*
import io.ktor.server.request.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction

// 2. DIE FUNKTION
fun Application.configureAdminRouting() {
    routing {
        route("/api/admin") {

            // SECURITY: Check ob der User Site-Admin ist
            intercept(ApplicationCallPipeline.Plugins) {
                val session = call.sessions.get<ZerberusSession>()
                val isAdmin = transaction {
                    val userSession = UserSessions.selectAll()
                        .where { UserSessions.sessionId eq (session?.id ?: "") }
                        .singleOrNull()

                    if (userSession == null) false
                    else {
                        Users.selectAll().where { Users.id eq userSession[UserSessions.userId] }
                            .singleOrNull()?.get(Users.isSiteadmin) ?: false
                    }
                }

                if (!isAdmin) {
                    call.respond(HttpStatusCode.Forbidden, "Keine Admin-Rechte")
                    return@intercept finish()
                }
            }

            // API: Alle Benutzer für die Tabelle laden
            get("/users") {
                val userList = transaction {
                    Users.selectAll().map {
                        mapOf(
                            "id" to it[Users.id].value,
                            "username" to it[Users.username],
                            "isConfirmed" to it[Users.isConfirmed],
                            "lastAccess" to it[Users.lastAccess]?.toString()
                        )
                    }
                }
                call.respond(userList)
            }

            // API: Benutzer freischalten
            post("/users/{id}/confirm") {
                val targetId = call.parameters["id"]?.toIntOrNull() ?: return@post call.respond(HttpStatusCode.BadRequest)
                transaction {
                    Users.update({ Users.id eq targetId }) {
                        it[isConfirmed] = true
                    }
                }
                call.respond(HttpStatusCode.OK)
            }

            // API: Audit-Log für die Tabelle laden
            get("/audit") {
                val logs = transaction {
                    (ActivityLogs leftJoin Users)
                        .selectAll()
                        .orderBy(ActivityLogs.id to SortOrder.DESC)
                        .limit(100)
                        .map {
                            mapOf(
                                "time" to it[ActivityLogs.createdAt].toString(),
                                "user" to (it[Users.username] ?: "System"),
                                "action" to it[ActivityLogs.action],
                                "details" to it[ActivityLogs.details]
                            )
                        }
                }
                call.respond(logs)
            }
        }
    }
}