package com.commutecheck.app.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BroadcastTrustTest {

    @Test
    fun protectedSystemActionsAreRecognized() {
        assertTrue(BroadcastTrust.isProtectedSystemAction(BroadcastTrust.ACTION_BOOT_COMPLETED))
        assertTrue(BroadcastTrust.isProtectedSystemAction(BroadcastTrust.ACTION_POWER_CONNECTED))
        assertTrue(BroadcastTrust.isProtectedSystemAction(BroadcastTrust.ACTION_ENTER_CAR_MODE))
        assertFalse(BroadcastTrust.isProtectedSystemAction(BroadcastTrust.ACTION_CAR_CONNECTION_UPDATED))
        assertFalse(BroadcastTrust.isProtectedSystemAction("com.example.PING"))
    }

    @Test
    fun spoofedCarConnectionDoesNotStartACheck() {
        assertFalse(
            BroadcastTrust.shouldStartCheck(BroadcastTrust.ACTION_CAR_CONNECTION_UPDATED, carConnected = false)
        )
        assertFalse(
            BroadcastTrust.shouldStartCheck(BroadcastTrust.ACTION_ENTER_CAR_MODE, carConnected = false)
        )
        assertFalse(BroadcastTrust.shouldStartCheck("com.example.PING", carConnected = true))
    }

    @Test
    fun realCarConnectionAndUsbPowerCanStartACheck() {
        assertTrue(
            BroadcastTrust.shouldStartCheck(BroadcastTrust.ACTION_CAR_CONNECTION_UPDATED, carConnected = true)
        )
        assertTrue(
            BroadcastTrust.shouldStartCheck(BroadcastTrust.ACTION_POWER_CONNECTED, carConnected = false)
        )
    }
}
