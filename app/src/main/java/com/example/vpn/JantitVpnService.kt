package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.TunnelRuntimeRepository
import com.example.model.LogLevel
import com.example.model.ServerProfile
import com.example.model.TrafficStats
import com.example.model.TunnelStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import org.amnezia.awg.hevtunnel.TProxyService
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

class JantitVpnService : VpnService() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private var tunInterface: ParcelFileDescriptor? = null
  private var coreController: CoreController? = null
  private var statsPollingJob: Job? = null
  private var activeProfile: ServerProfile? = null
  private var connectedSinceMs: Long = 0L

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
    runCatching {
      val version = Libv2ray.checkVersionX()
      TunnelRuntimeRepository.updateCoreVersion(version)
      TunnelRuntimeRepository.appendLog(LogLevel.INFO, "Initialized Xray core: $version")
    }.onFailure { err ->
      TunnelRuntimeRepository.appendLog(
        LogLevel.WARN,
        "Core version check deferred: ${err.message}",
      )
    }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_DISCONNECT -> {
        serviceScope.launch { stopTunnel(userInitiated = true) }
        return START_NOT_STICKY
      }
      ACTION_MEASURE_PING -> {
        val rawProfile = intent.getStringExtra(EXTRA_PROFILE_JSON)
        val bypassLan = intent.getBooleanExtra(EXTRA_BYPASS_LAN, true)
        serviceScope.launch { measureLatency(rawProfile, bypassLan) }
        return START_STICKY
      }
      ACTION_CONNECT, null -> {
        val rawProfile = intent?.getStringExtra(EXTRA_PROFILE_JSON)
        val bypassLan = intent?.getBooleanExtra(EXTRA_BYPASS_LAN, true) ?: true
        val profile =
          rawProfile?.let {
            runCatching { json.decodeFromString<ServerProfile>(it) }.getOrNull()
          } ?: ServerProfile.DEFAULT_JANTIT_PROFILE

        promoteToForeground(
          getString(R.string.vpn_notification_connecting),
        )
        serviceScope.launch { startTunnel(profile, bypassLan) }
        return START_STICKY
      }
      else -> return START_NOT_STICKY
    }
  }

  private suspend fun startTunnel(profile: ServerProfile, bypassLan: Boolean) {
    if (TunnelRuntimeRepository.status.value == TunnelStatus.CONNECTED ||
      TunnelRuntimeRepository.status.value == TunnelStatus.CONNECTING
    ) {
      stopTunnel(userInitiated = false)
    }

    activeProfile = profile
    TunnelRuntimeRepository.updateStatus(
      TunnelStatus.CONNECTING,
      "${profile.address}:${profile.port} (SNI: ${profile.sni.ifBlank { profile.address }})",
    )
    TunnelRuntimeRepository.appendLog(
      LogLevel.INFO,
      "Starting VLESS + ${profile.network.uppercase()} + ${profile.security.uppercase()} tunnel -> " +
        "${profile.address}:${profile.port} (SNI=${profile.sni}, Host=${profile.host})",
    )

    try {
      Libv2ray.initCoreEnv(filesDir.absolutePath, "")
      val xrayConfigJson = XrayConfigGenerator.buildXrayConfig(profile, bypassLan = bypassLan)

      val controller = Libv2ray.newCoreController(
        object : CoreCallbackHandler {
          override fun startup(): Long {
            TunnelRuntimeRepository.appendLog(LogLevel.CORE, "Xray CoreController startup()")
            return 0L
          }

          override fun shutdown(): Long {
            TunnelRuntimeRepository.appendLog(LogLevel.CORE, "Xray CoreController shutdown()")
            return 0L
          }

          override fun onEmitStatus(code: Long, message: String?): Long {
            if (!message.isNullOrBlank()) {
              TunnelRuntimeRepository.appendLog(LogLevel.CORE, "[$code] $message")
            }
            return 0L
          }
        },
      )
      coreController = controller

      // Start Xray core loop on local SOCKS5/HTTP inbounds (tunFd=0; hev-socks5-tunnel handles TUN)
      controller.startLoop(xrayConfigJson, 0)
      TunnelRuntimeRepository.appendLog(
        LogLevel.CORE,
        "Xray loop started on ${XrayConfigGenerator.LOCAL_SOCKS_HOST}:${XrayConfigGenerator.LOCAL_SOCKS_PORT}",
      )

      waitForLocalSocksPort(
        host = XrayConfigGenerator.LOCAL_SOCKS_HOST,
        port = XrayConfigGenerator.LOCAL_SOCKS_PORT,
      )

      val builder = Builder()
        .setSession(profile.name)
        .setMtu(XrayConfigGenerator.TUN_MTU)
        .addAddress(XrayConfigGenerator.TUN_IPV4_ADDRESS, XrayConfigGenerator.TUN_IPV4_PREFIX)
        .addRoute("0.0.0.0", 0)
        .addDnsServer(profile.dnsServer.trim().ifBlank { "1.1.1.1" })

      // Exclude our own app so Xray outbound TLS/WebSocket sockets bypass the TUN interface
      runCatching { builder.addDisallowedApplication(packageName) }
        .onFailure { err ->
          TunnelRuntimeRepository.appendLog(
            LogLevel.WARN,
            "addDisallowedApplication failed: ${err.message}",
          )
        }

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        builder.setMetered(false)
      }

      val pfd = builder.establish()
        ?: throw IllegalStateException("VpnService.Builder.establish() returned null")
      tunInterface = pfd

      val tproxyConfFile = File(filesDir, "hev-socks5-tunnel.yml")
      tproxyConfFile.writeText(XrayConfigGenerator.buildHevTunnelConfig())

      TProxyService.TProxyStartService(tproxyConfFile.absolutePath, pfd.fd)
      TunnelRuntimeRepository.appendLog(
        LogLevel.INFO,
        "hev-socks5-tunnel attached to TUN fd=${pfd.fd} (MTU ${XrayConfigGenerator.TUN_MTU})",
      )

      connectedSinceMs = System.currentTimeMillis()
      TunnelRuntimeRepository.resetStats(connectedSinceMs = connectedSinceMs)
      TunnelRuntimeRepository.updateStatus(
        TunnelStatus.CONNECTED,
        "${profile.address}:${profile.port} • SNI ${profile.sni.ifBlank { profile.address }}",
      )
      updateNotification(
        getString(
          R.string.vpn_notification_connected,
          profile.address,
          profile.sni.ifBlank { profile.address },
        ),
      )

      startStatsLoop()
      launchInitialLatencyCheck()
    } catch (t: Throwable) {
      TunnelRuntimeRepository.updateError("Tunnel startup failed: ${t.message ?: t::class.simpleName}")
      cleanupResources()
      stopForegroundCompat()
      stopSelf()
    }
  }

  private suspend fun waitForLocalSocksPort(host: String, port: Int) {
    repeat(20) {
      val ready =
        runCatching {
          Socket().use { socket ->
            socket.connect(InetSocketAddress(host, port), 150)
            true
          }
        }.getOrDefault(false)
      if (ready) return
      delay(75)
    }
    throw IllegalStateException("Local Xray SOCKS5 inbound $host:$port did not open in time")
  }

  private fun startStatsLoop() {
    statsPollingJob?.cancel()
    statsPollingJob =
      serviceScope.launch {
        var lastTxBytes = 0L
        var lastRxBytes = 0L
        var lastSampleTime = System.currentTimeMillis()

        while (isActive && TunnelRuntimeRepository.status.value == TunnelStatus.CONNECTED) {
          delay(1000L)
          val now = System.currentTimeMillis()
          val elapsedSec = ((now - lastSampleTime).coerceAtLeast(250L)) / 1000.0

          val rawStats = runCatching { TProxyService.TProxyGetStats() }.getOrNull()
          if (rawStats != null && rawStats.size >= 4) {
            val txPackets = rawStats[0].coerceAtLeast(0L)
            val txBytes = rawStats[1].coerceAtLeast(0L)
            val rxPackets = rawStats[2].coerceAtLeast(0L)
            val rxBytes = rawStats[3].coerceAtLeast(0L)

            val txDelta = (txBytes - lastTxBytes).coerceAtLeast(0L)
            val rxDelta = (rxBytes - lastRxBytes).coerceAtLeast(0L)
            val txRateBps = (txDelta / elapsedSec).toLong()
            val rxRateBps = (rxDelta / elapsedSec).toLong()

            lastTxBytes = txBytes
            lastRxBytes = rxBytes
            lastSampleTime = now

            val currentLatency = TunnelRuntimeRepository.stats.value.latencyMs
            TunnelRuntimeRepository.updateStats(
              TrafficStats(
                txBytes = txBytes,
                rxBytes = rxBytes,
                txPackets = txPackets,
                rxPackets = rxPackets,
                txRateBps = txRateBps,
                rxRateBps = rxRateBps,
                latencyMs = currentLatency,
                connectedSinceMs = connectedSinceMs,
              ),
            )
          }
        }
      }
  }

  private fun launchInitialLatencyCheck() {
    serviceScope.launch {
      delay(400L)
      measureLatency(rawProfileJson = null, bypassLan = true)
    }
  }

  private suspend fun measureLatency(rawProfileJson: String?, bypassLan: Boolean) {
    if (TunnelRuntimeRepository.isMeasuringPing.value) return
    TunnelRuntimeRepository.setMeasuringPing(true)
    try {
      val controller = coreController
      val rtt =
        withContext(Dispatchers.IO) {
          if (controller != null && controller.isRunning) {
            controller.measureDelay(PING_TEST_URL)
          } else {
            val profile =
              rawProfileJson?.let {
                runCatching { json.decodeFromString<ServerProfile>(it) }.getOrNull()
              } ?: activeProfile ?: ServerProfile.DEFAULT_JANTIT_PROFILE
            Libv2ray.initCoreEnv(filesDir.absolutePath, "")
            val xrayConfig = XrayConfigGenerator.buildXrayConfig(profile, bypassLan = bypassLan)
            Libv2ray.measureOutboundDelay(xrayConfig, PING_TEST_URL)
          }
        }
      if (rtt >= 0) {
        TunnelRuntimeRepository.updateLatency(rtt)
        TunnelRuntimeRepository.appendLog(LogLevel.INFO, "Tunnel RTT latency: ${rtt}ms")
      } else {
        TunnelRuntimeRepository.updateLatency(null)
        TunnelRuntimeRepository.appendLog(LogLevel.WARN, "Latency test failed (code=$rtt)")
      }
    } catch (t: Throwable) {
      TunnelRuntimeRepository.updateLatency(null)
      TunnelRuntimeRepository.appendLog(LogLevel.WARN, "Latency check error: ${t.message}")
    } finally {
      TunnelRuntimeRepository.setMeasuringPing(false)
    }
  }

  private fun stopTunnel(userInitiated: Boolean) {
    if (userInitiated) {
      TunnelRuntimeRepository.updateStatus(TunnelStatus.DISCONNECTING)
      TunnelRuntimeRepository.appendLog(LogLevel.INFO, "Disconnecting tunnel…")
    }
    cleanupResources()
    TunnelRuntimeRepository.resetStats(connectedSinceMs = null)
    TunnelRuntimeRepository.updateStatus(TunnelStatus.DISCONNECTED)
    TunnelRuntimeRepository.appendLog(LogLevel.INFO, "Tunnel disconnected cleanly")
    stopForegroundCompat()
    stopSelf()
  }

  private fun cleanupResources() {
    statsPollingJob?.cancel()
    statsPollingJob = null

    runCatching { TProxyService.TProxyStopService() }
      .onFailure { err ->
        TunnelRuntimeRepository.appendLog(LogLevel.WARN, "TProxyStopService: ${err.message}")
      }

    runCatching {
      coreController?.let { controller ->
        if (controller.isRunning) {
          controller.stopLoop()
        }
      }
    }.onFailure { err ->
      TunnelRuntimeRepository.appendLog(LogLevel.WARN, "Core stopLoop: ${err.message}")
    }
    coreController = null

    runCatching { tunInterface?.close() }
    tunInterface = null
  }

  override fun onRevoke() {
    TunnelRuntimeRepository.appendLog(LogLevel.WARN, "VPN permission revoked by system")
    serviceScope.launch { stopTunnel(userInitiated = false) }
    super.onRevoke()
  }

  override fun onDestroy() {
    cleanupResources()
    serviceScope.cancel()
    super.onDestroy()
  }

  private fun promoteToForeground(contentText: String) {
    val notification = buildNotification(contentText)
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        startForeground(
          NOTIFICATION_ID,
          notification,
          ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
      } else {
        startForeground(NOTIFICATION_ID, notification)
      }
    } catch (se: SecurityException) {
      TunnelRuntimeRepository.appendLog(
        LogLevel.ERROR,
        "Foreground service permission error: ${se.message}",
      )
    }
  }

  private fun updateNotification(contentText: String) {
    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    nm.notify(NOTIFICATION_ID, buildNotification(contentText))
  }

  private fun buildNotification(contentText: String): Notification {
    val openAppIntent =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val disconnectIntent =
      PendingIntent.getService(
        this,
        1,
        Intent(this, JantitVpnService::class.java).apply {
          action = ACTION_DISCONNECT
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(getString(R.string.vpn_notification_title))
      .setContentText(contentText)
      .setContentIntent(openAppIntent)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
      .addAction(0, getString(R.string.vpn_action_disconnect), disconnectIntent)
      .build()
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          getString(R.string.vpn_notification_channel_name),
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          description = getString(R.string.vpn_notification_channel_desc)
        }
      val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      nm.createNotificationChannel(channel)
    }
  }

  private fun stopForegroundCompat() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      stopForeground(STOP_FOREGROUND_REMOVE)
    } else {
      @Suppress("DEPRECATION")
      stopForeground(true)
    }
  }

  companion object {
    const val ACTION_CONNECT = "com.example.vpn.ACTION_CONNECT"
    const val ACTION_DISCONNECT = "com.example.vpn.ACTION_DISCONNECT"
    const val ACTION_MEASURE_PING = "com.example.vpn.ACTION_MEASURE_PING"

    const val EXTRA_PROFILE_JSON = "extra_profile_json"
    const val EXTRA_BYPASS_LAN = "extra_bypass_lan"

    private const val CHANNEL_ID = "jantit_vpn_tunnel_channel"
    private const val NOTIFICATION_ID = 10042
    private const val PING_TEST_URL = "https://www.google.com/generate_204"

    private val encoderJson = Json { encodeDefaults = true }

    fun startConnect(context: Context, profile: ServerProfile, bypassLan: Boolean) {
      val intent =
        Intent(context, JantitVpnService::class.java).apply {
          action = ACTION_CONNECT
          putExtra(EXTRA_PROFILE_JSON, encoderJson.encodeToString(profile))
          putExtra(EXTRA_BYPASS_LAN, bypassLan)
        }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stopTunnel(context: Context) {
      val intent =
        Intent(context, JantitVpnService::class.java).apply {
          action = ACTION_DISCONNECT
        }
      context.startService(intent)
    }

    fun triggerPingTest(context: Context, profile: ServerProfile, bypassLan: Boolean) {
      val intent =
        Intent(context, JantitVpnService::class.java).apply {
          action = ACTION_MEASURE_PING
          putExtra(EXTRA_PROFILE_JSON, encoderJson.encodeToString(profile))
          putExtra(EXTRA_BYPASS_LAN, bypassLan)
        }
      context.startService(intent)
    }
  }
}
