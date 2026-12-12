package com.rankly.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceRecoveryCodeTest {

    @Test
    fun `generated code has 128 bits encoded as eight groups`() {
        val code = DeviceRecoveryCode.generate()

        assertTrue(code.matches(Regex("([0-9A-F]{4}-){7}[0-9A-F]{4}")))
        assertEquals(DeviceRecoveryCode.hash(code), DeviceRecoveryCode.hash(code.lowercase().replace("-", " ")))
    }

    @Test
    fun `hash rejects malformed codes and does not equal plaintext`() {
        val code = DeviceRecoveryCode.generate()
        val hash = DeviceRecoveryCode.hash(code)

        assertNotEquals(code, hash)
        assertEquals(64, hash?.length)
        assertNull(DeviceRecoveryCode.hash("not-a-recovery-code"))
    }
}
