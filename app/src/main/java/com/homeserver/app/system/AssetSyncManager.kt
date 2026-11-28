package com.homeserver.app.system

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

object AssetSyncManager {

    fun syncAssetsIfNeeded(context: Context): File {
        val targetBaseDir = File(context.getExternalFilesDir(null), "HomeServer")
        val flagFile = File(targetBaseDir, ".initialized")

        if (!flagFile.exists()) {
            targetBaseDir.deleteRecursively()
            targetBaseDir.mkdirs()
            copyAssetFolder(context, "web", File(targetBaseDir, "web"))
            flagFile.writeText("VERSION=1.0.0\nINITIALIZED_AT=${System.currentTimeMillis()}")
        }
        return targetBaseDir
    }

    private fun copyAssetFolder(context: Context, assetPath: String, targetDir: File) {
        val assetManager = context.assets
        val files = assetManager.list(assetPath) ?: return

        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }

        for (file in files) {
            val subAssetPath = if (assetPath.isEmpty()) file else "$assetPath/$file"
            val subTargetFile = File(targetDir, file)
            val subFiles = assetManager.list(subAssetPath)

            if (subFiles != null && subFiles.isNotEmpty()) {
                copyAssetFolder(context, subAssetPath, subTargetFile)
            } else {
                copySingleAsset(context, subAssetPath, subTargetFile)
            }
        }
    }

    private fun copySingleAsset(context: Context, assetPath: String, destinationFile: File) {
        destinationFile.parentFile?.mkdirs()
        var inputStream: InputStream? = null
        var outputStream: OutputStream? = null
        try {
            inputStream = context.assets.open(assetPath)
            outputStream = FileOutputStream(destinationFile)
            val buffer = ByteArray(8192)
            var bytesRead: Int
            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                outputStream.write(buffer, 0, bytesRead)
            }
        } finally {
            inputStream?.close()
            outputStream?.flush()
            outputStream?.close()
        }
    }
}