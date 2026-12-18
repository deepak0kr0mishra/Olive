package com.olive.diary.data.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {
    @Test
    fun isValidPin_enforcesFourToSixDigits() {
        assertFalse(PinHasher.isValidPin(""))
        assertFalse(PinHasher.isValidPin("123"))
        assertFalse(PinHasher.isValidPin("1234567"))
        assertFalse(PinHasher.isValidPin("12a4"))
        assertTrue(PinHasher.isValidPin("1234"))
        assertTrue(PinHasher.isValidPin("12345"))
        assertTrue(PinHasher.isValidPin("123456"))
    }

    @Test
    fun hashAndVerify_usesUniqueSaltsAndRejectsWrongPin() {
        val first = PinHasher.hashPin("2027")
        val second = PinHasher.hashPin("2027")

        assertNotEquals(first.saltBase64, second.saltBase64)
        assertNotEquals(first.hashBase64, second.hashBase64)

        assertTrue(PinHasher.verifyPin("2027", first.saltBase64, first.hashBase64))
        assertTrue(PinHasher.verifyPin("2027", second.saltBase64, second.hashBase64))
        assertFalse(PinHasher.verifyPin("2028", first.saltBase64, first.hashBase64))
        assertFalse(PinHasher.verifyPin("202", first.saltBase64, first.hashBase64))
    }

    @Test
    fun isValidPattern_enforcesFourDistinctDotsIn3x3Grid() {
        assertFalse(PinHasher.isValidPattern(listOf(0, 1, 2)))
        assertFalse(PinHasher.isValidPattern(listOf(0, 1, 2, 3, 4)))
        assertFalse(PinHasher.isValidPattern(listOf(0, 1, 1, 2)))
        assertFalse(PinHasher.isValidPattern(listOf(0, 1, 2, 9)))
        assertTrue(PinHasher.isValidPattern(listOf(0, 4, 8, 5)))
    }

    @Test
    fun hashAndVerifyPattern_acceptsMatchingPatternAndRejectsDifferentOrder() {
        val pattern = listOf(0, 3, 6, 7)
        val hashed = PinHasher.hashPattern(pattern)
        assertTrue(PinHasher.verifyPattern(pattern, hashed.saltBase64, hashed.hashBase64))
        assertFalse(PinHasher.verifyPattern(listOf(0, 3, 7, 6), hashed.saltBase64, hashed.hashBase64))
    }
}
