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
import kotlinx.serialization.json.*

private var proxyClient: HttpClient? = null

fun Application.configureDashboardRouting() {
    if (proxyClient == null) proxyClient = HttpClient(CIO)

    routing {
        get("/dashboard") { call.respondHtml { hadesShell("Hades Portal") } }

        post("/api/hades-init") {
            val session = call.sessions.get<ZerberusSession>()
            val data = transaction {
                val cmsMenu = CmsContent.selectAll()
                    .where { (CmsContent.showInMenu eq true) and (if (session == null) CmsContent.visibilityLevel eq "PUBLIC" else Op.TRUE) }
                    .orderBy(CmsContent.menuOrder to SortOrder.ASC)
                    .map { AppMenuItem(it[CmsContent.title], "cms_${it[CmsContent.contentKey]}", "guest") }

                if (session == null) {
                    val publicApps = listOf(
                        AppMenuItem("🏠 Startseite", "public_home", "guest"),
                        AppMenuItem("🔑 Anmelden", "ui_login", "guest"),
                        AppMenuItem("📝 Mitglied werden", "ui_register", "guest")
                    ) + cmsMenu
                    HadesInitPackage("Gast", false, mapOf("online" to 0), publicApps)
                } else {
                    val sRow = UserSessions.selectAll().where { UserSessions.sessionId eq session.id }.singleOrNull() ?: return@transaction null
                    val uIdRaw = sRow[UserSessions.userId].value
                    val user = Users.selectAll().where { Users.id eq uIdRaw }.single()
                    val isSiteAdmin = user[Users.isSiteadmin]

                    // ARCHITEKTUR-CHECK: SiteAdmin sieht ALLES, User nur seine Gruppen-Apps
                    val apps = if (isSiteAdmin) {
                        Apps.selectAll().where { Apps.isActive eq true }
                            .map { AppMenuItem(it[Apps.name], it[Apps.alias], "admin") }
                    } else {
                        UserGroupMembership
                            .innerJoin(AppGroupAccess innerJoin Apps)
                            .slice(Apps.name, Apps.alias, AppGroupAccess.appRole)
                            .selectAll()
                            .where { (UserGroupMembership.userId eq uIdRaw) and (Apps.isActive eq true) }
                            .map { AppMenuItem(it[Apps.name], it[Apps.alias], it[AppGroupAccess.appRole]) }
                            .distinctBy { it.alias }
                    }
                    HadesInitPackage(user[Users.username], isSiteAdmin, mapOf("online" to 1), apps + cmsMenu)
                }
            }
            if (data == null) call.respond(HttpStatusCode.Unauthorized) else call.respond(data)
        }

        post("/proxy/{alias}/{path...}") {
            val session = call.sessions.get<ZerberusSession>() ?: return@post call.respond(HttpStatusCode.Unauthorized)
            val alias = call.parameters["alias"] ?: return@post call.respond(HttpStatusCode.BadRequest)
            val subPath = call.parameters.getAll("path")?.joinToString("/") ?: ""

            val targetAlias = if (alias.startsWith("cms_")) "clio" else alias

            // FIX: rawBody wird jetzt korrekt eingelesen
            val rawBody = call.receiveText().ifEmpty { "{}" }

            // appAlias sicher injizieren, damit Olympus das Zielmodul erkennt
            val jsonElement = Json.parseToJsonElement(rawBody).jsonObject.toMutableMap()
            jsonElement["appAlias"] = JsonPrimitive(targetAlias)
            if (!jsonElement.containsKey("action")) jsonElement["action"] = JsonPrimitive("init")
            val finalBody = JsonObject(jsonElement).toString()

            val target = transaction {
                val sRow = UserSessions.selectAll().where { UserSessions.sessionId eq session.id }.singleOrNull() ?: return@transaction null
                val uIdRaw = sRow[UserSessions.userId].value
                val user = Users.selectAll().where { Users.id eq uIdRaw }.single()

                // ARCHITEKTUR-CHECK: SiteAdmin Bypass für den Proxy (Hybrid-Ansatz)
                if (user[Users.isSiteadmin]) {
                    Apps.selectAll().where { Apps.alias eq targetAlias }
                        .firstOrNull()?.let { it[Apps.internalUrl] to "admin" }
                } else {
                    UserGroupMembership
                        .innerJoin(AppGroupAccess innerJoin Apps)
                        .slice(Apps.internalUrl, AppGroupAccess.appRole)
                        .selectAll()
                        .where { (UserGroupMembership.userId eq uIdRaw) and (Apps.alias eq targetAlias) }
                        .firstOrNull()?.let { it[Apps.internalUrl] to it[AppGroupAccess.appRole] }
                }
            } ?: return@post call.respond(HttpStatusCode.Forbidden)

            val baseUrl = if (target.first.endsWith("/")) target.first else "${target.first}/"
            val finalUrl = if (subPath.isEmpty()) baseUrl else "$baseUrl$subPath"

            try {
                val response = proxyClient?.post(finalUrl) {
                    header("X-User-Id", "User-${session.id}")
                    header("X-App-Role", target.second)
                    setBody(finalBody)
                    contentType(ContentType.Application.Json)
                }
                call.respondText(response?.bodyAsText() ?: "{}", ContentType.Application.Json)
            } catch (e: Exception) {
                call.respond(HttpStatusCode.OK, "{\"main\": \"Dienst '$alias' zurzeit nicht erreichbar.\"}")
            }
        }
    }
}