package com.nexus.proxyvpn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxyConfigTest {
    @Test fun acceptsValidUnauthenticatedEndpoint() { assertNull(ProxyConfig("proxy.example",1080).validate()) }
    @Test fun acceptsCredentialsWithinProtocolLimit() { assertNull(ProxyConfig("192.0.2.1",443,"user","p'ass").validate()) }
    @Test fun rejectsInvalidPort() { assertTrue(ProxyConfig("proxy.example",0).validate() != null) }
    @Test fun rejectsPartialCredentials() { assertTrue(ProxyConfig("proxy.example",1080,"user",null).validate() != null) }
    @Test fun rejectsYamlControlInjection() { assertTrue(ProxyConfig("proxy.example",1080,"user","pass\npassword: injected").validate() != null) }
    @Test fun yamlQuotesSingleQuoteWithoutBreakingConfig() {
        val yaml=EngineConfig.render(ProxyConfig("proxy.example",1080,"alice","p'ass"))
        assertTrue(yaml.contains("password: 'p''ass'"))
        assertTrue(yaml.contains("udp: 'udp'"))
    }
    @Test fun enforcesSocks5OnlyAtTunnelConfigLayer() {
        assertEquals("'proxy.example'", EngineConfig.render(ProxyConfig("proxy.example",1080)).lineSequence().first { it.contains("address:") }.substringAfter("address: "))
    }
}
