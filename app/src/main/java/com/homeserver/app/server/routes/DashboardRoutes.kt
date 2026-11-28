package com.homeserver.app.server.routes

import com.homeserver.app.system.HardwareMonitor
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

object SessionTracker {
    val activeConnections = AtomicInteger(0)
    val connectedIps = Collections.synchronizedSet(mutableSetOf<String>())
}

fun Route.dashboardRoutes(hardwareMonitor: HardwareMonitor, baseDir: File) {
    webSocket("/ws/dashboard") {
        SessionTracker.activeConnections.incrementAndGet()
        val clientIp = call.request.local.remoteHost
        SessionTracker.connectedIps.add(clientIp)
        val startTime = System.currentTimeMillis()

        try {
            while (isActive) {
                val stats = hardwareMonitor.getMetrics()
                val uptimeSec = (System.currentTimeMillis() - startTime) / 1000

                val payload = mapOf(
                    "activeSessions" to SessionTracker.activeConnections.get().toString(),
                    "ramUsagePercent" to stats.ramUsagePercent.toString(),
                    "usedRamMb" to stats.usedRamMb.toString(),
                    "totalRamMb" to stats.totalRamMb.toString(),
                    "storageUsagePercent" to stats.storageUsagePercent.toString(),
                    "freeStorageGb" to stats.freeStorageGb.toString(),
                    "uptimeSeconds" to uptimeSec.toString(),
                    "connectedIps" to SessionTracker.connectedIps.toList()
                )
                send(Frame.Text(Json.encodeToString(payload)))
                delay(2000) // تحديث كل ثانيتين
            }
        } finally {
            SessionTracker.activeConnections.decrementAndGet()
            SessionTracker.connectedIps.remove(clientIp)
        }
    }
}