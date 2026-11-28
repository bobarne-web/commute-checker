package com.commutecheck.app.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForegroundStartTest {

    @Test
    fun detectsBlockedForegroundServiceStart() {
        val blocked = ForegroundServiceStartNotAllowedException("not allowed")
        assertTrue(isBlockedForegroundStart(blocked))
        assertTrue(isBlockedForegroundStart(RuntimeException("wrapped", blocked)))
        assertFalse(isBlockedForegroundStart(IllegalStateException("other")))
    }

    private class ForegroundServiceStartNotAllowedException(message: String) : IllegalStateException(message)
}
