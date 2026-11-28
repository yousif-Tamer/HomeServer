package com.homeserver.app.server.routes

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.http.content.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import java.io.File

fun Route.staticContentRoutes(baseDir: File) {
    val webDir = File(baseDir, "web")

    // الصفحة الرئيسية الافتراضية
    get("/") {
        val indexHtml = File(webDir, "index.html")
        if (indexHtml.exists()) {
            call.respondFile(indexHtml)
        } else {
            call.respondText("HomeServer Core Initialized. Web portal loading...", ContentType.Text.Plain)
        }
    }

    // تقديم كافة ملفات الواجهة والمنصات
    staticFiles("/", webDir) {
        default("index.html")
        enableAutoHeadResponse()
    }
}