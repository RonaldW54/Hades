package com.dynamicgateway.views

import com.dynamicgateway.models.*
import kotlinx.html.*
import kotlinx.html.stream.createHTML

fun HTML.hadesShell(pageTitle: String) {
    head {
        title(pageTitle)
        meta { charset = "UTF-8" }
        meta { name = "viewport"; content = "width=device-width, initial-scale=1.0" }
        link(rel = "stylesheet", href = "/static/css/hades.css")
        link(rel = "stylesheet", href = "/static/css/snow.css")
        script { src = "/static/js/quill.js" }
        script { src = "/static/js/vue.global.js" }
    }
    body {
        div { id = "hades-app" }
        script { src = "/static/js/hades-app.js" }
    }
}

fun renderLoginSnippet(error: String? = null): String = createHTML().div {
    if (error != null) div(classes = "alert-error") { +error }
    form {
        id = "login-form"
        div(classes = "form-group") {
            label { +"Benutzername" }
            input(type = InputType.text, name = "username") { id = "u_name"; style = "width:100%" }
        }
        div(classes = "form-group") {
            label { +"Passwort" }
            input(type = InputType.password, name = "password") { id = "u_pass"; style = "width:100%" }
        }
        button(type = ButtonType.button, classes = "btn-primary") {
            style = "margin-top:15px; width:100%"
            attributes["onclick"] = "Hades.submitForm('/login', 'login-form')"
            +"Einloggen"
        }
    }
}

fun renderRegisterSnippet(dynFields: List<FieldDefinition>, error: String? = null): String = createHTML().div {
    style = "padding: 10px;"
    if (error != null) div(classes = "alert-error") { +error }
    h2 { +"Mitgliedsantrag stellen" }
    form {
        id = "register-form"
        div(classes = "form-group") {
            label { +"Wunsch-Benutzername" }; input(type = InputType.text, name = "username") { style = "width:100%"; attributes["required"] = "true" }
        }
        div(classes = "form-group") {
            label { +"Passwort wählen" }; input(type = InputType.password, name = "password") { style = "width:100%"; attributes["required"] = "true" }
        }
        hr { style = "margin: 20px 0; border: 0; border-top: 1px solid #eee;" }
        div(classes = "form-group") {
            label { +"Vollständiger Name" }; input(type = InputType.text, name = "fullname") { style = "width:100%" }
        }
        div(classes = "form-group") {
            label { +"E-Mail Adresse" }; input(type = InputType.email, name = "email") { style = "width:100%" }
        }
        dynFields.forEach { field ->
            div(classes = "form-group") {
                label { +field.label }
                input(type = InputType.text, name = "dyn_${field.key}") { style = "width:100%" }
            }
        }
        button(type = ButtonType.button, classes = "btn-primary") {
            style = "margin-top:20px; width:100%; padding:12px;"
            attributes["onclick"] = "Hades.submitForm('/register', 'register-form')"
            +"Antrag jetzt absenden"
        }
    }
}