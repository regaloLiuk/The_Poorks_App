package com.rankly.app.ui

import org.junit.Assert.assertEquals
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
}
