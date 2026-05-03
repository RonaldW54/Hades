package com.olympus

import com.olympus.logic.*
import com.olympus.ui.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction

fun main(args: Array<String>): Unit = io.ktor.server.netty.EngineMain.main(args)

fun Application.module() {
    install(ContentNegotiation) { json(olympusJson) }
    DatabaseFactory.init(environment.config)
    Hades.init(environment.config)

    routing {
        post("/") {
            val rawHeaderId = call.request.headers["X-User-Id"] ?: ""
            val uuid = rawHeaderId.removePrefix("User-")
            val userId = if (uuid.isNotEmpty()) {
                transaction { UserSessions.slice(UserSessions.userId).select { UserSessions.sessionId eq uuid }.singleOrNull()?.get(UserSessions.userId) ?: 0 }
            } else 0
            val role = (call.request.headers["X-App-Role"] ?: "guest").lowercase()

            if (userId == 0) {
                call.respond(HadesResponse(script = "window.Hades.logout();"))
                return@post
            }

            val rawBody = call.receiveText()
            try {
                val req = olympusJson.decodeFromString<ActionRequest>(rawBody)
                when (req.action) {
                    "init" -> {
                        val data = transaction {
                            val uRow = (Users leftJoin UserProfiles).select { Users.id eq userId }.singleOrNull()
                            val user = uRow?.let { User(it[Users.id], it[Users.username], it.getOrNull(UserProfiles.email) ?: "", it.getOrNull(UserProfiles.fullName) ?: "", "active", role, it[Users.isConfirmed], it[Users.isActive], it[Users.isLocked], it[Users.isSiteadmin], formatGermanDate(it[Users.createdAt]), formatGermanDate(it[Users.lastAccess]), "") }
                            Pair(user, Users.selectAll().count())
                        }
                        if (data.first?.isSiteadmin == true) {
                            call.respond(HadesResponse(header = "Olympus Admin", sidebarLeft = renderMinosMenu(role), main = renderMinosAdminDashboard(data.first!!, data.second), sidebarRight = renderMinosRightSidebar(data.second)))
                        } else {
                            call.respond(HadesResponse(header = "Portal", sidebarLeft = renderUserMenu(role), main = renderUserDashboard(data.first!!)))
                        }
                    }
                    "list_users", "toggle_confirm", "list_apps", "view_self" -> MinosService.handleAction(call, req, role, userId)
                    "list_articles", "view_content" -> ClioService.handleAction(call, req, role, userId)
                    else -> call.respond(HadesResponse(main = "Aktion '${req.action}' unbekannt."))
                }
            } catch (e: Exception) {
                call.respond(HttpStatusCode.OK, HadesResponse(main = "Systemfehler: ${e.message}"))
            }
        }
    }
}