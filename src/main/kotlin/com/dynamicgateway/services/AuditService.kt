package com.dynamicgateway.services

import com.dynamicgateway.models.ActivityLogs
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.LocalDateTime

object AuditService {
    fun log(uId: Int?, act: String, type: String = "INFO", det: String? = null, ip: String? = null) {
        transaction {
            ActivityLogs.insert {
                it[userId] = uId
                it[action] = act
                it[logType] = type
                it[details] = det
                it[ipAddress] = ip
                it[createdAt] = LocalDateTime.now()
            }
        }
    }
}