package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.VpnService
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ProfileRepository
import com.example.data.StoredTunnelSettings
import com.example.data.TunnelRuntimeRepository
import com.example.model.LogLevel
import com.example.model.ServerProfile
import com.example.model.TrafficStats
import com.example.model.TunnelLogEntry
import com.example.model.TunnelStatus
import com.example.vpn.JantitVpnService
import com.example.vpn.XrayConfigGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import libv2ray.Libv2ray

sealed interface VpnUiEvent {
  data object RequestVpnPermission : VpnUiEvent
  data class ShowMessage(val message: String) : VpnUiEvent
}

data class VpnDashboardUiState(
  val settings: StoredTunnelSettings = StoredTunnelSettings(),
  val status: TunnelStatus = TunnelStatus.DISCONNECTED,
  val stats: TrafficStats = TrafficStats(),
  val logs: List<TunnelLogEntry> = emptyList(),
  val lastError: String? = null,
  val coreVersion: String = "Xray-core",
  val activeEndpointSummary: String? = null,
  val isMeasuringPing: Boolean = false,
  val xrayJsonPreview: String = "",
  val hevYamlPreview: String = XrayConfigGenerator.buildHevTunnelConfig(),
) {
  val activeProfile: ServerProfile
    get() = settings.activeProfile
}

class VpnViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = ProfileRepository(application)

  private val _uiEvents = MutableSharedFlow<VpnUiEvent>(extraBufferCapacity = 8)
  val uiEvents: SharedFlow<VpnUiEvent> = _uiEvents.asSharedFlow()

  private val _darkMode = MutableStateFlow(true)
  val darkMode: StateFlow<Boolean> = _darkMode.asStateFlow()

  private data class RuntimeSnapshot(
    val status: TunnelStatus,
    val stats: TrafficStats,
    val logs: List<TunnelLogEntry>,
    val lastError: String?,
    val coreVersion: String,
    val endpointSummary: String?,
    val measuringPing: Boolean,
  )

  private val runtimeFlow =
    combine(
      combine(
        TunnelRuntimeRepository.status,
        TunnelRuntimeRepository.stats,
        TunnelRuntimeRepository.logs,
        TunnelRuntimeRepository.lastError,
      ) { status, stats, logs, lastError ->
        Quad(status, stats, logs, lastError)
      },
      combine(
        TunnelRuntimeRepository.coreVersion,
        TunnelRuntimeRepository.activeEndpointSummary,
        TunnelRuntimeRepository.isMeasuringPing,
      ) { coreVersion, endpointSummary, measuringPing ->
        Triple(coreVersion, endpointSummary, measuringPing)
      },
    ) { left, right ->
      RuntimeSnapshot(
        status = left.first,
        stats = left.second,
        logs = left.third,
        lastError = left.fourth,
        coreVersion = right.first,
        endpointSummary = right.second,
        measuringPing = right.third,
      )
    }

  private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

  val uiState: StateFlow<VpnDashboardUiState> =
    combine(repository.settingsFlow, runtimeFlow) { settings, runtime ->
      VpnDashboardUiState(
        settings = settings,
        status = runtime.status,
        stats = runtime.stats,
        logs = runtime.logs,
        lastError = runtime.lastError,
        coreVersion = runtime.coreVersion,
        activeEndpointSummary = runtime.endpointSummary,
        isMeasuringPing = runtime.measuringPing,
        xrayJsonPreview =
          XrayConfigGenerator.buildXrayConfig(
            profile = settings.activeProfile,
            bypassLan = settings.bypassLan,
            prettyPrint = true,
          ),
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue =
        VpnDashboardUiState(
          xrayJsonPreview =
            XrayConfigGenerator.buildXrayConfig(
              profile = ServerProfile.DEFAULT_JANTIT_PROFILE,
              bypassLan = true,
              prettyPrint = true,
            ),
        ),
    )

  init {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching { Libv2ray.checkVersionX() }
        .onSuccess { version ->
          if (version.isNotBlank()) {
            TunnelRuntimeRepository.updateCoreVersion(version)
          }
        }
    }
  }

  fun toggleDarkTheme() {
    _darkMode.value = !_darkMode.value
  }

  fun onConnectToggleClicked(context: Context) {
    val currentStatus = uiState.value.status
    when (currentStatus) {
      TunnelStatus.CONNECTED, TunnelStatus.CONNECTING -> {
        JantitVpnService.stopTunnel(context)
      }
      TunnelStatus.DISCONNECTED, TunnelStatus.ERROR -> {
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
          _uiEvents.tryEmit(VpnUiEvent.RequestVpnPermission)
        } else {
          startVpnTunnel(context)
        }
      }
      TunnelStatus.DISCONNECTING -> Unit
    }
  }

  fun onVpnPermissionResult(context: Context, granted: Boolean) {
    if (granted) {
      startVpnTunnel(context)
    } else {
      _uiEvents.tryEmit(VpnUiEvent.ShowMessage("VPN permission is required to route device traffic"))
    }
  }

  private fun startVpnTunnel(context: Context) {
    val state = uiState.value
    JantitVpnService.startConnect(
      context = context,
      profile = state.activeProfile,
      bypassLan = state.settings.bypassLan,
    )
  }

  fun updateBugHost(sni: String, host: String, reconnectIfActive: Boolean, context: Context) {
    val cleanSni = sni.trim()
    val cleanHost = host.trim()
    if (cleanSni.isBlank() && cleanHost.isBlank()) {
      _uiEvents.tryEmit(VpnUiEvent.ShowMessage("Enter an SNI or Host value"))
      return
    }
    viewModelScope.launch {
      val current = uiState.value.activeProfile
      val updatedSni = cleanSni.ifBlank { cleanHost }
      val updatedHost = cleanHost.ifBlank { cleanSni }
      repository.updateBugHost(current.id, updatedSni, updatedHost)
      TunnelRuntimeRepository.appendLog(
        LogLevel.INFO,
        "Updated bug host on '${current.name}': SNI=$updatedSni, Host=$updatedHost",
      )
      if (reconnectIfActive && uiState.value.status == TunnelStatus.CONNECTED) {
        val updatedProfile = current.copy(sni = updatedSni, host = updatedHost)
        JantitVpnService.startConnect(
          context = context,
          profile = updatedProfile,
          bypassLan = uiState.value.settings.bypassLan,
        )
        _uiEvents.tryEmit(VpnUiEvent.ShowMessage("Bug host saved & tunnel reconnecting"))
      } else {
        _uiEvents.tryEmit(VpnUiEvent.ShowMessage("Bug host saved (SNI: $updatedSni)"))
      }
    }
  }

  fun measureLatency(context: Context) {
    val state = uiState.value
    if (state.isMeasuringPing) return

    if (state.status == TunnelStatus.CONNECTED) {
      JantitVpnService.triggerPingTest(
        context = context,
        profile = state.activeProfile,
        bypassLan = state.settings.bypassLan,
      )
      return
    }

    viewModelScope.launch {
      TunnelRuntimeRepository.setMeasuringPing(true)
      try {
        val appContext = getApplication<Application>()
        val rtt =
          withContext(Dispatchers.IO) {
            Libv2ray.initCoreEnv(appContext.filesDir.absolutePath, "")
            val jsonCfg =
              XrayConfigGenerator.buildXrayConfig(
                profile = state.activeProfile,
                bypassLan = state.settings.bypassLan,
              )
            Libv2ray.measureOutboundDelay(jsonCfg, "https://www.google.com/generate_204")
          }
        if (rtt >= 0) {
          TunnelRuntimeRepository.updateLatency(rtt)
          TunnelRuntimeRepository.appendLog(LogLevel.INFO, "Outbound VLESS ping: ${rtt}ms")
          _uiEvents.tryEmit(VpnUiEvent.ShowMessage("Handshake latency: ${rtt} ms"))
        } else {
          TunnelRuntimeRepository.updateLatency(null)
          _uiEvents.tryEmit(VpnUiEvent.ShowMessage("Handshake test failed (code $rtt)"))
        }
      } catch (t: Throwable) {
        TunnelRuntimeRepository.updateLatency(null)
        _uiEvents.tryEmit(VpnUiEvent.ShowMessage("Ping error: ${t.message ?: "unknown"}"))
      } finally {
        TunnelRuntimeRepository.setMeasuringPing(false)
      }
    }
  }

  fun selectProfile(profileId: String, context: Context) {
    viewModelScope.launch {
      repository.selectProfile(profileId)
      val selected = uiState.value.settings.profiles.firstOrNull { it.id == profileId }
      if (selected != null && uiState.value.status == TunnelStatus.CONNECTED) {
        JantitVpnService.startConnect(
          context = context,
          profile = selected,
          bypassLan = uiState.value.settings.bypassLan,
        )
        _uiEvents.tryEmit(VpnUiEvent.ShowMessage("Switched tunnel to ${selected.name}"))
      }
    }
  }

  fun saveProfile(profile: ServerProfile) {
    viewModelScope.launch {
      repository.saveProfile(profile, makeActive = true)
      _uiEvents.tryEmit(VpnUiEvent.ShowMessage("Saved profile '${profile.name}'"))
    }
  }

  fun importVlessUri(rawUri: String) {
    ServerProfile.parseVlessUri(rawUri)
      .onSuccess { parsed ->
        viewModelScope.launch {
          repository.saveProfile(parsed, makeActive = true)
          TunnelRuntimeRepository.appendLog(
            LogLevel.INFO,
            "Imported VLESS profile: ${parsed.name} (${parsed.address}:${parsed.port})",
          )
          _uiEvents.tryEmit(VpnUiEvent.ShowMessage("Imported '${parsed.name}'"))
        }
      }
      .onFailure { err ->
        _uiEvents.tryEmit(VpnUiEvent.ShowMessage(err.message ?: "Invalid vless:// URI"))
      }
  }

  fun deleteProfile(profileId: String) {
    viewModelScope.launch {
      repository.deleteProfile(profileId)
      _uiEvents.tryEmit(VpnUiEvent.ShowMessage("Profile removed"))
    }
  }

  fun resetDefaultProfile() {
    viewModelScope.launch {
      repository.resetDefaultPreset()
      _uiEvents.tryEmit(VpnUiEvent.ShowMessage("Restored default Jantit SA1 profile"))
    }
  }

  fun setBypassLan(enabled: Boolean) {
    viewModelScope.launch { repository.setBypassLan(enabled) }
  }

  fun clearLogs() {
    TunnelRuntimeRepository.clearLogs()
  }
}
