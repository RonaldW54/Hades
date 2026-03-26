package com.dynamicgateway
import com.dynamicgateway.routes.*
import com.dynamicgateway.models.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.netty.EngineMain
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.sessions.*
import kotlinx.serialization.json.Json
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.plugins.*
import io.ktor.server.response.respondText


fun main(args: Array<String>) {
    EngineMain.main(args)
}

fun Application.module() {

    install(StatusPages) {
        // Fängt alle Fehler ab
        exception<Throwable> { call, cause ->
            // FIX: In Ktor 3.0 greifen wir über 'call.application' auf den Logger zu
            call.application.log.error("❌ ZERBERUS CRASH-LOG:", cause)

            // Eine Antwort an den Browser senden, damit wir den Fehler dort auch sehen
            call.respondText(
                text = "Interner Serverfehler: ${cause.localizedMessage}",
                status = io.ktor.http.HttpStatusCode.InternalServerError
            )
        }
    }

    // 1. Datenbank & Security Fixes
    DatabaseFactory.init(environment.config)

    // 2. JSON-Serialisierung scharfschalten (WICHTIG für Vue.js Kommunikation)
    install(ContentNegotiation) {
        json(Json {
            prettyPrint = true
            isLenient = true
            ignoreUnknownKeys = true // Erlaubt Abwärtskompatibilität bei JSON-Änderungen
        })
    }

    // 3. Sessions (Cookies)
    install(Sessions) {
        cookie<ZerberusSession>("ZERBERUS_AUTH") {
            cookie.path = "/"
            cookie.httpOnly = true
            cookie.extensions["SameSite"] = "Strict"
        }
    }

    // 4. Routen-Konfigurationen laden
    configureStaticRouting()     // Statische Dateien (Vue.js etc.)
    configureLoginRouting()      // Zerberus (Login/Logout)
    configureDashboardRouting()  // Hades (Das neue Vue-Portal)
    configureAdminRouting() // Das Adminportal
}