package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ServerProfile
import com.example.ui.viewmodel.VpnDashboardUiState
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen(
  uiState: VpnDashboardUiState,
  onSelectProfile: (String) -> Unit,
  onSaveProfile: (ServerProfile) -> Unit,
  onDeleteProfile: (String) -> Unit,
  onImportUri: (String) -> Unit,
  onResetDefault: () -> Unit,
  onBypassLanChanged: (Boolean) -> Unit,
  onNotify: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboard = LocalClipboardManager.current
  var editingProfile by remember { mutableStateOf<ServerProfile?>(null) }
  var showImportDialog by remember { mutableStateOf(false) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier =
        Modifier
          .widthIn(max = 600.dp)
          .fillMaxSize(),
      contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "VLESS Profiles",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "${uiState.settings.profiles.size} configured endpoint(s)",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { showImportDialog = true },
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("import_vless_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.QrCode2,
                contentDescription = "Import VLESS URI",
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Import")
            }

            IconButton(
              onClick = onResetDefault,
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("reset_default_profile_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Restore,
                contentDescription = "Restore default Jantit SA1 profile",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      item {
        Card(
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
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Bypass LAN & Private Subnets",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Route RFC1918 & local traffic directly without tunneling",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
              checked = uiState.settings.bypassLan,
              onCheckedChange = onBypassLanChanged,
              modifier = Modifier.testTag("bypass_lan_switch"),
            )
          }
        }
      }

      items(uiState.settings.profiles, key = { it.id }) { profile ->
        val isActive = profile.id == uiState.settings.activeProfileId
        ProfileCard(
          profile = profile,
          isActive = isActive,
          canDelete = uiState.settings.profiles.size > 1,
          onSelect = { onSelectProfile(profile.id) },
          onEdit = { editingProfile = profile },
          onCopyUri = {
            clipboard.setText(AnnotatedString(profile.toVlessUri()))
            onNotify("Copied vless:// URI to clipboard")
          },
          onDelete = { onDeleteProfile(profile.id) },
        )
      }
    }

    FloatingActionButton(
      onClick = {
        editingProfile =
          ServerProfile(
            id = UUID.randomUUID().toString(),
            name = "Custom VLESS Node",
            address = "sa1.vpnjantit.com",
            port = 10002,
            uuid = "",
            network = "ws",
            path = "/vpnjantit",
            security = "tls",
            sni = "sa1.vpnjantit.com",
            host = "sa1.vpnjantit.com",
          )
      },
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      modifier =
        Modifier
          .align(Alignment.BottomEnd)
          .padding(20.dp)
          .testTag("add_profile_fab"),
    ) {
      Icon(
        imageVector = Icons.Rounded.Add,
        contentDescription = "Add new VLESS profile",
      )
    }
  }

  editingProfile?.let { profileToEdit ->
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { editingProfile = null },
      sheetState = sheetState,
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      ProfileEditorSheet(
        initial = profileToEdit,
        onDismiss = { editingProfile = null },
        onSave = { updated ->
          onSaveProfile(updated)
          editingProfile = null
        },
      )
    }
  }

  if (showImportDialog) {
    var uriInput by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showImportDialog = false },
      title = { Text("Import VLESS URI") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Paste a vless:// link to add it as an active profile.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = uriInput,
            onValueChange = { uriInput = it },
            label = { Text("vless://...") },
            minLines = 3,
            maxLines = 5,
            textStyle = MaterialTheme.typography.labelMedium,
            modifier =
              Modifier
                .fillMaxWidth()
                .testTag("import_uri_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onImportUri(uriInput)
            showImportDialog = false
          },
          modifier = Modifier.testTag("confirm_import_button"),
        ) {
          Text("Import")
        }
      },
      dismissButton = {
        TextButton(onClick = { showImportDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun ProfileCard(
  profile: ServerProfile,
  isActive: Boolean,
  canDelete: Boolean,
  onSelect: () -> Unit,
  onEdit: () -> Unit,
  onCopyUri: () -> Unit,
  onDelete: () -> Unit,
) {
  Card(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(onClick = onSelect)
        .testTag("profile_card_${profile.id}"),
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
          } else {
            MaterialTheme.colorScheme.surfaceContainer
          },
      ),
    border =
      BorderStroke(
        width = if (isActive) 1.5.dp else 1.dp,
        color =
          if (isActive) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.outlineVariant
          },
      ),
    shape = RoundedCornerShape(18.dp),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector =
              if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = if (isActive) "Active profile" else "Inactive profile",
            tint =
              if (isActive) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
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
              text = "${profile.address}:${profile.port}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Text(
            text = "${profile.network.uppercase()} • ${profile.security.uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Text(
        text = "UUID: ${profile.uuid}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "Path: ${profile.path}  •  SNI: ${profile.sni}  •  Host: ${profile.host}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        IconButton(
          onClick = onCopyUri,
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(
            imageVector = Icons.Outlined.ContentCopy,
            contentDescription = "Copy vless URI",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onEdit,
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .testTag("edit_profile_${profile.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Edit,
            contentDescription = "Edit profile",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
        if (canDelete) {
          IconButton(
            onClick = onDelete,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Delete profile",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ProfileEditorSheet(
  initial: ServerProfile,
  onDismiss: () -> Unit,
  onSave: (ServerProfile) -> Unit,
) {
  var name by remember { mutableStateOf(initial.name) }
  var address by remember { mutableStateOf(initial.address) }
  var portText by remember { mutableStateOf(initial.port.toString()) }
  var uuid by remember { mutableStateOf(initial.uuid) }
  var network by remember { mutableStateOf(initial.network) }
  var path by remember { mutableStateOf(initial.path) }
  var security by remember { mutableStateOf(initial.security) }
  var sni by remember { mutableStateOf(initial.sni) }
  var host by remember { mutableStateOf(initial.host) }
  var fingerprint by remember { mutableStateOf(initial.fingerprint) }
  var dnsServer by remember { mutableStateOf(initial.dnsServer) }
  var allowInsecure by remember { mutableStateOf(initial.allowInsecure) }

  val parsedPort = portText.toIntOrNull()
  val isValid =
    address.isNotBlank() &&
      uuid.isNotBlank() &&
      parsedPort != null &&
      parsedPort in 1..65535

  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = "Edit VLESS Configuration",
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onSurface,
    )

    OutlinedTextField(
      value = name,
      onValueChange = { name = it },
      label = { Text("Profile Name") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = address,
        onValueChange = { address = it },
        label = { Text("Address") },
        singleLine = true,
        textStyle = MaterialTheme.typography.labelMedium,
        modifier = Modifier.weight(2f),
      )
      OutlinedTextField(
        value = portText,
        onValueChange = { portText = it.filter { ch -> ch.isDigit() } },
        label = { Text("Port") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = MaterialTheme.typography.labelMedium,
        modifier = Modifier.weight(1f),
      )
    }

    OutlinedTextField(
      value = uuid,
      onValueChange = { uuid = it },
      label = { Text("UUID") },
      singleLine = true,
      textStyle = MaterialTheme.typography.labelMedium,
      modifier = Modifier.fillMaxWidth(),
    )

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = network,
        onValueChange = { network = it },
        label = { Text("Network") },
        singleLine = true,
        textStyle = MaterialTheme.typography.labelMedium,
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = security,
        onValueChange = { security = it },
        label = { Text("Security") },
        singleLine = true,
        textStyle = MaterialTheme.typography.labelMedium,
        modifier = Modifier.weight(1f),
      )
    }

    OutlinedTextField(
      value = path,
      onValueChange = { path = it },
      label = { Text("WebSocket Path") },
      singleLine = true,
      textStyle = MaterialTheme.typography.labelMedium,
      modifier = Modifier.fillMaxWidth(),
    )

    OutlinedTextField(
      value = sni,
      onValueChange = { sni = it },
      label = { Text("TLS SNI (Bug Host)") },
      singleLine = true,
      textStyle = MaterialTheme.typography.labelMedium,
      modifier = Modifier.fillMaxWidth(),
    )

    OutlinedTextField(
      value = host,
      onValueChange = { host = it },
      label = { Text("WebSocket Host Header") },
      singleLine = true,
      textStyle = MaterialTheme.typography.labelMedium,
      modifier = Modifier.fillMaxWidth(),
    )

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = fingerprint,
        onValueChange = { fingerprint = it },
        label = { Text("uTLS Fingerprint") },
        singleLine = true,
        textStyle = MaterialTheme.typography.labelMedium,
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = dnsServer,
        onValueChange = { dnsServer = it },
        label = { Text("Tunnel DNS") },
        singleLine = true,
        textStyle = MaterialTheme.typography.labelMedium,
        modifier = Modifier.weight(1f),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Allow Insecure TLS",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Switch(
        checked = allowInsecure,
        onCheckedChange = { allowInsecure = it },
      )
    }

    Spacer(modifier = Modifier.height(6.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      OutlinedButton(
        onClick = onDismiss,
        modifier =
          Modifier
            .weight(1f)
            .minimumInteractiveComponentSize(),
      ) {
        Text("Cancel")
      }
      Button(
        onClick = {
          onSave(
            initial.copy(
              name = name.trim().ifBlank { "${address.trim()}:$parsedPort" },
              address = address.trim(),
              port = parsedPort ?: 10002,
              uuid = uuid.trim(),
              network = network.trim().ifBlank { "ws" },
              path = path.trim().ifBlank { "/" },
              security = security.trim().ifBlank { "tls" },
              sni = sni.trim().ifBlank { address.trim() },
              host = host.trim().ifBlank { sni.trim().ifBlank { address.trim() } },
              fingerprint = fingerprint.trim().ifBlank { "chrome" },
              dnsServer = dnsServer.trim().ifBlank { "1.1.1.1" },
              allowInsecure = allowInsecure,
            ),
          )
        },
        enabled = isValid,
        modifier =
          Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .testTag("save_profile_button"),
      ) {
        Text("Save Profile")
      }
    }

    Spacer(modifier = Modifier.height(20.dp))
  }
}
