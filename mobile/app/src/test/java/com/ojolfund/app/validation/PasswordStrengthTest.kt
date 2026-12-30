package com.ojolfund.app.validation

import org.junit.Assert.assertEquals
import org.junit.Test

class PasswordStrengthTest {

    @Test
    fun shortOrSingleKindIsWeak() {
        assertEquals(PasswordStrength.WEAK, passwordStrength("abc123"))
        assertEquals(PasswordStrength.WEAK, passwordStrength("abcdefghij"))
    }

    @Test
    fun eightCharsLettersAndDigitsIsFair() {
        assertEquals(PasswordStrength.FAIR, passwordStrength("abcd1234"))
    }

    @Test
    fun longOrWithSymbolIsStrong() {
        assertEquals(PasswordStrength.STRONG, passwordStrength("abcdefgh1234"))
        assertEquals(PasswordStrength.STRONG, passwordStrength("abcd123!"))
    }
}
