package com.onestankin.smartWH.data.remote

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerConfigTest {
    @Test
    fun firstLaunchRequiresAnExplicitChoiceOnlyWithoutARealServer() {
        assertTrue(ServerConfig.requiresServerChoice(false, ServerConfig.DEMO_URL))
        assertFalse(ServerConfig.requiresServerChoice(true, ServerConfig.DEMO_URL))
        assertFalse(ServerConfig.requiresServerChoice(false, "http://127.0.0.1:8000/"))
    }

    @Test
    fun acceptsWarehouseBaseAddressesWithPortsAndPaths() {
        assertTrue(ServerConfig.isValid("http://127.0.0.1:8000"))
        assertTrue(ServerConfig.isValid("https://warehouse.example/api/"))
        assertTrue(ServerConfig.isValid("http://[::1]:8000/"))
    }

    @Test
    fun rejectsAddressesThatCannotBeUsedAsRetrofitBaseUrls() {
        for (invalid in listOf("http://", "ftp://warehouse", "http://host:99999", "http://host:0",
            "http://host/api?test=1", "http://host/api#cell")) {
            assertFalse(invalid, ServerConfig.isValid(invalid))
        }
    }
}
