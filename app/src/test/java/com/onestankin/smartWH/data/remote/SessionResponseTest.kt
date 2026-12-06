package com.onestankin.smartWH.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SessionResponseTest {
    private val server = "https://warehouse.invalid/"
    private val valid = """{"name":"Склад","login":"operator","role":"employee","token":"session","expires_at":"2099-01-01T00:00:00+00:00"}"""

    @Test
    fun missingExpiryInAnExistingSessionDefersTheDecisionToTheServer() {
        val legacy = EmployeeSession(server, "Кладовщик", "previous-session", "", "", null)
        assertEquals(false, legacy.expiredAt(System.currentTimeMillis()))
        val known = EmployeeSession(server, "Кладовщик", "current-session", "operator", "employee", 10L)
        assertEquals(false, known.expiredAt(9L))
        assertEquals(true, known.expiredAt(10L))
    }

    @Test
    fun incompatibleResponsesNeverCreateASessionAndAllowRetry() {
        for (body in listOf(null, "", "null", "<html>login</html>", "[]", "{}",
            valid.replace("\"session\"", "{}"), valid.replace("\"session\"", "42"),
            valid.replace("2099", "2001"), valid.replace("2099-01-01", "2099-14-45"),
            valid.replace("employee", "unknown"))) {
            val error = assertThrows(ApiException::class.java) { parseSession(server, body) }
            assertEquals("invalid_session_response", error.code)
        }
        val session = parseSession(server, valid)
        assertEquals("operator", session.login)
        assertEquals("employee", session.role)
        assertEquals("Склад", session.name)
    }
}
