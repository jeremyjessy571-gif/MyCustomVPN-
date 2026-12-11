package com.example.model

enum class TunnelStatus {
  DISCONNECTED,
  CONNECTING,
  CONNECTED,
  DISCONNECTING,
  ERROR,
}

enum class LogLevel {
  INFO,
  CORE,
  WARN,
  ERROR,
}

data class TunnelLogEntry(
  val id: Long,
  val timestampMs: Long,
  val level: LogLevel,
  val message: String,
)

data class TrafficStats(
  val txBytes: Long = 0L,
  val rxBytes: Long = 0L,
  val txPackets: Long = 0L,
  val rxPackets: Long = 0L,
  val txRateBps: Long = 0L,
  val rxRateBps: Long = 0L,
  val latencyMs: Long? = null,
  val connectedSinceMs: Long? = null,
)
