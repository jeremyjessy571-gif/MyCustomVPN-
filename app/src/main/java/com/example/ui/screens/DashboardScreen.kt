package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.TunnelStatus
import com.example.ui.components.TunnelReactorButton
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalEmerald
import com.example.ui.viewmodel.VpnDashboardUiState
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun DashboardScreen(
  uiState: VpnDashboardUiState,
  onConnectToggle: () -> Unit,
  onSaveBugHost: (sni: String, host: String, reconnectIfActive: Boolean) -> Unit,
  onMeasurePing: () -> Unit,
  onNavigateProfiles: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val profile = uiState.activeProfile
  var sniInput by rememberSaveable(profile.id, profile.sni) { mutableStateOf(profile.sni) }
  var hostInput by rememberSaveable(profile.id, profile.host) { mutableStateOf(profile.host) }
  var syncSniAndHost by rememberSaveable { mutableStateOf(true) }

  var elapsedSec by remember { mutableStateOf(0L) }
  LaunchedEffect(uiState.status, uiState.stats.connectedSinceMs) {
    val start = uiState.stats.connectedSinceMs
    if (uiState.status == TunnelStatus.CONNECTED && start != null) {
      while (true) {
        elapsedSec = ((System.currentTimeMillis() - start) / 1000L).coerceAtLeast(0L)
        delay(1000L)
      }
    } else {
      elapsedSec = 0L
    }
  }

  val statusLabel =
    when (uiState.status) {
      TunnelStatus.DISCONNECTED -> stringResource(R.string.status_disconnected)
      TunnelStatus.CONNECTING -> stringResource(R.string.status_connecting)
      TunnelStatus.CONNECTED -> stringResource(R.string.status_connected)
      TunnelStatus.DISCONNECTING -> stringResource(R.string.status_disconnecting)
      TunnelStatus.ERROR -> stringResource(R.string.status_error)
    }

  val statusColor =
    when (uiState.status) {
      TunnelStatus.CONNECTED -> SignalEmerald
      TunnelStatus.CONNECTING, TunnelStatus.DISCONNECTING -> SignalAmber
      TunnelStatus.ERROR -> SignalCoral
      TunnelStatus.DISCONNECTED -> MaterialTheme.colorScheme.secondary
    }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors =
              listOf(
                MaterialTheme.colorScheme.background,
                MaterialTheme.colorScheme.surface,
              ),
          ),
        ),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier
          .widthIn(max = 600.dp)
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Status Badge + Core Version Pill
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = CircleShape,
          color = statusColor.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier
                  .size(8.dp)
                  .clip(CircleShape)
                  .background(statusColor),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = statusLabel,
              style = MaterialTheme.typography.labelMedium,
              color = statusColor,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Text(
            text = "${uiState.coreVersion} • TUN",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Hero Connect Reactor
      TunnelReactorButton(
        status = uiState.status,
        onClick = onConnectToggle,
      )

      Spacer(modifier = Modifier.height(8.dp))

      if (uiState.status == TunnelStatus.CONNECTED) {
        Text(
          text = "Session ${formatDuration(elapsedSec)} • MTU 8500 • tun2socks",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      } else {
        Text(
          text = "${profile.address}:${profile.port} • VLESS + WS + TLS",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      AnimatedVisibility(visible = !uiState.lastError.isNullOrBlank()) {
        Card(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(top = 12.dp),
          colors =
            CardDefaults.cardColors(
              containerColor = SignalCoral.copy(alpha = 0.12f),
            ),
          border = BorderStroke(1.dp, SignalCoral.copy(alpha = 0.45f)),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.ErrorOutline,
              contentDescription = "Tunnel error",
              tint = SignalCoral,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = uiState.lastError.orEmpty(),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Live Telemetry Cards
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        TelemetryMetricCard(
          title = "DOWNLINK",
          value = formatRate(uiState.stats.rxRateBps),
          subValue = "Total ${formatBytes(uiState.stats.rxBytes)}",
          icon = Icons.Rounded.ArrowDownward,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.weight(1f),
        )
        TelemetryMetricCard(
          title = "UPLINK",
          value = formatRate(uiState.stats.txRateBps),
          subValue = "Total ${formatBytes(uiState.stats.txBytes)}",
          icon = Icons.Rounded.ArrowUpward,
          tint = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.weight(1f),
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Latency + Route Summary Row
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
          CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
          ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp),
      ) {
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.Speed,
              contentDescription = "Latency",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "TUNNEL LATENCY",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = uiState.stats.latencyMs?.let { "${it} ms" } ?: "Not tested",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }

          OutlinedButton(
            onClick = onMeasurePing,
            enabled = !uiState.isMeasuringPing,
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .testTag("measure_ping_button"),
          ) {
            if (uiState.isMeasuringPing) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Testing")
            } else {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Test tunnel latency",
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Ping")
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Active Server & Custom Bug Host Editor Card
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
          CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
          ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(20.dp),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = "Active VLESS profile",
                tint = MaterialTheme.colorScheme.primary,
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = profile.name,
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${profile.address}:${profile.port} • ${profile.path}",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            OutlinedButton(
              onClick = onNavigateProfiles,
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("switch_profile_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = "Switch or edit server profiles",
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Profiles")
            }
          }

          Spacer(modifier = Modifier.height(14.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "CUSTOM BUG HOST (SNI & WS HOST)",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = "Sync",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(modifier = Modifier.width(6.dp))
              Switch(
                checked = syncSniAndHost,
                onCheckedChange = { checked ->
                  syncSniAndHost = checked
                  if (checked && sniInput.isNotBlank()) {
                    hostInput = sniInput
                  }
                },
                modifier = Modifier.testTag("sync_sni_host_switch"),
              )
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          OutlinedTextField(
            value = sniInput,
            onValueChange = { value ->
              sniInput = value
              if (syncSniAndHost) {
                hostInput = value
              }
            },
            label = { Text("TLS SNI (Bug Host)") },
            placeholder = { Text("sa1.vpnjantit.com") },
            leadingIcon = {
              Icon(
                imageVector = Icons.Outlined.Public,
                contentDescription = "TLS SNI",
              )
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.labelMedium,
            modifier =
              Modifier
                .fillMaxWidth()
                .testTag("sni_input"),
          )

          Spacer(modifier = Modifier.height(10.dp))

          OutlinedTextField(
            value = hostInput,
            onValueChange = { value ->
              hostInput = value
              if (syncSniAndHost && value != sniInput) {
                syncSniAndHost = false
              }
            },
            label = { Text("WebSocket Host Header") },
            placeholder = { Text("sa1.vpnjantit.com") },
            leadingIcon = {
              Icon(
                imageVector = Icons.Outlined.Dns,
                contentDescription = "WebSocket Host",
              )
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.labelMedium,
            modifier =
              Modifier
                .fillMaxWidth()
                .testTag("ws_host_input"),
          )

          Spacer(modifier = Modifier.height(12.dp))

          val hasChanges = sniInput.trim() != profile.sni || hostInput.trim() != profile.host
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = {
                sniInput = profile.address
                hostInput = profile.address
                onSaveBugHost(profile.address, profile.address, uiState.status == TunnelStatus.CONNECTED)
              },
              modifier =
                Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("reset_bughost_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Link,
                contentDescription = "Use server domain",
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Use Server")
            }

            Button(
              onClick = {
                onSaveBugHost(
                  sniInput,
                  hostInput,
                  uiState.status == TunnelStatus.CONNECTED,
                )
              },
              enabled = hasChanges || sniInput.isNotBlank() || hostInput.isNotBlank(),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
              modifier =
                Modifier
                  .weight(1.2f)
                  .minimumInteractiveComponentSize()
                  .testTag("apply_bughost_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Apply bug host",
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                if (uiState.status == TunnelStatus.CONNECTED) "Apply & Reconnect" else "Save Host",
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
private fun TelemetryMetricCard(
  title: String,
  value: String,
  subValue: String,
  icon: ImageVector,
  tint: Color,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier,
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
      ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = RoundedCornerShape(16.dp),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = tint,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = subValue,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

private fun formatRate(bytesPerSec: Long): String {
  val kb = bytesPerSec / 1024.0
  val mb = kb / 1024.0
  return when {
    mb >= 1.0 -> String.format(Locale.US, "%.2f MB/s", mb)
    kb >= 1.0 -> String.format(Locale.US, "%.1f KB/s", kb)
    else -> "$bytesPerSec B/s"
  }
}

private fun formatBytes(bytes: Long): String {
  val kb = bytes / 1024.0
  val mb = kb / 1024.0
  val gb = mb / 1024.0
  return when {
    gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
    mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
    kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
    else -> "$bytes B"
  }
}

private fun formatDuration(totalSeconds: Long): String {
  val hours = totalSeconds / 3600
  val minutes = (totalSeconds % 3600) / 60
  val seconds = totalSeconds % 60
  return if (hours > 0) {
    String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
  } else {
    String.format(Locale.US, "%02d:%02d", minutes, seconds)
  }
}
