package com.onestankin.smartWH.data.remote

import org.junit.Assert.*
import org.junit.Test

class InviteCodeTest {
    private val code = "A61F8C32E490"

    @Test
    fun qrOnlyAcceptsVersionedWarehouseInvitations() {
        assertEquals(code, InviteCode.fromQr("smartwh:invite:v1:" + code))
        for (other in listOf(code, "A-1-2", "2000000000015", "https://warehouse.example/" + code,
            "smartwh:invite:v2:" + code, "smartwh:invite:v1:" + code + "#extra",
            "smartwh:invite:v1:a61f8c32e490", "smartwh:invite:v1:XYZ")) {
            assertNull(other, InviteCode.fromQr(other))
        }
    }

    @Test
    fun manualEntryAcceptsPrintedGroupsAndClipboard() {
        assertEquals(code, InviteCode.fromManual(code))
        assertEquals(code, InviteCode.fromManual("  a61f 8C32 e490  "))
        assertNull(InviteCode.fromManual("smartwh:invite:v1:" + code))
        assertNull(InviteCode.fromManual("A61F-8C32-E490"))
    }

    @Test
    fun credentialsAreOnlySentToSecureOrDevelopmentEndpoints() {
        assertTrue(EmployeeAccount.credentialTransport("https://warehouse.example/api/", false))
        assertTrue(EmployeeAccount.credentialTransport("http://127.0.0.1:8000/", false))
        assertTrue(EmployeeAccount.credentialTransport("http://10.0.2.2:8000/", true))
        assertFalse(EmployeeAccount.credentialTransport("http://10.0.2.2:8000/", false))
        assertFalse(EmployeeAccount.credentialTransport("https://user@warehouse.example/", false))
    }

    @Test
    fun privateNetworkLoginIsAvailableOnlyInDebugBuilds() {
        for (host in listOf("192.168.31.77", "10.1.2.3", "172.16.0.1", "172.31.255.254")) {
            val url = "http://$host:8000/"
            assertTrue(host, EmployeeAccount.credentialTransport(url, debug = true))
            assertFalse(host, EmployeeAccount.credentialTransport(url, debug = false))
        }
    }

    @Test
    fun debugLoginRejectsPublicAndAmbiguousHttpAddresses() {
        for (host in listOf("172.15.255.255", "172.32.0.1", "192.169.1.2", "8.8.8.8",
                "192.168.1.2.example.org", "192.168.1.2@host", "user@192.168.1.2",
                "10.0.0.256", "10.1", "010.0.0.1", "192.168.0.01", "[2001:db8::1]")) {
            assertFalse(host, EmployeeAccount.credentialTransport("http://$host:8000/", debug = true))
        }
    }
}
