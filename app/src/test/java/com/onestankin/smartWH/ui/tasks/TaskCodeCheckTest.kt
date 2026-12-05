package com.onestankin.smartWH.ui.tasks

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskCodeCheckTest {
    @Test
    fun rejectedOptionalCodeNeedsAnotherVerificationOrExplicitSkip() {
        val check = TaskCodeCheck()
        assertTrue(check.allows(null, required = false))
        check.accept("one")
        check.reject()
        assertFalse(check.allows("one", required = false))
        assertFalse(check.allows("", required = false))
        check.accept("two")
        assertTrue(check.allows("two", required = false))
        check.reject()
        check.skip()
        assertTrue(check.allows(null, required = false))
        assertFalse(check.allows(null, required = true))
    }
}
