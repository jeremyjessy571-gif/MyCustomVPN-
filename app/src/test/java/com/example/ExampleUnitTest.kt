package com.example

import com.example.model.ServerProfile
import com.example.vpn.XrayConfigGenerator
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun defaultProfile_matchesJantitPreset() {
    val profile = ServerProfile.DEFAULT_JANTIT_PROFILE
    assertEquals("sa1.vpnjantit.com", profile.address)
    assertEquals(10002, profile.port)
    assertEquals("868abc9a-f4f0-11f1-a011-8f15a5790e1f", profile.uuid)
    assertEquals("ws", profile.network)
    assertEquals("/vpnjantit", profile.path)
    assertEquals("tls", profile.security)
    assertEquals("sa1.vpnjantit.com", profile.sni)
    assertEquals("sa1.vpnjantit.com", profile.host)
  }

  @Test
  fun xrayConfig_containsVlessWsTlsAndCustomBugHost() {
    val customProfile =
      ServerProfile.DEFAULT_JANTIT_PROFILE.copy(
        sni = "bug.example.org",
        host = "cdn.example.org",
      )
    val jsonString = XrayConfigGenerator.buildXrayConfig(customProfile, bypassLan = true)
    val root = Json.parseToJsonElement(jsonString).jsonObject

    val socksIn = root["inbounds"]!!.jsonArray[0].jsonObject
    assertEquals("socks", socksIn["protocol"]!!.jsonPrimitive.content)
    assertEquals("10808", socksIn["port"]!!.jsonPrimitive.content)

    val proxyOutbound = root["outbounds"]!!.jsonArray[0].jsonObject
    assertEquals("vless", proxyOutbound["protocol"]!!.jsonPrimitive.content)

    val vnext = proxyOutbound["settings"]!!.jsonObject["vnext"]!!.jsonArray[0].jsonObject
    assertEquals("sa1.vpnjantit.com", vnext["address"]!!.jsonPrimitive.content)
    assertEquals("10002", vnext["port"]!!.jsonPrimitive.content)
    assertEquals(
      "868abc9a-f4f0-11f1-a011-8f15a5790e1f",
      vnext["users"]!!.jsonArray[0].jsonObject["id"]!!.jsonPrimitive.content,
    )

    val stream = proxyOutbound["streamSettings"]!!.jsonObject
    assertEquals("ws", stream["network"]!!.jsonPrimitive.content)
    assertEquals("tls", stream["security"]!!.jsonPrimitive.content)
    assertEquals(
      "bug.example.org",
      stream["tlsSettings"]!!.jsonObject["serverName"]!!.jsonPrimitive.content,
    )
    assertEquals(
      "/vpnjantit",
      stream["wsSettings"]!!.jsonObject["path"]!!.jsonPrimitive.content,
    )
    assertEquals(
      "cdn.example.org",
      stream["wsSettings"]!!.jsonObject["headers"]!!.jsonObject["Host"]!!.jsonPrimitive.content,
    )
  }

  @Test
  fun hevTunnelConfig_pointsToLocalSocks5Udp() {
    val yaml = XrayConfigGenerator.buildHevTunnelConfig()
    assertTrue(yaml.contains("address: 127.0.0.1"))
    assertTrue(yaml.contains("port: 10808"))
    assertTrue(yaml.contains("udp: 'udp'"))
    assertTrue(yaml.contains("mtu: 8500"))
  }
}
