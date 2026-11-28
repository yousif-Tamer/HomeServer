package com.homeserver.app.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.homeserver.app.service.ServerForegroundService
import com.homeserver.app.service.ServiceAction
import com.homeserver.app.system.HardwareMonitor
import com.homeserver.app.system.HardwareStats
import com.homeserver.app.system.NetworkManager
import com.homeserver.app.system.QrCodeGenerator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ServerViewModel(application: Application) : AndroidViewModel(application) {

    private val networkManager = NetworkManager(application)
    private val hardwareMonitor = HardwareMonitor(application)

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning

    private val _serverUrl = MutableStateFlow("http://127.0.0.1:8080")
    val serverUrl: StateFlow<String> = _serverUrl

    private val _qrBitmap = MutableStateFlow<Bitmap?>(null)
    val qrBitmap: StateFlow<Bitmap?> = _qrBitmap

    private val _hardwareStats = MutableStateFlow(hardwareMonitor.getMetrics())
    val hardwareStats: StateFlow<HardwareStats> = _hardwareStats

    init {
        networkManager.startMonitoring()
        viewModelScope.launch {
            networkManager.currentIp.collect { ip ->
                val url = "http://$ip:8080"
                _serverUrl.value = url
                _qrBitmap.value = QrCodeGenerator.generate(url)
            }
        }
        startMetricsLoop()
    }

    private fun startMetricsLoop() {
        viewModelScope.launch {
            while (isActive) {
                _hardwareStats.value = hardwareMonitor.getMetrics()
                delay(3000)
            }
        }
    }

    fun toggleServer() {
        val app = getApplication<Application>()
        if (_isRunning.value) {
            val intent = Intent(app, ServerForegroundService::class.java).apply {
                action = ServiceAction.STOP.name
            }
            app.startService(intent)
            _isRunning.value = false
        } else {
            val intent = Intent(app, ServerForegroundService::class.java).apply {
                action = ServiceAction.START.name
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                app.startForegroundService(intent)
            } else {
                app.startService(intent)
            }
            _isRunning.value = true
        }
    }

    override fun onCleared() {
        super.onCleared()
        networkManager.stopMonitoring()
    }
}