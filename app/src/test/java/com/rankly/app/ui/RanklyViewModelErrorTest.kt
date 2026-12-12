package com.rankly.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RanklyViewModelErrorTest {

    @Test
    fun `anonymous sign-in disabled returns actionable configuration message`() {
        val error = IllegalStateException("Anonymous sign-ins are disabled")

        assertEquals(
            "Login anonimo disabilitato: abilita \"Anonymous Sign-ins\" in Supabase Dashboard > Authentication > Providers.",
            error.toUserMessage("Operazione non riuscita.")
        )
    }

    @Test
    fun `missing PostgREST schema cache column returns actionable schema message`() {
        val error = IllegalStateException(
            "PGRST204: Could not find the 'scores' column of 'ratings' in the schema cache"
        )

        assertEquals(
            "Schema Supabase non disponibile: verifica che l'app usi il progetto in cui hai eseguito supabase/schema.sql e che la cache PostgREST sia aggiornata. Dettaglio: PGRST204: Could not find the 'scores' column of 'ratings' in the schema cache",
            error.toUserMessage("Operazione non riuscita.")
        )
    }

    @Test
    fun `unrelated column error is not diagnosed as an outdated schema`() {
        val error = IllegalStateException("Invalid column value for this operation")

        assertEquals(
            "Invalid column value for this operation",
            error.toUserMessage("Operazione non riuscita.")
        )
    }

    @Test
    fun `first authenticated identity is accepted when no identity was saved`() {
        assertEquals(
            "auth-device-id",
            requireSameDeviceIdentity(savedDeviceId = null, authenticatedDeviceId = "auth-device-id")
        )
    }

    @Test
    fun `different authenticated identity is rejected instead of replacing saved identity`() {
        val error = assertThrows(IllegalStateException::class.java) {
            requireSameDeviceIdentity(
                savedDeviceId = "saved-device-id",
                authenticatedDeviceId = "new-auth-device-id"
            )
        }

        assertEquals(
            "L'identità Supabase attiva non coincide con quella salvata sul dispositivo. " +
                "Accesso bloccato per evitare una nuova identità.",
            error.message
        )
    }
}
