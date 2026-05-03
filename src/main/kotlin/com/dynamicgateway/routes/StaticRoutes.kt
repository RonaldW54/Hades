package com.dynamicgateway.routes

import io.ktor.server.http.content.*
import io.ktor.server.routing.*

/**
 * Konfiguration für alle statischen Ressourcen (JS, CSS).
 */
fun Route.staticRoutes() {
    static("/static") {
        resources("static")
    }
}