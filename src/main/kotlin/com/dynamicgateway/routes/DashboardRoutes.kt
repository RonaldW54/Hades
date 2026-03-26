package com.dynamicgateway.routes

import com.dynamicgateway.models.*
import com.dynamicgateway.views.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.sessions.*
import io.ktor.server.request.*
import io.ktor.http.*
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.server.html.respondHtml
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction

val proxyClient = HttpClient(CIO)

fun Application.configureDashboardRouting() {
    routing {
        get("/dashboard") {
            call.respondHtml { hadesShell("Hades Portal") }
        }

        get("/api/hades-init") {
            val session = call.sessions.get<ZerberusSession>()
            if (session == null) {
                call.respond(HttpStatusCode.Unauthorized) // 401 statt 404!
                return@get
            }

            val data = transaction {
                val sRow = UserSessions.selectAll().where { UserSessions.sessionId eq session.id }.singleOrNull()
                if (sRow == null) return@transaction null

                val uId = sRow[UserSessions.userId]
                val user = Users.selectAll().where { Users.id eq uId }.single()

                val apps = (UserAppAccess innerJoin Apps).selectAll().where { UserAppAccess.userId eq uId }
                    .map { AppMenuItem(it[Apps.name], it[Apps.alias], it[UserAppAccess.appRole]) }

                HadesInitPackage(user[Users.username], user[Users.isSiteadmin], mapOf("online" to 1), apps)
            }

            if (data == null) call.respond(HttpStatusCode.Unauthorized)
            else call.respond(data)
        }

        // Der JSON-Proxy Tunnel
        post("/proxy/{alias}") {
            val session = call.sessions.get<ZerberusSession>() ?: return@post call.respond(HttpStatusCode.Unauthorized)
            val alias = call.parameters["alias"] ?: return@post call.respond(HttpStatusCode.BadRequest)
            val body = call.receiveText() // Parameter der Shell an die App weitergeben

            val target = transaction {
                val uid = UserSessions.selectAll().where { UserSessions.sessionId eq session.id }.single()[UserSessions.userId]
                (UserAppAccess innerJoin Apps).selectAll()
                    .where { (UserAppAccess.userId eq uid) and (Apps.alias eq alias) }
                    .map { it[Apps.internalUrl] to it[UserAppAccess.appRole] }.singleOrNull()
            } ?: return@post call.respond(HttpStatusCode.Forbidden)

            try {
                val response = proxyClient.post(target.first) {
                    header("X-User-Id", "User-${session.id}")
                    header("X-App-Role", target.second)
                    setBody(body)
                    contentType(ContentType.Application.Json)
                }
                call.respondText(response.bodyAsText(), ContentType.Application.Json)
            } catch (e: Exception) {
                call.respond(HttpStatusCode.ServiceUnavailable, mapOf("main" to "Dienst offline"))
            }
        }

        // Interne Log-API für Microservices
        post("/api/internal/log") {
            val req = call.receive<Map<String, String>>()
            // Logik für AuditService hier...
            call.respond(HttpStatusCode.OK)
        }
    }
}