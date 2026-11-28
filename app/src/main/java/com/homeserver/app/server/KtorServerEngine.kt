package com.homeserver.app.server

import android.content.Context
import com.homeserver.app.server.routes.dashboardRoutes
import com.homeserver.app.server.routes.smartEditorRoutes
import com.homeserver.app.server.routes.staticContentRoutes
import com.homeserver.app.system.HardwareMonitor
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.cio.*
import io.ktor.server.engine.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.plugins.partialcontent.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Duration

class KtorServerEngine(
    private val context: Context,
    private val host: String = "0.0.0.0",
    private val port: Int = 8080
) {
    private var engine: ApplicationEngine? = null
    private val hardwareMonitor = HardwareMonitor(context)

    fun start(baseDir: File) {
        if (engine != null) return

        engine = embeddedServer(CIO, host = host, port = port) {
            install(ContentNegotiation) {
                json(Json {
                    prettyPrint = true
                    isLenient = true
                    ignoreUnknownKeys = true
                })
            }
            install(WebSockets) {
                pingPeriod = Duration.ofSeconds(15)
                timeout = Duration.ofSeconds(15)
                maxFrameSize = Long.MAX_VALUE
                masking = false
            }
            install(CORS) {
                anyHost()
                allowHeader("Authorization")
                allowHeader("Content-Type")
                allowMethod(io.ktor.http.HttpMethod.Options)
                allowMethod(io.ktor.http.HttpMethod.Put)
                allowMethod(io.ktor.http.HttpMethod.Patch)
                allowMethod(io.ktor.http.HttpMethod.Delete)
            }
            install(PartialContent)

            routing {
                staticContentRoutes(baseDir)
                smartEditorRoutes(baseDir)
                dashboardRoutes(hardwareMonitor, baseDir)
            }
        }.start(wait = false)
    }

    fun stop() {
        engine?.stop(1000, 2000)
        engine = null
    }
}