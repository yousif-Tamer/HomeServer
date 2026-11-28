package com.homeserver.app.system

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import kotlinx.serialization.Serializable

@Serializable
data class HardwareStats(
    val totalRamMb: Long,
    val usedRamMb: Long,
    val freeRamMb: Long,
    val ramUsagePercent: Int,
    val totalStorageGb: Double,
    val freeStorageGb: Double,
    val storageUsagePercent: Int
)

class HardwareMonitor(private val context: Context) {

    fun getMetrics(): HardwareStats {
        val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        actManager.getMemoryInfo(memInfo)

        val totalRam = memInfo.totalMem / (1024 * 1024)
        val freeRam = memInfo.availMem / (1024 * 1024)
        val usedRam = totalRam - freeRam
        val ramPercent = if (totalRam > 0) ((usedRam * 100) / totalRam).toInt() else 0

        val stat = StatFs(Environment.getDataDirectory().path)
        val blockSize = stat.blockSizeLong
        val totalBlocks = stat.blockCountLong
        val availableBlocks = stat.availableBlocksLong

        val totalStorageBytes = totalBlocks * blockSize
        val freeStorageBytes = availableBlocks * blockSize
        val usedStorageBytes = totalStorageBytes - freeStorageBytes

        val totalStorageGb = Math.round((totalStorageBytes.toDouble() / (1024 * 1024 * 1024)) * 10.0) / 10.0
        val freeStorageGb = Math.round((freeStorageBytes.toDouble() / (1024 * 1024 * 1024)) * 10.0) / 10.0
        val storagePercent = if (totalStorageBytes > 0) {
            ((usedStorageBytes * 100) / totalStorageBytes).toInt()
        } else 0

        return HardwareStats(
            totalRamMb = totalRam,
            usedRamMb = usedRam,
            freeRamMb = freeRam,
            ramUsagePercent = ramPercent,
            totalStorageGb = totalStorageGb,
            freeStorageGb = freeStorageGb,
            storageUsagePercent = storagePercent
        )
    }
}