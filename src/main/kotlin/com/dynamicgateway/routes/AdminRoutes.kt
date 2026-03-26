package com.dynamicgateway.routes

import com.dynamicgateway.models.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.sessions.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction

fun Application.configureAdminRouting() {
    routing {
        route("/api/admin") {

            // SECURITY INTERCEPTOR
            intercept(ApplicationCallPipeline.Plugins) {
                val session = call.sessions.get<ZerberusSession>()
                if (session == null) {
                    call.respond(HttpStatusCode.Unauthorized)
                    return@intercept finish()
                }

                val isAdmin = transaction {
                    val userSession = UserSessions.selectAll()
                        .where { UserSessions.sessionId eq session.id }
                        .singleOrNull()

                    if (userSession == null) false
                    else {
                        val uId = userSession[UserSessions.userId]
                        Users.selectAll().where { Users.id eq uId }
                            .singleOrNull()?.get(Users.isSiteadmin) ?: false
                    }
                }

                if (!isAdmin) {
                    call.respond(HttpStatusCode.Forbidden)
                    return@intercept finish()
                }
            }

            // 1. Benutzerliste (Mit explizitem Error-Logging)
            post("/fetch-users") {
                try {
                    val userList = transaction {
                        Users.selectAll().map {
                            AdminUserListEntry(
                                id = it[Users.id].value,
                                username = it[Users.username],
                                isConfirmed = it[Users.isConfirmed],
                                isActive = it[Users.isActive]
                            )
                        }
                    }
                    call.respond(userList)
                } catch (e: Exception) {
                    // DAS HIER DRUCKT DEN FEHLER IN DEIN TERMINAL:
                    println("❌ KRITISCHER FEHLER IN /fetch-users: ${e.message}")
                    e.printStackTrace()
                    call.respond(HttpStatusCode.InternalServerError, e.message ?: "Unbekannter Fehler")
                }
            }

            // 2. Audit-Log
            post("/fetch-audit") {
                try {
                    val logs = transaction {
                        (ActivityLogs leftJoin Users).selectAll()
                            .orderBy(ActivityLogs.id to SortOrder.DESC)
                            .limit(50)
                            .map {
                                AdminAuditEntry(
                                    time = it[ActivityLogs.createdAt].toString().replace("T", " ").substring(0, 19),
                                    user = (it[Users.username] ?: "System"),
                                    action = it[ActivityLogs.action]
                                )
                            }
                    }
                    call.respond(logs)
                } catch (e: Exception) {
                    println("❌ KRITISCHER FEHLER IN /fetch-audit: ${e.message}")
                    call.respond(HttpStatusCode.InternalServerError)
                }
            }
        }
    }
}