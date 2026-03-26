package com.dynamicgateway

import com.dynamicgateway.models.ZerberusSession
import com.dynamicgateway.routes.* // Importiert alle unsere Routen-Files
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.sessions.*
import kotlinx.serialization.json.Json

fun Application.module() {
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
}