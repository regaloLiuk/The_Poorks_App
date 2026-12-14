package com.rankly.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AccountRulesTest {

    @Test
    fun `nickname accepts letters digits dot dash and underscore within length limits`() {
        assertNull(AccountRules.validateNickname("abc"))
        assertNull(AccountRules.validateNickname("  marco.rossi_92-x  "))
        assertNull(AccountRules.validateNickname("a".repeat(AccountRules.MAX_NICKNAME_LENGTH)))
    }

    @Test
    fun `nickname rejects spaces accents symbols and wrong lengths like the database`() {
        assertEquals("Inserisci il nickname.", AccountRules.validateNickname("   "))
        assertNotNull(AccountRules.validateNickname("ab"))
        assertNotNull(AccountRules.validateNickname("a".repeat(AccountRules.MAX_NICKNAME_LENGTH + 1)))
        assertNotNull(AccountRules.validateNickname("Marco Rossi"))
        assertNotNull(AccountRules.validateNickname("Niccolò"))
        assertNotNull(AccountRules.validateNickname("marco@rossi"))
    }

    @Test
    fun `password requires valid length non blank content and matching confirmation`() {
        assertNull(AccountRules.validatePassword("segreta1", "segreta1"))
        assertEquals(
            "La password deve avere da 8 a 64 caratteri.",
            AccountRules.validatePassword("corta", "corta")
        )
        assertNotNull(AccountRules.validatePassword("x".repeat(AccountRules.MAX_PASSWORD_LENGTH + 1), "x"))
        assertEquals("La password non può contenere solo spazi.", AccountRules.validatePassword("        ", "        "))
        assertEquals("Le password non coincidono.", AccountRules.validatePassword("segreta1", "segreta2"))
    }

    @Test
    fun `legacy nickname is sanitized into a valid account nickname suggestion`() {
        assertEquals("MarcoRossi", AccountRules.sanitizeNickname("Marco Rossi"))
        assertEquals("Niccol", AccountRules.sanitizeNickname("Niccolò!"))
        assertEquals(AccountRules.MAX_NICKNAME_LENGTH, AccountRules.sanitizeNickname("x".repeat(40)).length)
    }
}
