package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.ServerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app_name string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Jantit Tunnel", appName)
  }

  @Test
  fun `vless uri round trip preserves bug host sni and path`() {
    val custom =
      ServerProfile.DEFAULT_JANTIT_PROFILE.copy(
        name = "Jantit Bug Host",
        sni = "zero.example.com",
        host = "ws.example.com",
      )
    val uri = custom.toVlessUri()
    val parsed = ServerProfile.parseVlessUri(uri)
    assertTrue(parsed.isSuccess)
    val restored = parsed.getOrThrow()
    assertEquals("sa1.vpnjantit.com", restored.address)
    assertEquals(10002, restored.port)
    assertEquals("868abc9a-f4f0-11f1-a011-8f15a5790e1f", restored.uuid)
    assertEquals("ws", restored.network)
    assertEquals("/vpnjantit", restored.path)
    assertEquals("tls", restored.security)
    assertEquals("zero.example.com", restored.sni)
    assertEquals("ws.example.com", restored.host)
  }
}
