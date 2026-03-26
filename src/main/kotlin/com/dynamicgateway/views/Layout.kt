package com.dynamicgateway.views

import kotlinx.html.*

/**
 * Layout für Login/Public (Zentriert)
 */
fun HTML.publicLayout(pageTitle: String, bodyContent: FlowContent.() -> Unit) {
    head {
        title(pageTitle)
        link(rel = "stylesheet", href = "/static/css/hades.css")
    }
    body {
        div(classes = "public-wrapper") {
            div(classes = "login-box") {
                bodyContent()
            }
        }
    }
}

/**
 * Hades Shell (Das 3-Spalten Grid für Vue.js)
 */
fun HTML.hadesShell(pageTitle: String) {
    head {
        title(pageTitle)
        meta { charset = "UTF-8" }
        meta { name = "viewport"; content = "width=device-width, initial-scale=1.0" }
        link(rel = "stylesheet", href = "/static/css/hades.css")
        script { src = "/static/js/vue.global.js" }
    }
    body {
        // WICHTIG: Hier darf KEIN Wrapper drumherum sein!
        div { id = "hades-app" }
        script { src = "/static/js/hades-app.js" }
    }
}