package com.example

import com.example.security.PinHasher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    @Test
    fun `valid pin formats accepted and invalid formats rejected`() {
        assertTrue(PinHasher.isValidPinFormat("1234"))
        assertTrue(PinHasher.isValidPinFormat("98765432"))
        assertFalse(PinHasher.isValidPinFormat("123"))
        assertFalse(PinHasher.isValidPinFormat("123456789"))
        assertFalse(PinHasher.isValidPinFormat("12ab"))
        assertFalse(PinHasher.isValidPinFormat(""))
    }

    @Test
    fun `hashed pin uses unique random salt and verifies accurately`() {
        val hash1 = PinHasher.hashPin("4829")
        val hash2 = PinHasher.hashPin("4829")

        assertNotEquals(hash1, hash2)
        assertTrue(PinHasher.verifyPin("4829", hash1))
        assertTrue(PinHasher.verifyPin("4829", hash2))
        assertFalse(PinHasher.verifyPin("0000", hash1))
        assertFalse(PinHasher.verifyPin("4829", null))
        assertFalse(PinHasher.verifyPin("4829", "malformed-hash"))
    }
}
