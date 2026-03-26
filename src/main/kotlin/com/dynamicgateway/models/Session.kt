package com.dynamicgateway.models

import kotlinx.serialization.Serializable

/**
 * Der "Keks"-Inhalt.
 * Wir lassen ihn in den Models, damit alle Routen ihn finden.
 */
@Serializable
data class ZerberusSession(val id: String)
