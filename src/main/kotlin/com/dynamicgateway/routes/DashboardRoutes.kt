import com.dynamicgateway.views.hadesShell

// 1. UNSERE EIGENEN MODELLE & VIEWS
import com.dynamicgateway.models.*
import com.dynamicgateway.views.*

// 2. KTOR SERVER IMPORTS
import io.ktor.server.application.*
import io.ktor.server.html.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.sessions.*
import io.ktor.http.*

// 3. KTOR CLIENT IMPORTS (Für den Proxy-Tunnel)
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.statement.*

// 4. DATABASE & LOGIK
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.LocalDateTime

// Globaler HTTP-Client für die Weiterleitung an Microservices
val proxyClient = HttpClient(CIO)

fun Application.configureDashboardRouting() {

    // Kleiner Debug-Hinweis für das Terminal beim Starten
    println("🏛️ HADES: Die Pforten des Dashboards werden geöffnet...")

    routing {

        /**
         * GET /dashboard
         * Liefert die leere Vue.js Shell (Hades 2.0).
         * Vue übernimmt ab hier die Regie im Browser.
         */
        get("/dashboard") {
            val session = call.sessions.get<ZerberusSession>()
            if (session == null) {
                call.respondRedirect("/login")
                return@get
            }

            // Wir rufen unser Master-Template aus Layout.kt auf
            call.respondHtml {
                hadesShell("Hades Portal")
            }
        }

        /**
         * GET /api/hades-init
         * Der "Handshake" zwischen Server und Vue.js.
         * Liefert alle User-Daten, Stats und erlaubten Apps als JSON.
         */
        get("/api/hades-init") {
            val sessionCookie = call.sessions.get<ZerberusSession>()
            if (sessionCookie == null) {
                call.respond(HttpStatusCode.Unauthorized)
                return@get
            }

            val initData = transaction {
                // 1. Session prüfen & User finden
                val sessionRow = UserSessions.selectAll()
                    .where { UserSessions.sessionId eq sessionCookie.id }
                    .singleOrNull()

                // Check: Session existiert und ist nicht abgelaufen
                if (sessionRow == null || sessionRow[UserSessions.expiresAt].isBefore(LocalDateTime.now())) {
                    return@transaction null
                }

                val userIdFromDb = sessionRow[UserSessions.userId]
                val userRow = Users.selectAll().where { Users.id eq userIdFromDb }.single()

                // 2. Alle Apps holen, für die dieser User eine Berechtigung hat (Join)
                val userApps = (UserAppAccess innerJoin Apps)
                    .selectAll()
                    .where { (UserAppAccess.userId eq userIdFromDb) and (Apps.isActive eq true) }
                    .map {
                        AppMenuItem(
                            name = it[Apps.name],
                            alias = it[Apps.alias],
                            role = it[UserAppAccess.appRole]
                        )
                    }

                // 3. Globale Statistiken zusammenstellen
                val stats = mapOf(
                    "onlineUsers" to UserSessions.selectAll().count().toInt(),
                    "totalApps" to Apps.selectAll().count().toInt()
                )

                // 4. Das Paket schnüren (Klasse aus models/DTOs.kt)
                HadesInitPackage(
                    username = userRow[Users.username],
                    isSiteadmin = userRow[Users.isSiteadmin],
                    globalStats = stats,
                    apps = userApps
                )
            }

            if (initData == null) {
                call.respond(HttpStatusCode.Unauthorized)
            } else {
                call.respond(initData) // Automatisches JSON via ContentNegotiation
            }
        }

        /**
         * GET /proxy/{alias}
         * Der Tunnel zu den Microservices. Hades injiziert hier die Header.
         */
        get("/proxy/{alias}") {
            val session = call.sessions.get<ZerberusSession>() ?: return@get call.respond(HttpStatusCode.Unauthorized)
            val alias = call.parameters["alias"] ?: return@get call.respond(HttpStatusCode.BadRequest)

            // 1. Zieldaten UND User-ID aus der DB holen
            // Wir nutzen ein Pair (oder Triple), um mehrere Werte aus der transaction zu "retten"
            val result = transaction {
                val sessionRow = UserSessions.selectAll()
                    .where { UserSessions.sessionId eq session.id }
                    .singleOrNull() ?: return@transaction null

                val uid = sessionRow[UserSessions.userId] // Hier ist die ID noch im Scope

                val appData = (UserAppAccess innerJoin Apps)
                    .selectAll()
                    .where { (UserAppAccess.userId eq uid) and (Apps.alias eq alias) }
                    .map { it[Apps.internalUrl] to it[UserAppAccess.appRole] }
                    .singleOrNull()

                // Wir geben beides nach draußen: (ID, (URL, Rolle))
                if (appData != null) uid.value to appData else null
            }

            // 2. Check ob Zugriff erlaubt
            if (result == null) {
                call.respond(HttpStatusCode.Forbidden, "Zugriff verweigert")
                return@get
            }

            // Jetzt sind die Variablen hier draußen verfügbar!
            val (userIdInt, appInfo) = result
            val (targetUrl, role) = appInfo

            // 3. AUDIT LOG (Jetzt kennt er die userIdInt!)
            com.dynamicgateway.services.AuditService.log(
                uId = userIdInt,
                act = "APP_ACCESS",
                det = "Zugriff auf: $alias",
                ip = call.request.local.remoteHost
            )

            // 4. Proxy-Aufruf (Request weiterleiten)
            try {
                val response = proxyClient.get(targetUrl) {
                    header("X-User-Id", "User-$userIdInt")
                    header("X-App-Role", role)
                }
                call.respondText(response.bodyAsText(), contentType = ContentType.Text.Html)
            } catch (e: Exception) {
                call.respond(HttpStatusCode.ServiceUnavailable, "App $alias antwortet nicht.")
            }
        }
    }
}