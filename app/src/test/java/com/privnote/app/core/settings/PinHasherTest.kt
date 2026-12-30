package com.privnote.app.core.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {
    @Test
    fun hashVerifiesCorrectPin() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("123456", salt)
        assertTrue(PinHasher.verify("123456", salt, hash))
        assertFalse(PinHasher.verify("654321", salt, hash))
    }

    @Test
    fun samePinWithDifferentSaltsProducesDifferentHashes() {
        val first = PinHasher.hash("1234", PinHasher.newSalt())
        val second = PinHasher.hash("1234", PinHasher.newSalt())
        assertNotEquals(first, second)
    }
}
