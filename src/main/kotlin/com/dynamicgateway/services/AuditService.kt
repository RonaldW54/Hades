package com.dynamicgateway.services

import com.dynamicgateway.models.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.LocalDateTime
import org.jetbrains.exposed.dao.id.EntityID

object AuditService {
    // Durch das "= null" werden diese Parameter optional!
    fun log(uId: Int?, act: String, det: String? = null, ip: String? = null) {
        transaction {
            // 1. Log schreiben
            ActivityLogs.insert {
                it[userId] = uId?.let { id -> EntityID(id, Users) }
                it[action] = act
                it[details] = det
                it[ipAddress] = ip
            }

            // 2. lastAccess beim User pflegen
            if (uId != null) {
                Users.update({ Users.id eq uId }) {
                    it[lastAccess] = LocalDateTime.now()
                }
            }
        }
    }
}