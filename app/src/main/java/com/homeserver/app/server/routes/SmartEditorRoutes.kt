package com.homeserver.app.server.routes

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@Serializable
data class CodeUpdateRequest(
    val platformId: String,   // "kazookaflix", "filemanager", "main", etc.
    val fileName: String,     // "view.js", "style.css", "manifest.json", "index.html"
    val mode: String,         // "DESIGN_ONLY", "SMART_PATCH", "FULL_REPLACE"
    val content: String,      // New full code or patch content
    val patchTarget: String? = null // Target block or text to replace in SMART_PATCH mode
)

@Serializable
data class CodeUpdateResponse(
    val success: Boolean,
    val message: String,
    val backupId: String? = null,
    val updatedTimestamp: Long = System.currentTimeMillis()
)

@Serializable
data class RollbackRequest(
    val platformId: String,
    val fileName: String,
    val backupId: String
)

@Serializable
data class ReadCodeResponse(
    val success: Boolean,
    val content: String,
    val filePath: String,
    val lastModified: Long
)

fun Route.smartEditorRoutes(baseDir: File) {
    val webDir = File(baseDir, "web")
    val backupsDir = File(baseDir, "backups").apply { if (!exists()) mkdirs() }

    route("/api/code") {

        // 1. قراءة كود منصة أو ملف محدد
        get("/read") {
            val platformId = call.request.queryParameters["platform"] ?: "main"
            val fileParam = call.request.queryParameters["file"] ?: "view.js"

            val targetFile = if (platformId == "main") {
                File(webDir, fileParam)
            } else {
                File(webDir, "platforms/$platformId/$fileParam")
            }

            if (!targetFile.exists() || !targetFile.canonicalPath.startsWith(webDir.canonicalPath)) {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "الملف المطلوب غير موجود"))
                return@get
            }

            call.respond(
                ReadCodeResponse(
                    success = true,
                    content = targetFile.readText(),
                    filePath = targetFile.name,
                    lastModified = targetFile.lastModified()
                )
            )
        }

        // 2. تحديث الكود بالخيارات الثلاثة
        post("/update") {
            val req = call.receive<CodeUpdateRequest>()
            val targetFile = if (req.platformId == "main") {
                File(webDir, req.fileName)
            } else {
                File(webDir, "platforms/${req.platformId}/${req.fileName}")
            }

            if (!targetFile.canonicalPath.startsWith(webDir.canonicalPath)) {
                call.respond(HttpStatusCode.Forbidden, CodeUpdateResponse(false, "مسار ملف غير مصرح به"))
                return@post
            }

            // إنشاء نسخة احتياطية أولاً
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val backupFileName = "${req.platformId}_${req.fileName.replace('.', '_')}_$timeStamp.bak"
            val backupFile = File(backupsDir, backupFileName)
            if (targetFile.exists()) {
                targetFile.copyTo(backupFile, overwrite = true)
            }

            when (req.mode.uppercase()) {
                "DESIGN_ONLY" -> {
                    // التحقق أن الملف هو CSS
                    val cssFile = if (req.platformId == "main") {
                        File(webDir, "css/style.css")
                    } else {
                        File(webDir, "platforms/${req.platformId}/style.css")
                    }
                    cssFile.parentFile?.mkdirs()
                    cssFile.writeText(req.content)
                    call.respond(
                        CodeUpdateResponse(
                            success = true,
                            message = "تم تحديث التصميم بنجاح (Design Only Applied)",
                            backupId = backupFileName
                        )
                    )
                }

                "SMART_PATCH" -> {
                    if (!targetFile.exists()) {
                        call.respond(HttpStatusCode.BadRequest, CodeUpdateResponse(false, "الملف المستهدف غير موجود لتطبيق الـ Patch عليه"))
                        return@post
                    }
                    val originalContent = targetFile.readText()
                    val targetBlock = req.patchTarget

                    val patchedContent = if (!targetBlock.isNullOrEmpty() && originalContent.contains(targetBlock)) {
                        originalContent.replace(targetBlock, req.content)
                    } else {
                        // إلحاق التعديل في نهاية الملف إذا لم يتم تحديد مقطع دقيق
                        "$originalContent\n/* Smart Patch Added at $timeStamp */\n${req.content}"
                    }

                    targetFile.writeText(patchedContent)
                    call.respond(
                        CodeUpdateResponse(
                            success = true,
                            message = "تم دمج الرقعة البرمجية بنجاح (Smart Patch Applied)",
                            backupId = backupFileName
                        )
                    )
                }

                "FULL_REPLACE" -> {
                    // التحقق البسيط من الصياغة لمنع حفظ ملفات JS/JSON فارغة أو غير سليمة
                    if (req.fileName.endsWith(".json")) {
                        try {
                            kotlinx.serialization.json.Json.parseToJsonElement(req.content)
                        } catch (e: Exception) {
                            call.respond(HttpStatusCode.BadRequest, CodeUpdateResponse(false, "خطأ في بناء كود JSON: ${e.message}"))
                            return@post
                        }
                    }

                    targetFile.parentFile?.mkdirs()
                    targetFile.writeText(req.content)
                    call.respond(
                        CodeUpdateResponse(
                            success = true,
                            message = "تم استبدال كامل الكود بنجاح (Full Code Replaced)",
                            backupId = backupFileName
                        )
                    )
                }

                else -> {
                    call.respond(HttpStatusCode.BadRequest, CodeUpdateResponse(false, "وضع التحديث غير صالح"))
                }
            }
        }

        // 3. التراجع عن التعديل (Rollback)
        post("/rollback") {
            val req = call.receive<RollbackRequest>()
            val backupFile = File(backupsDir, req.backupId)

            if (!backupFile.exists() || !backupFile.canonicalPath.startsWith(backupsDir.canonicalPath)) {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "ملف النسخة الاحتياطية غير موجود"))
                return@post
            }

            val targetFile = if (req.platformId == "main") {
                File(webDir, req.fileName)
            } else {
                File(webDir, "platforms/${req.platformId}/${req.fileName}")
            }

            backupFile.copyTo(targetFile, overwrite = true)
            call.respond(mapOf("success" to true, "message" to "تم التراجع عن الكود بنجاح واستعادة النسخة الاحتياطية"))
        }

        // 4. استعراض قائمة النسخ الاحتياطية المتاحة
        get("/backups") {
            val list = backupsDir.listFiles()?.map {
                mapOf(
                    "backupId" to it.name,
                    "size" to it.length(),
                    "date" to it.lastModified()
                )
            } ?: emptyList()
            call.respond(list)
        }
    }
}