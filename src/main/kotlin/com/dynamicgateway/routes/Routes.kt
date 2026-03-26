package com.dynamicgateway.Routes

import kotlinx.html.*

/**
 * 1. Layout für öffentliche Seiten (Login, Registrierung, Startseite)
 * Wird von Routes.kt verwendet.
 */
fun HTML.publicLayout(pageTitle: String, bodyContent: BODY.() -> Unit) {
    head {
        title(pageTitle)
        meta { charset = "UTF-8" }
        style {
            unsafe {
                +"""
                body { font-family: sans-serif; background: #f4f7f6; display: flex; justify-content: center; align-items: center; height: 100vh; margin: 0; }
                .container { background: white; padding: 40px; border-radius: 12px; box-shadow: 0 4px 15px rgba(0,0,0,0.1); text-align: center; width: 350px; }
                .btn-primary { background: #2a5298; color: white; padding: 12px 20px; text-decoration: none; border-radius: 6px; display: inline-block; margin-top: 20px; border: none; cursor: pointer; font-weight: bold; width: 100%; }
                input { box-sizing: border-box; display: block; margin-bottom: 20px; width: 100%; padding: 12px; border: 1px solid #ccc; border-radius: 6px; }
                """.trimIndent()
            }
        }
    }
    body {
        bodyContent()
    }
}
