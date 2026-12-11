package com.example.vpn

import com.example.model.ServerProfile
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object XrayConfigGenerator {

  const val LOCAL_SOCKS_HOST = "127.0.0.1"
  const val LOCAL_SOCKS_PORT = 10808
  const val LOCAL_HTTP_PORT = 10809
  const val TUN_IPV4_ADDRESS = "198.18.0.1"
  const val TUN_IPV4_PREFIX = 30
  const val TUN_MTU = 8500

  private val compactJson = Json { encodeDefaults = true }
  private val prettyJson = Json {
    encodeDefaults = true
    prettyPrint = true
  }

  fun buildXrayConfig(
    profile: ServerProfile,
    bypassLan: Boolean = true,
    prettyPrint: Boolean = false,
  ): String {
    val primaryDns = profile.dnsServer.trim().ifBlank { "1.1.1.1" }
    val resolvedHost = profile.host.trim().ifBlank { profile.address.trim() }
    val resolvedSni = profile.sni.trim().ifBlank { resolvedHost }
    val resolvedPath =
      profile.path.trim().let { raw ->
        when {
          raw.isEmpty() -> "/"
          raw.startsWith("/") -> raw
          else -> "/$raw"
        }
      }
    val alpnEntries =
      profile.alpn
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    val root: JsonObject = buildJsonObject {
      put(
        "log",
        buildJsonObject {
          put("loglevel", "warning")
        },
      )

      put("stats", buildJsonObject {})

      put(
        "policy",
        buildJsonObject {
          put(
            "levels",
            buildJsonObject {
              put(
                "8",
                buildJsonObject {
                  put("connIdle", 300)
                  put("downlinkOnly", 1)
                  put("handshake", 4)
                  put("uplinkOnly", 1)
                },
              )
            },
          )
          put(
            "system",
            buildJsonObject {
              put("statsOutboundUplink", true)
              put("statsOutboundDownlink", true)
            },
          )
        },
      )

      put(
        "dns",
        buildJsonObject {
          put(
            "servers",
            buildJsonArray {
              add(primaryDns)
              if (primaryDns != "8.8.8.8") add("8.8.8.8")
            },
          )
        },
      )

      put(
        "inbounds",
        buildJsonArray {
          add(
            buildJsonObject {
              put("tag", "socks-in")
              put("port", LOCAL_SOCKS_PORT)
              put("listen", LOCAL_SOCKS_HOST)
              put("protocol", "socks")
              put(
                "settings",
                buildJsonObject {
                  put("auth", "noauth")
                  put("udp", true)
                  put("userLevel", 8)
                },
              )
              put(
                "sniffing",
                buildJsonObject {
                  put("enabled", true)
                  put(
                    "destOverride",
                    buildJsonArray {
                      add("http")
                      add("tls")
                      add("quic")
                    },
                  )
                  put("routeOnly", false)
                },
              )
            },
          )
          add(
            buildJsonObject {
              put("tag", "http-in")
              put("port", LOCAL_HTTP_PORT)
              put("listen", LOCAL_SOCKS_HOST)
              put("protocol", "http")
              put(
                "settings",
                buildJsonObject {
                  put("userLevel", 8)
                },
              )
            },
          )
        },
      )

      put(
        "outbounds",
        buildJsonArray {
          add(
            buildJsonObject {
              put("tag", "proxy")
              put("protocol", "vless")
              put(
                "settings",
                buildJsonObject {
                  put(
                    "vnext",
                    buildJsonArray {
                      add(
                        buildJsonObject {
                          put("address", profile.address.trim())
                          put("port", profile.port)
                          put(
                            "users",
                            buildJsonArray {
                              add(
                                buildJsonObject {
                                  put("id", profile.uuid.trim())
                                  put("encryption", "none")
                                  put("level", 8)
                                },
                              )
                            },
                          )
                        },
                      )
                    },
                  )
                },
              )
              put(
                "streamSettings",
                buildJsonObject {
                  put("network", profile.network.trim().ifBlank { "ws" })
                  put("security", profile.security.trim().ifBlank { "tls" })

                  if (profile.security.equals("tls", ignoreCase = true)) {
                    put(
                      "tlsSettings",
                      buildJsonObject {
                        put("serverName", resolvedSni)
                        put("allowInsecure", profile.allowInsecure)
                        if (profile.fingerprint.isNotBlank()) {
                          put("fingerprint", profile.fingerprint.trim())
                        }
                        if (alpnEntries.isNotEmpty()) {
                          put(
                            "alpn",
                            buildJsonArray {
                              alpnEntries.forEach { add(it) }
                            },
                          )
                        }
                      },
                    )
                  }

                  if (profile.network.equals("ws", ignoreCase = true)) {
                    put(
                      "wsSettings",
                      buildJsonObject {
                        put("path", resolvedPath)
                        put(
                          "headers",
                          buildJsonObject {
                            put("Host", resolvedHost)
                          },
                        )
                      },
                    )
                  }
                },
              )
            },
          )
          add(
            buildJsonObject {
              put("tag", "direct")
              put("protocol", "freedom")
              put(
                "settings",
                buildJsonObject {
                  put("domainStrategy", "UseIP")
                },
              )
            },
          )
          add(
            buildJsonObject {
              put("tag", "block")
              put("protocol", "blackhole")
            },
          )
        },
      )

      put(
        "routing",
        buildJsonObject {
          put("domainStrategy", "AsIs")
          put(
            "rules",
            buildJsonArray {
              if (bypassLan) {
                add(
                  buildJsonObject {
                    put("type", "field")
                    put(
                      "ip",
                      buildJsonArray {
                        add("10.0.0.0/8")
                        add("172.16.0.0/12")
                        add("192.168.0.0/16")
                        add("127.0.0.0/8")
                        add("169.254.0.0/16")
                        add("224.0.0.0/4")
                        add("fc00::/7")
                        add("fe80::/10")
                      },
                    )
                    put("outboundTag", "direct")
                  },
                )
              }
              add(
                buildJsonObject {
                  put("type", "field")
                  put("port", "0-65535")
                  put("outboundTag", "proxy")
                },
              )
            },
          )
        },
      )
    }

    return if (prettyPrint) {
      prettyJson.encodeToString(JsonObject.serializer(), root)
    } else {
      compactJson.encodeToString(JsonObject.serializer(), root)
    }
  }

  fun buildHevTunnelConfig(
    socksPort: Int = LOCAL_SOCKS_PORT,
    mtu: Int = TUN_MTU,
  ): String {
    return """
      |tunnel:
      |  name: tun0
      |  mtu: $mtu
      |  multi-queue: false
      |  ipv4: $TUN_IPV4_ADDRESS
      |  ipv6: 'fc00::1'
      |
      |socks5:
      |  port: $socksPort
      |  address: $LOCAL_SOCKS_HOST
      |  udp: 'udp'
      |
      |misc:
      |  task-stack-size: 81920
      |  connect-timeout: 5000
      |  read-write-timeout: 60000
      |  log-level: warn
    """.trimMargin()
  }
}
