package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ServerProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.vpnPreferencesDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "jantit_vpn_profiles")

data class StoredTunnelSettings(
  val profiles: List<ServerProfile> = listOf(ServerProfile.DEFAULT_JANTIT_PROFILE),
  val activeProfileId: String = ServerProfile.DEFAULT_PROFILE_ID,
  val bypassLan: Boolean = true,
  val autoConnectTestPing: Boolean = true,
) {
  val activeProfile: ServerProfile
    get() = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.first()
}

class ProfileRepository(private val context: Context) {

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private object Keys {
    val PROFILES_JSON = stringPreferencesKey("profiles_json")
    val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
    val BYPASS_LAN = booleanPreferencesKey("bypass_lan")
    val AUTO_PING = booleanPreferencesKey("auto_connect_ping")
  }

  val settingsFlow: Flow<StoredTunnelSettings> =
    context.vpnPreferencesDataStore.data.map { prefs ->
      val rawProfiles = prefs[Keys.PROFILES_JSON]
      val parsed =
        if (rawProfiles.isNullOrBlank()) {
          listOf(ServerProfile.DEFAULT_JANTIT_PROFILE)
        } else {
          runCatching { json.decodeFromString<List<ServerProfile>>(rawProfiles) }
            .getOrElse { listOf(ServerProfile.DEFAULT_JANTIT_PROFILE) }
            .ifEmpty { listOf(ServerProfile.DEFAULT_JANTIT_PROFILE) }
        }
      val activeId = prefs[Keys.ACTIVE_PROFILE_ID] ?: parsed.first().id
      val resolvedActiveId =
        if (parsed.any { it.id == activeId }) activeId else parsed.first().id

      StoredTunnelSettings(
        profiles = parsed,
        activeProfileId = resolvedActiveId,
        bypassLan = prefs[Keys.BYPASS_LAN] ?: true,
        autoConnectTestPing = prefs[Keys.AUTO_PING] ?: true,
      )
    }

  suspend fun getCurrentSettings(): StoredTunnelSettings = settingsFlow.first()

  suspend fun selectProfile(profileId: String) {
    context.vpnPreferencesDataStore.edit { prefs ->
      prefs[Keys.ACTIVE_PROFILE_ID] = profileId
    }
  }

  suspend fun saveProfile(profile: ServerProfile, makeActive: Boolean = true) {
    context.vpnPreferencesDataStore.edit { prefs ->
      val current = decodeProfiles(prefs[Keys.PROFILES_JSON])
      val idx = current.indexOfFirst { it.id == profile.id }
      val updated =
        if (idx >= 0) {
          current.toMutableList().apply { this[idx] = profile }
        } else {
          current + profile
        }
      prefs[Keys.PROFILES_JSON] = json.encodeToString(updated)
      if (makeActive) {
        prefs[Keys.ACTIVE_PROFILE_ID] = profile.id
      }
    }
  }

  suspend fun updateBugHost(profileId: String, sni: String, host: String) {
    context.vpnPreferencesDataStore.edit { prefs ->
      val current = decodeProfiles(prefs[Keys.PROFILES_JSON])
      val updated =
        current.map { item ->
          if (item.id == profileId) {
            item.copy(sni = sni.trim(), host = host.trim())
          } else {
            item
          }
        }
      prefs[Keys.PROFILES_JSON] = json.encodeToString(updated)
    }
  }

  suspend fun deleteProfile(profileId: String) {
    context.vpnPreferencesDataStore.edit { prefs ->
      val current = decodeProfiles(prefs[Keys.PROFILES_JSON])
      val remaining = current.filterNot { it.id == profileId }
      val safeList = remaining.ifEmpty { listOf(ServerProfile.DEFAULT_JANTIT_PROFILE) }
      prefs[Keys.PROFILES_JSON] = json.encodeToString(safeList)
      if (prefs[Keys.ACTIVE_PROFILE_ID] == profileId) {
        prefs[Keys.ACTIVE_PROFILE_ID] = safeList.first().id
      }
    }
  }

  suspend fun resetDefaultPreset() {
    context.vpnPreferencesDataStore.edit { prefs ->
      val current = decodeProfiles(prefs[Keys.PROFILES_JSON])
      val withoutDefault =
        current.filterNot { it.id == ServerProfile.DEFAULT_PROFILE_ID }
      val updated = listOf(ServerProfile.DEFAULT_JANTIT_PROFILE) + withoutDefault
      prefs[Keys.PROFILES_JSON] = json.encodeToString(updated)
      prefs[Keys.ACTIVE_PROFILE_ID] = ServerProfile.DEFAULT_PROFILE_ID
    }
  }

  suspend fun setBypassLan(enabled: Boolean) {
    context.vpnPreferencesDataStore.edit { prefs ->
      prefs[Keys.BYPASS_LAN] = enabled
    }
  }

  suspend fun setAutoConnectTestPing(enabled: Boolean) {
    context.vpnPreferencesDataStore.edit { prefs ->
      prefs[Keys.AUTO_PING] = enabled
    }
  }

  private fun decodeProfiles(raw: String?): List<ServerProfile> {
    if (raw.isNullOrBlank()) return listOf(ServerProfile.DEFAULT_JANTIT_PROFILE)
    return runCatching { json.decodeFromString<List<ServerProfile>>(raw) }
      .getOrElse { listOf(ServerProfile.DEFAULT_JANTIT_PROFILE) }
      .ifEmpty { listOf(ServerProfile.DEFAULT_JANTIT_PROFILE) }
  }
}
