package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.model.LogLevel
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.viewmodel.VpnDashboardUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InspectorScreen(
  uiState: VpnDashboardUiState,
  onClearLogs: () -> Unit,
  onNotify: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTab by rememberSaveable { mutableIntStateOf(0) }
  val clipboard = LocalClipboardManager.current

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier
          .widthIn(max = 600.dp)
          .fillMaxSize()
          .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Core Inspector",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )

        Row {
          if (selectedTab == 0) {
            IconButton(
              onClick = onClearLogs,
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("clear_logs_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.DeleteSweep,
                contentDescription = "Clear logs",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          IconButton(
            onClick = {
              val payload =
                when (selectedTab) {
                  0 -> uiState.logs.joinToString("\n") { "[${it.level}] ${it.message}" }
                  1 -> uiState.xrayJsonPreview
                  else -> uiState.hevYamlPreview
                }
              clipboard.setText(AnnotatedString(payload))
              onNotify("Copied output to clipboard")
            },
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .testTag("copy_inspector_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.ContentCopy,
              contentDescription = "Copy output",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      val tabs = listOf("Logs", "Xray JSON", "Tun2Socks")
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        tabs.forEachIndexed { index, label ->
          SegmentedButton(
            selected = selectedTab == index,
            onClick = { selectedTab = index },
            shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
            icon = {
              Icon(
                imageVector = if (index == 0) Icons.Outlined.Terminal else Icons.Outlined.Code,
                contentDescription = label,
                modifier = Modifier.size(16.dp),
              )
            },
          ) {
            Text(label, maxLines = 1)
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      when (selectedTab) {
        0 -> {
          if (uiState.logs.isEmpty()) {
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors =
                CardDefaults.cardColors(
                  containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              shape = RoundedCornerShape(16.dp),
            ) {
              Column(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Icon(
                  imageVector = Icons.Outlined.Terminal,
                  contentDescription = "No logs",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(36.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                  text = "No kernel or Xray events yet",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "Connect the tunnel or run a latency ping to inspect real Xray-core & hev-socks5-tunnel diagnostics.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          } else {
            val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
            Card(
              modifier = Modifier.fillMaxSize(),
              colors =
                CardDefaults.cardColors(
                  containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              shape = RoundedCornerShape(16.dp),
            ) {
              LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                items(uiState.logs.asReversed(), key = { it.id }) { entry ->
                  val levelColor =
                    when (entry.level) {
                      LogLevel.INFO -> MaterialTheme.colorScheme.primary
                      LogLevel.CORE -> MaterialTheme.colorScheme.secondary
                      LogLevel.WARN -> SignalAmber
                      LogLevel.ERROR -> SignalCoral
                    }
                  Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                      text = timeFormat.format(Date(entry.timestampMs)),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = entry.level.name,
                      style = MaterialTheme.typography.labelSmall,
                      color = levelColor,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = entry.message,
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }
            }
          }
        }
        1 -> {
          CodePreviewCard(content = uiState.xrayJsonPreview)
        }
        else -> {
          CodePreviewCard(content = uiState.hevYamlPreview)
        }
      }
    }
  }
}

@Composable
private fun CodePreviewCard(content: String) {
  Card(
    modifier = Modifier.fillMaxSize(),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
      ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = RoundedCornerShape(16.dp),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .horizontalScroll(rememberScrollState())
          .padding(14.dp),
    ) {
      Text(
        text = content,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}
