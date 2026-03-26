package com.dynamicgateway.routes

import io.ktor.server.application.*
import io.ktor.server.http.content.*
import io.ktor.server.routing.*

/**
 * Konfiguration für alle statischen Ressourcen (JS, CSS, Bilder).
 * Ktor sucht diese Dateien im Ordner 'src/main/resources/static'.
 */
fun Application.configureStaticRouting() {
    routing {
        // Ermöglicht den Zugriff auf Dateien via URL: /static/js/vue.global.js
        // Der zweite Parameter "static" bezieht sich auf den Ordnernamen in resources.
        staticResources("/static", "static")
    }
}