package com.example.model

import android.net.Uri
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class ServerProfile(
  val id: String = UUID.randomUUID().toString(),
  val name: String = "VLESS Server",
  val address: String = "sa1.vpnjantit.com",
  val port: Int = 10002,
  val uuid: String = "868abc9a-f4f0-11f1-a011-8f15a5790e1f",
  val network: String = "ws",
  val path: String = "/vpnjantit",
  val security: String = "tls",
  val sni: String = "sa1.vpnjantit.com",
  val host: String = "sa1.vpnjantit.com",
  val fingerprint: String = "chrome",
  val alpn: String = "http/1.1",
  val allowInsecure: Boolean = false,
  val dnsServer: String = "1.1.1.1",
  val isDefaultPreset: Boolean = false,
) {
  fun toVlessUri(): String {
    val builder = Uri.Builder()
      .scheme("vless")
      .encodedAuthority("${uuid.trim()}@${address.trim()}:$port")
      .appendQueryParameter("type", network.trim())
      .appendQueryParameter("security", security.trim())
      .appendQueryParameter("path", path.trim().ifBlank { "/" })

    if (host.isNotBlank()) {
      builder.appendQueryParameter("host", host.trim())
    }
    if (sni.isNotBlank()) {
      builder.appendQueryParameter("sni", sni.trim())
    }
    if (fingerprint.isNotBlank()) {
      builder.appendQueryParameter("fp", fingerprint.trim())
    }
    if (alpn.isNotBlank()) {
      builder.appendQueryParameter("alpn", alpn.trim())
    }
    if (allowInsecure) {
      builder.appendQueryParameter("allowInsecure", "1")
    }
    builder.fragment(name.trim())
    return builder.build().toString()
  }

  companion object {
    const val DEFAULT_PROFILE_ID = "jantit-sa1-default"

    val DEFAULT_JANTIT_PROFILE = ServerProfile(
      id = DEFAULT_PROFILE_ID,
      name = "Jantit SA1 • VLESS WS TLS",
      address = "sa1.vpnjantit.com",
      port = 10002,
      uuid = "868abc9a-f4f0-11f1-a011-8f15a5790e1f",
      network = "ws",
      path = "/vpnjantit",
      security = "tls",
      sni = "sa1.vpnjantit.com",
      host = "sa1.vpnjantit.com",
      fingerprint = "chrome",
      alpn = "http/1.1",
      allowInsecure = false,
      dnsServer = "1.1.1.1",
      isDefaultPreset = true,
    )

    fun parseVlessUri(rawUri: String): Result<ServerProfile> = runCatching {
      val trimmed = rawUri.trim()
      require(trimmed.startsWith("vless://", ignoreCase = true)) {
        "URI must start with vless://"
      }
      val uri = Uri.parse(trimmed)
      val uuid = uri.userInfo?.trim().orEmpty()
      require(uuid.isNotBlank()) { "Missing UUID in VLESS URI" }
      val address = uri.host?.trim().orEmpty()
      require(address.isNotBlank()) { "Missing server address in VLESS URI" }
      val port = uri.port.takeIf { it in 1..65535 } ?: 443

      val network = uri.getQueryParameter("type")?.ifBlank { "ws" } ?: "ws"
      val security = uri.getQueryParameter("security")?.ifBlank { "tls" } ?: "tls"
      val path = uri.getQueryParameter("path")?.ifBlank { "/" } ?: "/"
      val host = uri.getQueryParameter("host").orEmpty().ifBlank { address }
      val sni = uri.getQueryParameter("sni").orEmpty().ifBlank { host }
      val fp = uri.getQueryParameter("fp").orEmpty().ifBlank { "chrome" }
      val alpn = uri.getQueryParameter("alpn").orEmpty().ifBlank { "http/1.1" }
      val allowInsecure = uri.getQueryParameter("allowInsecure") == "1" ||
        uri.getQueryParameter("allowInsecure").equals("true", ignoreCase = true)
      val remarks = uri.fragment?.takeIf { it.isNotBlank() } ?: "$address:$port"

      ServerProfile(
        name = remarks,
        address = address,
        port = port,
        uuid = uuid,
        network = network,
        path = path,
        security = security,
        sni = sni,
        host = host,
        fingerprint = fp,
        alpn = alpn,
        allowInsecure = allowInsecure,
      )
    }
  }
}
