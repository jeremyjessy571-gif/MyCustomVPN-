package com.example.data

import com.example.model.LogLevel
import com.example.model.TrafficStats
import com.example.model.TunnelLogEntry
import com.example.model.TunnelStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

object TunnelRuntimeRepository {
  private const val MAX_LOGS = 250
  private val logCounter = AtomicLong(0L)

  private val _status = MutableStateFlow(TunnelStatus.DISCONNECTED)
  val status: StateFlow<TunnelStatus> = _status.asStateFlow()

  private val _stats = MutableStateFlow(TrafficStats())
  val stats: StateFlow<TrafficStats> = _stats.asStateFlow()

  private val _logs = MutableStateFlow<List<TunnelLogEntry>>(emptyList())
  val logs: StateFlow<List<TunnelLogEntry>> = _logs.asStateFlow()

  private val _lastError = MutableStateFlow<String?>(null)
  val lastError: StateFlow<String?> = _lastError.asStateFlow()

  private val _coreVersion = MutableStateFlow("Xray-core")
  val coreVersion: StateFlow<String> = _coreVersion.asStateFlow()

  private val _activeEndpointSummary = MutableStateFlow<String?>(null)
  val activeEndpointSummary: StateFlow<String?> = _activeEndpointSummary.asStateFlow()

  private val _isMeasuringPing = MutableStateFlow(false)
  val isMeasuringPing: StateFlow<Boolean> = _isMeasuringPing.asStateFlow()

  fun updateCoreVersion(version: String) {
    if (version.isNotBlank()) {
      _coreVersion.value = version
    }
  }

  fun updateStatus(status: TunnelStatus, endpointSummary: String? = null) {
    _status.value = status
    if (endpointSummary != null) {
      _activeEndpointSummary.value = endpointSummary
    } else if (status == TunnelStatus.DISCONNECTED) {
      _activeEndpointSummary.value = null
    }
    if (status != TunnelStatus.ERROR) {
      _lastError.value = null
    }
  }

  fun updateError(message: String) {
    _lastError.value = message
    _status.value = TunnelStatus.ERROR
    appendLog(LogLevel.ERROR, message)
  }

  fun updateStats(stats: TrafficStats) {
    _stats.value = stats
  }

  fun updateLatency(latencyMs: Long?) {
    _stats.update { it.copy(latencyMs = latencyMs) }
  }

  fun setMeasuringPing(measuring: Boolean) {
    _isMeasuringPing.value = measuring
  }

  fun resetStats(connectedSinceMs: Long? = null) {
    _stats.value = TrafficStats(connectedSinceMs = connectedSinceMs)
  }

  fun appendLog(level: LogLevel, message: String) {
    val clean = message.trim()
    if (clean.isEmpty()) return
    val entry =
      TunnelLogEntry(
        id = logCounter.incrementAndGet(),
        timestampMs = System.currentTimeMillis(),
        level = level,
        message = clean,
      )
    _logs.update { current ->
      (current + entry).takeLast(MAX_LOGS)
    }
  }

  fun clearLogs() {
    _logs.value = emptyList()
  }
}
