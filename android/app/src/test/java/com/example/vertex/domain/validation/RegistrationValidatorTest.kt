package com.example.vertex.domain.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RegistrationValidatorTest {
    @Test fun `username is normalized like on the server`() {
        assertEquals("John Smith", RegistrationValidator.normalizeUsername("  John    Smith  "))
        assertEquals("", RegistrationValidator.normalizeUsername("   "))
    }

    @Test fun `username rules`() {
        assertEquals(UsernameError.EMPTY, RegistrationValidator.validateUsername("   "))
        assertEquals(UsernameError.TOO_SHORT, RegistrationValidator.validateUsername("A"))
        assertEquals(UsernameError.TOO_SHORT, RegistrationValidator.validateUsername("  A  "))
        assertNull(RegistrationValidator.validateUsername("Al"))
        assertNull(RegistrationValidator.validateUsername("Олена"))
        assertNull(RegistrationValidator.validateUsername("a".repeat(30)))
        assertEquals(UsernameError.TOO_LONG, RegistrationValidator.validateUsername("a".repeat(31)))
        assertEquals(UsernameError.INVALID, RegistrationValidator.validateUsername("Jo\u0001hn"))
    }

    @Test fun `password rules are checked in the server order`() {
        assertEquals(PasswordError.EMPTY, RegistrationValidator.validatePassword(""))
        assertEquals(PasswordError.TOO_SHORT, RegistrationValidator.validatePassword("a1!"))
        assertEquals(PasswordError.NO_DIGIT, RegistrationValidator.validatePassword("abcdefgh!"))
        assertEquals(PasswordError.NO_SPECIAL, RegistrationValidator.validatePassword("abcdefg1"))
        assertNull(RegistrationValidator.validatePassword("Secret123!"))
    }

    @Test fun `whitespace does not count as a special character`() {
        assertEquals(PasswordError.NO_SPECIAL, RegistrationValidator.validatePassword("abc defg1"))
    }

    @Test fun `too long password is rejected`() {
        assertEquals(PasswordError.TOO_LONG, RegistrationValidator.validatePassword("a1!" + "x".repeat(130)))
        assertNull(RegistrationValidator.validatePassword("a1!" + "x".repeat(125)))
    }

    @Test fun `unicode letters are fine`() {
        assertNull(RegistrationValidator.validatePassword("Пароль1№!"))
    }
}
